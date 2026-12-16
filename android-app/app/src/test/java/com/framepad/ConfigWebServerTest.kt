package com.framepad

import com.framepad.data.settings.ConfigWebServer
import com.framepad.data.settings.FramePadConfig
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import org.junit.Assert.assertTrue
import org.junit.Test
import java.net.Socket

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
}
