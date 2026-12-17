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

  @Test
  fun `preserves previous sensors and filesystems when sub-endpoints fail`() = runTest {
    val server = MockWebServer()
    server.enqueue(MockResponse().setBody("""{"cpu": 21.0, "mem": 30.0}"""))
    server.enqueue(MockResponse().setResponseCode(500))
    server.enqueue(MockResponse().setResponseCode(500))
    server.enqueue(MockResponse().setResponseCode(500))
    server.start()

    try {
      val base = server.url("").toString().trimEnd('/')
      val prev = com.framepad.data.omv.OmvOverview(
        cpuPercent = 10.0,
        memPercent = 20.0,
        maxSensorTempC = 45.0,
        sensors = listOf(com.framepad.data.omv.OmvSensorItem("[威联通] CPU", 45.0, "temperature_core")),
        filesystems = listOf(com.framepad.data.omv.OmvFsItem("[OMV] 盘3", "2.5T", "3.6T", 69.9)),
        rxMbps = 1.2,
        txMbps = 0.5,
        probeReady = true,
        workbenchReachable = true
      )
      val result = OmvClient().fetchOnce(base, base, previous = prev, previousUpdatedAt = 1000L)
      assertTrue(result is SourceState.Online)
      val data = (result as SourceState.Online).data
      assertEquals(1, data.sensors.size)
      assertEquals("[威联通] CPU", data.sensors.first().label)
      assertEquals(1, data.filesystems.size)
      assertEquals("[OMV] 盘3", data.filesystems.first().mountPoint)
    } finally {
      server.shutdown()
    }
  }
}
