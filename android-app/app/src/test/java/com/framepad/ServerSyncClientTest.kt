package com.framepad

import com.framepad.data.settings.FramePadConfig
import com.framepad.data.settings.HeartbeatPayload
import com.framepad.data.settings.ServerSyncClient
import kotlinx.coroutines.test.runTest
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ServerSyncClientTest {

  @Test
  fun `normalizes host and photo urls into admin endpoint candidates`() {
    val c1 = ServerSyncClient.normalizeAdminCandidates("10.1.1.31")
    assertTrue(c1.contains("http://10.1.1.31/framepad-admin"))
    assertTrue(c1.contains("http://10.1.1.31:61209/admin"))

    val c2 = ServerSyncClient.normalizeAdminCandidates("http://10.1.1.31/framepad-photos/photos.txt")
    assertEquals("http://10.1.1.31/framepad-admin", c2.first())
  }

  @Test
  fun `merges server config while preserving local sync binding`() {
    val local = FramePadConfig(
      photoFavoritesJson = """["http://10.1.1.31/media/fav1.jpg"]""",
      photoHiddenUrlsJson = """["http://10.1.1.31/media/hide1.jpg"]""",
      customEventsJson = """[{"id":"e1","title":"妈妈生日","isoDate":"2026-08-10"}]""",
      serverSyncEnabled = true,
      serverSyncUrl = "http://10.1.1.31",
      serverDeviceId = "study-xiaomi",
      serverSyncToken = "sec123",
      configRevision = 1
    )
    val remote = FramePadConfig(
      pcHost = "192.168.135.90",
      haosBaseUrl = "http://10.1.1.21:8123",
      dayBrightnessPct = 35
    )
    val merged = ServerSyncClient.mergeSyncedConfig(local, remote, serverRevision = 4)
    assertTrue(merged.serverSyncEnabled)
    assertEquals("http://10.1.1.31", merged.serverSyncUrl)
    assertEquals("study-xiaomi", merged.serverDeviceId)
    assertEquals("sec123", merged.serverSyncToken)
    assertEquals(4, merged.configRevision)
    assertEquals("192.168.135.90", merged.pcHost)
    assertEquals(35, merged.dayBrightnessPct)
    assertEquals(local.photoFavoritesJson, merged.photoFavoritesJson)
    assertEquals(local.photoHiddenUrlsJson, merged.photoHiddenUrlsJson)
    assertEquals(local.customEventsJson, merged.customEventsJson)
  }

  @Test
  fun `fetches profiles and processes heartbeat config update`() = runTest {
    val server = MockWebServer()
    server.enqueue(
      MockResponse().setBody(
        """{"ok":true,"profiles":[{"id":"study-xiaomi","name":"小屋小米","room":"小屋","revision":2,"online":true}]}"""
      )
    )
    server.enqueue(
      MockResponse().setBody(
        """{"ok":true,"device_id":"study-xiaomi","server_revision":3,"config_update":{"pcHost":"192.168.135.90","dayBrightnessPct":18},"commands":[{"command":"refresh","payload":{}}]}"""
      )
    )
    server.start()

    try {
      val baseUrl = server.url("").toString().trimEnd('/')
      val client = ServerSyncClient()
      val profiles = client.fetchProfiles(baseUrl, "tok1").getOrThrow()
      assertEquals(1, profiles.size)
      assertEquals("study-xiaomi", profiles.first().id)

      val hb = client.sendHeartbeat(
        baseUrl,
        "tok1",
        HeartbeatPayload(
          deviceId = "study-xiaomi",
          name = "Xiaomi Pad",
          model = "24018RPACC",
          appVersion = "0.3.0",
          ip = "10.1.10.25",
          httpPort = 18080,
          batteryPct = 88,
          charging = true,
          appliedRevision = 1,
          currentPhoto = "IMG_001.jpg"
        )
      )
      assertEquals(3, hb?.serverRevision)
      assertEquals("192.168.135.90", hb?.configUpdate?.pcHost)
      assertEquals("refresh", hb?.commands?.firstOrNull()?.command)
    } finally {
      server.shutdown()
    }
  }
}
