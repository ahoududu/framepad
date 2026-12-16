package com.framepad

import com.framepad.data.omv.OmvClient
import com.framepad.data.pc.SourceState
import kotlinx.coroutines.test.runTest
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class OmvClientTest {

  @Test
  fun `parses glances quicklook sensors fs and network`() = runTest {
    val server = MockWebServer()
    server.enqueue(MockResponse().setBody("""{"cpu": 14.25, "mem": 42.6}"""))
    server.enqueue(MockResponse().setBody("""[{"label":"Package id 0","value":39.0,"type":"temperature_core"}]"""))
    server.enqueue(MockResponse().setBody("""[{"mnt_point":"/srv/pool","size":10995116277760,"used":5497558138880,"percent":50.0}]"""))
    server.enqueue(MockResponse().setBody("""[{"interface_name":"eth0","bytes_recv_rate_per_sec":1250000,"bytes_sent_rate_per_sec":250000}]"""))
    server.start()

    try {
      val base = server.url("").toString().trimEnd('/')
      val result = OmvClient().fetchOnce(base, base)
      assertTrue(result is SourceState.Online)
      val data = (result as SourceState.Online).data
      assertTrue(data.probeReady)
      assertEquals(14.3, data.cpuPercent, 0.1)
      assertEquals(42.6, data.memPercent, 0.1)
      assertEquals(39.0, data.maxSensorTempC!!, 0.1)
      assertEquals(10.0, data.rxMbps, 0.1)
      assertEquals(2.0, data.txMbps, 0.1)
      assertEquals("/srv/pool", data.filesystems.first().mountPoint)
    } finally {
      server.shutdown()
    }
  }

  @Test
  fun `reports workbench alive when glances port refuses`() = runTest {
    val workbench = MockWebServer()
    workbench.enqueue(MockResponse().setResponseCode(200).setBody("<html>OMV</html>"))
    workbench.start()

    try {
      val result = OmvClient().fetchOnce(
        glancesBaseUrl = "http://127.0.0.1:1",
        workbenchUrl = workbench.url("").toString().trimEnd('/')
      )
      assertTrue(result is SourceState.Online)
      val online = result as SourceState.Online
      assertFalse(online.data.probeReady)
      assertTrue(online.data.workbenchReachable)
    } finally {
      workbench.shutdown()
    }
  }
}
