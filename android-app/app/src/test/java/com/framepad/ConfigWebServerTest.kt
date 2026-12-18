package com.framepad

import com.framepad.data.settings.ConfigWebServer
import com.framepad.data.settings.FramePadConfig
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.net.HttpURLConnection
import java.net.Socket
import java.net.URL

class ConfigWebServerTest {

  @Test
  fun `idle socket connection does not throw uncaught exception`() {
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    var cfg = FramePadConfig()
    val server = ConfigWebServer(
      port = 18089,
      getConfig = { cfg },
      saveConfig = { cfg = it }
    )
    server.start(scope)
    try {
      Socket("127.0.0.1", 18089).use { sock ->
        // Simulate browser preconnect socket that sends nothing and closes
        assertTrue(sock.isConnected)
      }
      assertTrue(server.isRunning)
    } finally {
      server.stop()
      scope.cancel()
    }
  }

  @Test
  fun `enforces sync token on remote command and config endpoints when configured`() {
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    var cfg = FramePadConfig(serverSyncToken = "secret-sync-token")
    var lastCmd = ""
    val server = ConfigWebServer(
      port = 18090,
      getConfig = { cfg },
      saveConfig = { cfg = it },
      onCommand = { cmd, _ -> lastCmd = cmd }
    )
    server.start(scope)
    try {
      val unauth = (URL("http://127.0.0.1:18090/api/command").openConnection() as HttpURLConnection).apply {
        requestMethod = "POST"
        doOutput = true
        setRequestProperty("Content-Type", "application/json")
        outputStream.use { it.write("""{"command":"next_photo"}""".toByteArray()) }
      }
      assertEquals(403, unauth.responseCode)
      assertEquals("", lastCmd)

      val authed = (URL("http://127.0.0.1:18090/api/command").openConnection() as HttpURLConnection).apply {
        requestMethod = "POST"
        doOutput = true
        setRequestProperty("Content-Type", "application/json")
        setRequestProperty("X-FramePad-Sync-Token", "secret-sync-token")
        outputStream.use { it.write("""{"command":"next_photo"}""".toByteArray()) }
      }
      assertEquals(200, authed.responseCode)
      assertEquals("next_photo", lastCmd)

      val loginHtml = URL("http://127.0.0.1:18090/").readText()
      assertTrue(loginHtml.contains("/login"))
      assertTrue(!loginHtml.contains("secret-sync-token"))
    } finally {
      server.stop()
      scope.cancel()
    }
  }
}
