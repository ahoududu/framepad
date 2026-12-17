package com.framepad

import com.framepad.data.network.WolSender
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class WolSenderTest {

  @Test
  fun `parses valid mac formats and rejects malformed mac`() {
    val expected = byteArrayOf(0xAA.toByte(), 0xBB.toByte(), 0xCC.toByte(), 0x01, 0x23, 0x45)
    assertArrayEquals(expected, WolSender.parseMacBytes("aa:bb:cc:01:23:45"))
    assertArrayEquals(expected, WolSender.parseMacBytes("AA-BB-CC-01-23-45"))
    assertArrayEquals(expected, WolSender.parseMacBytes("aabb.cc01.2345"))
    assertNull(WolSender.parseMacBytes("AA:BB:CC"))
    assertNull(WolSender.parseMacBytes("GG:BB:CC:01:23:45"))
  }

  @Test
  fun `builds 102-byte wake-on-lan magic packet`() {
    val packet = WolSender.buildMagicPacket("AA:BB:CC:DD:EE:FF")
    assertNotNull(packet)
    val bytes = packet!!
    assertEquals(102, bytes.size)
    for (i in 0 until 6) {
      assertEquals(0xFF.toByte(), bytes[i])
    }
    val mac = byteArrayOf(0xAA.toByte(), 0xBB.toByte(), 0xCC.toByte(), 0xDD.toByte(), 0xEE.toByte(), 0xFF.toByte())
    for (rep in 0 until 16) {
      val offset = 6 + rep * 6
      assertArrayEquals(mac, bytes.copyOfRange(offset, offset + 6))
    }
  }
}
