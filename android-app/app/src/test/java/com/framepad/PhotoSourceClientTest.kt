package com.framepad

import com.framepad.data.photo.MediaType
import com.framepad.data.photo.PhotoProtocol
import com.framepad.data.photo.PhotoSortOrder
import com.framepad.data.photo.PhotoSourceClient
import kotlinx.coroutines.test.runTest
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PhotoSourceClientTest {

  @Test
  fun `scans webdav directory response for images`() = runTest {
    val server = MockWebServer()
    val xml = """
      <?xml version="1.0" encoding="utf-8"?>
      <D:multistatus xmlns:D="DAV:">
        <D:response>
          <D:href>/photos/</D:href>
          <D:propstat><D:prop><D:resourcetype><D:collection/></D:resourcetype></D:prop></D:propstat>
        </D:response>
        <D:response>
          <D:href>/photos/trip/IMG_001.jpg</D:href>
          <D:propstat><D:prop><D:getcontenttype>image/jpeg</D:getcontenttype></D:prop></D:propstat>
        </D:response>
      </D:multistatus>
    """.trimIndent()
    server.enqueue(MockResponse().setResponseCode(207).setBody(xml))
    server.start()

    try {
      val base = server.url("/photos").toString()
      val res = PhotoSourceClient().loadCatalog(PhotoProtocol.WEBDAV, base, "u", "p")
      assertEquals(1, res.items.size)
      assertEquals("IMG_001.jpg", res.items.first().title)
      assertEquals("trip", res.items.first().subtitle)
    } finally {
      server.shutdown()
    }
  }

  @Test
  fun `loads http photos index file`() = runTest {
    val server = MockWebServer()
    server.enqueue(MockResponse().setBody("2024/a.jpg\n2024/b.png\nnotes.txt\n"))
    server.start()

    try {
      val url = server.url("/album/photos.txt").toString()
      val res = PhotoSourceClient().loadCatalog(PhotoProtocol.HTTP_INDEX, url, "", "")
      assertEquals(2, res.items.size)
      assertTrue(res.items.all { it.url.endsWith(".jpg") || it.url.endsWith(".png") })
    } finally {
      server.shutdown()
    }
  }

  @Test
  fun `loads immich random image assets`() = runTest {
    val server = MockWebServer()
    server.enqueue(
      MockResponse().setBody(
        """[{"id":"asset-1","type":"IMAGE","originalFileName":"sunset.jpg","fileCreatedAt":"2026-05-01T12:00:00Z","exifInfo":{"city":"Hangzhou"}}]"""
      )
    )
    server.start()

    try {
      val base = server.url("").toString().trimEnd('/')
      val res = PhotoSourceClient().loadCatalog(PhotoProtocol.IMMICH, base, "", "api-key")
      assertEquals(1, res.items.size)
      assertTrue(res.items.first().url.endsWith("/api/assets/asset-1/thumbnail?size=preview"))
      assertEquals("2026-05-01 · Hangzhou", res.items.first().subtitle)
    } finally {
      server.shutdown()
    }
  }

  @Test
  fun `sorts http index sequentially when sequential order requested`() = runTest {
    val server = MockWebServer()
    server.enqueue(MockResponse().setBody("c.jpg\na.jpg\nb.jpg\n"))
    server.start()

    try {
      val url = server.url("/album/photos.txt").toString()
      val res = PhotoSourceClient().loadCatalog(PhotoProtocol.HTTP_INDEX, url, "", "", PhotoSortOrder.SEQUENTIAL)
      assertEquals(listOf("a.jpg", "b.jpg", "c.jpg"), res.items.map { it.title })
    } finally {
      server.shutdown()
    }
  }

  @Test
  fun `parses mixed photo and video index and honors includeVideos flag`() = runTest {
    val server = MockWebServer()
    server.enqueue(MockResponse().setBody("thumb/media/a.jpg\nvideo/clip.mp4\nvideo/mov_clip.mov\n"))
    server.enqueue(MockResponse().setBody("thumb/media/a.jpg\nvideo/clip.mp4\nvideo/mov_clip.mov\n"))
    server.start()

    try {
      val url = server.url("/framepad-photos/photos.txt").toString()
      val mixed = PhotoSourceClient().loadCatalog(
        PhotoProtocol.HTTP_INDEX,
        url,
        "",
        "",
        PhotoSortOrder.SEQUENTIAL,
        includeVideos = true
      )
      assertEquals(3, mixed.items.size)
      assertEquals(1, mixed.items.count { it.mediaType == MediaType.IMAGE })
      assertEquals(2, mixed.items.count { it.mediaType == MediaType.VIDEO })

      val photosOnly = PhotoSourceClient().loadCatalog(
        PhotoProtocol.HTTP_INDEX,
        url,
        "",
        "",
        PhotoSortOrder.SEQUENTIAL,
        includeVideos = false
      )
      assertEquals(1, photosOnly.items.size)
      assertEquals(MediaType.IMAGE, photosOnly.items.first().mediaType)
    } finally {
      server.shutdown()
    }
  }

  @Test
  fun `parses capture time from filename and fetches server meta endpoint`() = runTest {
    assertEquals(
      "2019-09-27 22:15",
      PhotoSourceClient.parseFilenameCaptureTime("http://10.1.1.31/framepad-photos/media/2019/09/IMG_20190927_221535.jpg")
    )
    assertEquals(
      "2025-06-28 06:46",
      PhotoSourceClient.parseFilenameCaptureTime("VID_20250628_064630.mp4")
    )

    val server = MockWebServer()
    server.enqueue(
      MockResponse().setBody(
        """{"capturedAt":"2019-09-27 22:15","locationName":"镇江市 · 京口区","cameraModel":"vivo iQOO Neo","lat":32.18262,"lon":119.50611}"""
      )
    )
    server.start()

    try {
      val indexUrl = server.url("/framepad-photos/photos.txt").toString()
      val mediaUrl = server.url("/framepad-photos/media/2019/09/IMG_20190927_221535.jpg").toString()
      val meta = PhotoSourceClient().fetchMediaMeta(indexUrl, mediaUrl)
      assertEquals("2019-09-27 22:15", meta?.capturedAt)
      assertEquals("镇江市 · 京口区", meta?.locationName)
      assertEquals("vivo iQOO Neo", meta?.cameraModel)
    } finally {
      server.shutdown()
    }
  }

  @Test
  fun `forwards server query and on-this-day mmdd parameter for http photos index`() = runTest {
    assertTrue(PhotoSourceClient.isOnThisDayFilter("on_this_day"))
    assertTrue(PhotoSourceClient.isOnThisDayFilter("那年今日"))

    val server = MockWebServer()
    server.enqueue(MockResponse().setBody("media/2022/12/IMG_20221218_110000.jpg\n"))
    server.enqueue(MockResponse().setBody("media/2024/05/IMG_20240501_100000.jpg\n"))
    server.enqueue(MockResponse().setBody("media/2023/05/IMG_20230528_150245.jpg\n"))
    server.start()

    try {
      val indexUrl = server.url("/framepad-photos/photos.txt").toString()
      val r1 = PhotoSourceClient().loadCatalog(PhotoProtocol.HTTP_INDEX, indexUrl, "", "", filterText = "on_this_day")
      assertEquals(1, r1.items.size)
      val req1 = server.takeRequest()
      assertTrue(req1.path.orEmpty().contains("mmdd="))

      val r2 = PhotoSourceClient().loadCatalog(PhotoProtocol.HTTP_INDEX, indexUrl, "", "", filterText = "2024")
      assertEquals(1, r2.items.size)
      val req2 = server.takeRequest()
      assertTrue(req2.path.orEmpty().contains("q=2024"))

      val r3 = PhotoSourceClient().loadCatalog(PhotoProtocol.HTTP_INDEX, indexUrl, "", "", filterText = "loc:镇江")
      assertEquals(1, r3.items.size)
      val req3 = server.takeRequest()
      assertTrue(req3.path.orEmpty().contains("loc="))

      assertEquals(
        "http://10.1.1.31/framepad-photos/motion/media/2023/05/MVIMG_20230528_150245.jpg",
        PhotoSourceClient.buildMotionUrl("http://10.1.1.31/framepad-photos/thumb/media/2023/05/MVIMG_20230528_150245.jpg")
      )
    } finally {
      server.shutdown()
    }
  }

  @Test
  fun `loads rich json feed, stories, timeline, shared state, bgm and on-this-day window`() = runTest {
    val today = java.time.LocalDate.of(2026, 12, 21)
    assertTrue(PhotoSourceClient.isOnThisDayMatch("2021-12-19 10:00", today, windowDays = 3))
    assertTrue(!PhotoSourceClient.isOnThisDayMatch("2021-12-15 10:00", today, windowDays = 3))

    val server = MockWebServer()
    val feedJson = """
      {
        "ok": true,
        "total_photos": 120,
        "total_videos": 4,
        "deck_progress": "12/120",
        "pinned": {"targetClient":"all","mediaRel":"media/pin.jpg","mediaUrl":"http://localhost/thumb/media/pin.jpg","caption":"生日快乐","sender":"爸爸","expiresAt":9999999999.0},
        "items": [
          {"rel":"media/p1.jpg","url":"http://localhost/thumb/media/p1.jpg","thumbUrl":"http://localhost/thumb/media/p1.jpg","title":"p1.jpg","subtitle":"杭州","mediaType":"IMAGE","capturedAt":"2024-05-01 11:00","locationName":"杭州市 · 西湖区","width":1200,"height":1800,"isPortrait":true,"focusX":0.48,"focusY":0.31,"caption":"西湖边","isFavorite":true}
        ]
      }
    """.trimIndent()
    val storiesJson = """{"ok":true,"stories":[{"id":"s1","title":"2024-05 · 杭州","subtitle":"18 张记忆瞬间","yearMonth":"2024-05","locationName":"杭州","count":18,"coverUrl":"http://localhost/thumb/media/p1.jpg","filterExpr":"ym:2024-05|loc:杭州"}],"buckets":[{"ym":"2024-05","count":18}]}"""
    val timelineJson = """{"ok":true,"total":18,"buckets":[{"ym":"2024-05","count":18}],"items":[{"rel":"media/p1.jpg","url":"http://localhost/thumb/media/p1.jpg","thumbUrl":"http://localhost/thumb/media/p1.jpg","title":"p1.jpg","isFavorite":true}]}"""
    val stateJson = """{"ok":true,"favorites":["media/p1.jpg"],"favoriteUrls":["http://localhost/thumb/media/p1.jpg"],"hidden":[],"hiddenUrls":[],"captions":{"media/p1.jpg":"西湖边"},"flaggedNonScenic":[{"rel":"media/doc.jpg","reason":"疑似白底截图或证件/文档翻拍","thumbUrl":"http://localhost/thumb/media/doc.jpg"}]}"""
    val bgmJson = """{"ok":true,"tracks":[{"name":"轻音乐01","url":"http://localhost/bgm/0/01.mp3"}]}"""

    server.enqueue(MockResponse().setBody(feedJson))
    server.enqueue(MockResponse().setBody(storiesJson))
    server.enqueue(MockResponse().setBody(timelineJson))
    server.enqueue(MockResponse().setBody(stateJson))
    server.enqueue(MockResponse().setBody("""{"ok":true}"""))
    server.enqueue(MockResponse().setBody(bgmJson))
    server.start()

    try {
      val idxUrl = server.url("/framepad-photos/photos.txt").toString()
      val client = PhotoSourceClient()

      val lib = client.loadCatalog(PhotoProtocol.HTTP_INDEX, idxUrl, "", "", preferRichFeed = true)
      assertEquals(1, lib.items.size)
      val p1 = lib.items.first()
      assertTrue(p1.isPortrait)
      assertEquals(0.31f, p1.focusY, 0.001f)
      assertEquals("西湖边", p1.caption)
      assertEquals("生日快乐", lib.pinned?.caption)

      val (stories, buckets) = client.fetchStories(idxUrl)
      assertEquals(1, stories.size)
      assertEquals(1, buckets.size)

      val (tlTotal, _, tlItems) = client.fetchTimeline(idxUrl, ym = "2024-05")
      assertEquals(18, tlTotal)
      assertEquals(1, tlItems.size)

      val shared = client.fetchSharedState(idxUrl, "living")
      assertEquals(1, shared?.flaggedNonScenic?.size)
      assertTrue(client.postSharedState(idxUrl, """{"rel":"media/p1.jpg","favorite":true}"""))

      val tracks = client.fetchBgmTracks(idxUrl)
      assertEquals(1, tracks.size)
      assertEquals("轻音乐01", tracks.first().name)
    } finally {
      server.shutdown()
    }
  }
}
