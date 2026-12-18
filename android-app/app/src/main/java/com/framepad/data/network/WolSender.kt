package com.framepad.data.network

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.Inet4Address
import java.net.InetAddress
import java.net.NetworkInterface

object WolSender {

  fun parseMacBytes(mac: String): ByteArray? {
    val hex = mac.trim().replace(":", "").replace("-", "").replace(".", "")
    if (hex.length != 12 || hex.any { !it.isDigit() && it.lowercaseChar() !in 'a'..'f' }) return null
    val bytes = ByteArray(6)
    for (i in 0 until 6) {
      val v = hex.substring(i * 2, i * 2 + 2).toIntOrNull(16) ?: return null
      bytes[i] = v.toByte()
    }
    return bytes
  }

  fun buildMagicPacket(mac: String): ByteArray? {
    val macBytes = parseMacBytes(mac) ?: return null
    val packet = ByteArray(6 + 16 * 6)
    for (i in 0 until 6) packet[i] = 0xFF.toByte()
    for (rep in 0 until 16) {
      System.arraycopy(macBytes, 0, packet, 6 + rep * 6, 6)
    }
    return packet
  }

  suspend fun send(mac: String, port: Int = 9): Result<String> = withContext(Dispatchers.IO) {
    val payload = buildMagicPacket(mac)
      ?: return@withContext Result.failure(IllegalArgumentException("MAC 地址格式无效（如 AA:BB:CC:DD:EE:FF）"))

    runCatching {
      val targets = linkedSetOf<InetAddress>()
      targets.add(InetAddress.getByName("255.255.255.255"))
      runCatching {
        NetworkInterface.getNetworkInterfaces()?.toList()?.forEach { nif ->
          if (nif.isUp && !nif.isLoopback) {
            nif.interfaceAddresses?.forEach { ia ->
              if (ia.address is Inet4Address) {
                ia.broadcast?.let { targets.add(it) }
              }
            }
          }
        }
      }
      var sentCount = 0
      var lastErr: Throwable? = null
      DatagramSocket().use { sock ->
        sock.broadcast = true
        targets.forEach { addr ->
          runCatching {
            val pkt = DatagramPacket(payload, payload.size, addr, port.coerceIn(1, 65535))
            sock.send(pkt)
          }.onSuccess { sentCount++ }
            .onFailure { lastErr = it }
        }
      }
      if (sentCount == 0) throw (lastErr ?: IllegalStateException("网络不可达，无法发送 WOL 魔术包"))
      "已向 $mac 发送 WOL 魔术包 ($sentCount/${targets.size} 广播目标)"
    }
  }
}
