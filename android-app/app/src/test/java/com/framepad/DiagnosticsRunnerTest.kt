package com.framepad

import com.framepad.data.network.DiagnosticsRunner
import com.framepad.data.settings.FramePadConfig
import kotlinx.coroutines.test.runTest
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DiagnosticsRunnerTest {

  @Test
  fun `runs diagnostics across all four targets`() = runTest {
    val haosServer = MockWebServer()
    haosServer.enqueue(MockResponse().setResponseCode(200))
    haosServer.start()

    try {
      val cfg = FramePadConfig(
        pcHost = "",
        omvBaseUrl = "http://127.0.0.1:1",
        omvWorkbenchUrl = "",
        pveBaseUrl = "",
        haosBaseUrl = haosServer.url("").toString().trimEnd('/')
      )
      val results = DiagnosticsRunner.runAll(cfg)
      assertEquals(4, results.size)
      assertFalse(results.first { it.targetName.contains("PC") }.ok)
      assertTrue(results.first { it.targetName == "HAOS" }.ok)
    } finally {
      haosServer.shutdown()
    }
  }
}
