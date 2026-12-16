package com.framepad

import com.framepad.data.pc.SourceState
import com.framepad.data.pve.PveClient
import kotlinx.coroutines.test.runTest
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PveClientTest {

  @Test
  fun `returns unconfigured when url or token missing`() = runTest {
    val result = PveClient().fetchOnce("", "pve", "", true)
    assertTrue(result is SourceState.Unconfigured)
  }

  @Test
  fun `parses pve status qemu lxc and storage with auth header`() = runTest {
    val server = MockWebServer()
    server.enqueue(MockResponse().setBody("""{"data":{"cpu":0.125,"loadavg":["0.42","0.35","0.28"],"memory":{"used":17179869184,"total":34359738368},"uptime":86400}}"""))
    server.enqueue(MockResponse().setBody("""{"data":[{"vmid":100,"name":"omv","status":"running","cpu":0.05,"mem":4294967296,"maxmem":8589934592}]}"""))
    server.enqueue(MockResponse().setBody("""{"data":[{"vmid":200,"name":"alpine","status":"stopped","cpu":0.0,"mem":0,"maxmem":536870912}]}"""))
    server.enqueue(MockResponse().setBody("""{"data":[{"storage":"local-lvm","type":"lvmthin","used":53687091200,"total":107374182400}]}"""))
    server.start()

    try {
      val base = server.url("").toString().trimEnd('/')
      val result = PveClient().fetchOnce(base, "pve", "framepad@pve!ro=secret", false)
      assertTrue(result is SourceState.Online)
      val data = (result as SourceState.Online).data
      assertEquals(1, data.nodes.size)
      val n = data.nodes.first()
      assertEquals(12.5, n.cpuPercent, 0.1)
      assertEquals(16.0, n.memoryUsedGb, 0.1)
      assertEquals(32.0, n.memoryTotalGb, 0.1)
      assertEquals(1, n.runningVms)
      assertEquals(1, n.totalLxcs)
      val req = server.takeRequest()
      assertEquals("PVEAPIToken=framepad@pve!ro=secret", req.getHeader("Authorization"))
    } finally {
      server.shutdown()
    }
  }

  @Test
  fun `auto discovers multiple nodes when node config is blank`() = runTest {
    val server = MockWebServer()
    server.enqueue(MockResponse().setBody("""{"data":[{"node":"pve1","status":"online"},{"node":"pve2","status":"online"}]}"""))
    // pve1
    server.enqueue(MockResponse().setBody("""{"data":{"cpu":0.10,"loadavg":["0.2"],"memory":{"used":8589934592,"total":17179869184},"uptime":100}}"""))
    server.enqueue(MockResponse().setBody("""{"data":[{"vmid":101,"name":"nas","status":"running","cpu":0.02,"mem":1073741824,"maxmem":2147483648}]}"""))
    server.enqueue(MockResponse().setBody("""{"data":[]}"""))
    server.enqueue(MockResponse().setBody("""{"data":[]}"""))
    // pve2
    server.enqueue(MockResponse().setBody("""{"data":{"cpu":0.20,"loadavg":["0.5"],"memory":{"used":4294967296,"total":17179869184},"uptime":200}}"""))
    server.enqueue(MockResponse().setBody("""{"data":[]}"""))
    server.enqueue(MockResponse().setBody("""{"data":[{"vmid":201,"name":"haos","status":"running","cpu":0.04,"mem":536870912,"maxmem":1073741824}]}"""))
    server.enqueue(MockResponse().setBody("""{"data":[]}"""))
    server.start()

    try {
      val base = server.url("").toString().trimEnd('/')
      val result = PveClient().fetchOnce(base, "", "root@pam!framepad=test", false)
      assertTrue(result is SourceState.Online)
      val data = (result as SourceState.Online).data
      assertEquals(2, data.nodes.size)
      assertEquals(1, data.totalRunningVms)
      assertEquals(1, data.totalRunningLxcs)
      assertEquals(12.0, data.totalMemUsedGb, 0.1)
    } finally {
      server.shutdown()
    }
  }
}
