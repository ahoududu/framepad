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
}
