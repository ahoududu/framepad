package com.framepad.data.pc

import com.framepad.data.network.HttpClientFactory
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetSocketAddress

class PcMetricsClient(
  private val json: Json = Json { ignoreUnknownKeys = true; isLenient = true }
) {
  private val _state = MutableStateFlow<SourceState<PcMetrics>>(SourceState.Connecting)
  val state: StateFlow<SourceState<PcMetrics>> = _state.asStateFlow()

  @Volatile
  private var activeSocket: WebSocket? = null
  private var connectionJob: Job? = null
  private var discoveryJob: Job? = null

  @Volatile
  private var discoveredHost: String? = null
  @Volatile
  private var discoverySocket: DatagramSocket? = null

  fun start(scope: CoroutineScope, configuredHost: String, port: Int, autoDiscover: Boolean) {
    stop()
    val cleanHost = configuredHost.trim()
    val safePort = port.coerceIn(1, 65535)
    if (autoDiscover) {
      discoveryJob = scope.launch(Dispatchers.IO) { listenUdpDiscovery(safePort) }
    }
    connectionJob = scope.launch(Dispatchers.IO) {
      var backoffMs = 1500L
      while (isActive) {
        val targetHost = cleanHost.ifBlank { discoveredHost.orEmpty().trim() }
        if (targetHost.isBlank()) {
          _state.value = SourceState.Offline(
            reason = "等待 UDP 广播或配置 PC IP",
            lastData = (_state.value as? SourceState.Online)?.data ?: (_state.value as? SourceState.Offline)?.lastData,
            lastUpdatedAtMs = (_state.value as? SourceState.Online)?.updatedAtMs ?: (_state.value as? SourceState.Offline)?.lastUpdatedAtMs
          )
          delay(2500)
          continue
        }

        val lastData = (_state.value as? SourceState.Online)?.data ?: (_state.value as? SourceState.Offline)?.lastData
        val lastAt = (_state.value as? SourceState.Online)?.updatedAtMs ?: (_state.value as? SourceState.Offline)?.lastUpdatedAtMs
        if (lastData == null) {
          _state.value = SourceState.Connecting
        }

        val wsClosed = kotlinx.coroutines.CompletableDeferred<String>()
        val req = runCatching {
          Request.Builder().url("ws://$targetHost:$safePort/").build()
        }.getOrElse { ex ->
          _state.value = SourceState.Offline(reason = "PC 地址无效: ${ex.message}", lastData = lastData, lastUpdatedAtMs = lastAt)
          delay(5000)
          continue
        }
        val ws = HttpClientFactory.createWebSocketClient(trustSelfSigned = false).newWebSocket(
          req,
          object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) {
              if (webSocket === activeSocket) backoffMs = 1500L
            }

            override fun onMessage(webSocket: WebSocket, text: String) {
              if (webSocket !== activeSocket) return
              try {
                val parsed = json.decodeFromString<PcMetrics>(text)
                _state.value = SourceState.Online(
                  data = parsed,
                  updatedAtMs = System.currentTimeMillis(),
                  detailNote = if (targetHost == "127.0.0.1") "USB 直连" else targetHost
                )
              } catch (_: Exception) {
              }
            }

            override fun onClosing(webSocket: WebSocket, code: Int, reason: String) {
              if (webSocket !== activeSocket) return
              wsClosed.complete(reason.ifBlank { "连接已关闭 ($code)" })
            }

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
              if (webSocket !== activeSocket) return
              wsClosed.complete(t.message ?: "无法连接 $targetHost:$safePort")
            }
          }
        )
        activeSocket = ws
        val reason = wsClosed.await()
        if (activeSocket === ws) activeSocket = null

        val prev = (_state.value as? SourceState.Online)?.data ?: (_state.value as? SourceState.Offline)?.lastData
        val prevAt = (_state.value as? SourceState.Online)?.updatedAtMs ?: (_state.value as? SourceState.Offline)?.lastUpdatedAtMs
        _state.value = SourceState.Offline(reason = reason, lastData = prev, lastUpdatedAtMs = prevAt)

        delay(backoffMs)
        backoffMs = (backoffMs * 2).coerceAtMost(10_000L)
      }
    }
  }

  fun parseMetrics(text: String): PcMetrics = json.decodeFromString(text)

  fun sendCommand(cmd: String, value: Int? = null): Boolean {
    val ws = activeSocket ?: return false
    val cleanCmd = cmd.trim()
    if (cleanCmd.isEmpty()) return false
    val payload = buildJsonObject {
      put("cmd", cleanCmd)
      if (value != null) put("value", value)
    }.toString()
    return ws.send(payload)
  }

  private suspend fun listenUdpDiscovery(port: Int) {
    try {
      DatagramSocket(null).use { sock ->
        discoverySocket = sock
        sock.reuseAddress = true
        sock.soTimeout = 2000
        sock.bind(InetSocketAddress(port))
        val buf = ByteArray(1024)
        while (currentCoroutineContext().isActive) {
          try {
            val packet = DatagramPacket(buf, buf.size)
            sock.receive(packet)
            val msg = String(packet.data, 0, packet.length, Charsets.UTF_8)
            val payload = json.decodeFromString<UdpDiscoveryPayload>(msg)
            if (payload.service == "framepad-pc") {
              discoveredHost = packet.address.hostAddress
            }
          } catch (_: Exception) {
          }
        }
      }
    } catch (_: Exception) {
    } finally {
      discoverySocket = null
    }
  }

  fun stop() {
    discoveryJob?.cancel()
    discoveryJob = null
    try { discoverySocket?.close() } catch (_: Exception) { }
    discoverySocket = null
    connectionJob?.cancel()
    connectionJob = null
    activeSocket?.cancel()
    activeSocket = null
  }
}
