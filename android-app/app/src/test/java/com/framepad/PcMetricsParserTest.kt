package com.framepad

import com.framepad.data.pc.PcMetricsClient
import org.junit.Assert.assertEquals
import org.junit.Test

class PcMetricsParserTest {

  @Test
  fun `parses pc_metrics payload with nullable gpu`() {
    val json = """
      {
        "type": "pc_metrics",
        "timestamp": 1796896500,
        "hostname": "MY-WORKSTATION",
        "cpu": { "name": "i5-13600K", "usagePercent": 24.5, "tempCelsius": 54.0, "powerWatts": 38.2 },
        "gpu": null,
        "memory": { "usedGb": 15.8, "totalGb": 32.0, "usagePercent": 49.4 },
        "network": { "uploadMbps": 1.2, "downloadMbps": 14.8 }
      }
    """.trimIndent()

    val parsed = PcMetricsClient().parseMetrics(json)
    assertEquals("MY-WORKSTATION", parsed.hostname)
    assertEquals(24.5, parsed.cpu.usagePercent, 0.01)
    assertEquals(15.8, parsed.memory.usedGb, 0.01)
  }
}
