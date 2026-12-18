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
}
