package com.framepad.data.network

import com.framepad.data.omv.OmvClient
import com.framepad.data.pc.SourceState
import com.framepad.data.pve.PveClient
import com.framepad.data.settings.FramePadConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import okhttp3.Request
import java.net.InetSocketAddress
import java.net.Socket

data class ProbeDiagnosticResult(
  val targetName: String,
  val endpoint: String,
  val ok: Boolean,
  val latencyMs: Long,
  val detail: String
)

object DiagnosticsRunner {

  suspend fun runAll(config: FramePadConfig): List<ProbeDiagnosticResult> = coroutineScope {
    val pcJob = async { probeTcp("Win PC WebSocket", config.pcHost, config.pcPort) }
    val omvGlancesJob = async { probeOmv(config) }
    val pveJob = async { probePve(config) }
    val haosJob = async { probeHttp("HAOS", config.haosBaseUrl) }
    listOf(pcJob.await(), omvGlancesJob.await(), pveJob.await(), haosJob.await())
  }

  private suspend fun probeTcp(name: String, host: String, port: Int): ProbeDiagnosticResult = withContext(Dispatchers.IO) {
    val cleanHost = host.trim()
    if (cleanHost.isEmpty()) {
      return@withContext ProbeDiagnosticResult(name, "未配置", false, 0, "未填主机地址")
    }
    val start = System.currentTimeMillis()
    return@withContext runCatching {
      Socket().use { sock ->
        sock.connect(InetSocketAddress(cleanHost, port), 2500)
      }
      ProbeDiagnosticResult(name, "$cleanHost:$port", true, System.currentTimeMillis() - start, "TCP 握手成功")
    }.getOrElse { ex ->
      ProbeDiagnosticResult(name, "$cleanHost:$port", false, System.currentTimeMillis() - start, ex.message ?: "连接失败")
    }
  }

  private suspend fun probeOmv(config: FramePadConfig): ProbeDiagnosticResult {
    val start = System.currentTimeMillis()
    val res = OmvClient().fetchOnce(config.omvBaseUrl, config.omvWorkbenchUrl)
    val ms = System.currentTimeMillis() - start
    return when (res) {
      is SourceState.Online -> if (res.data.probeReady) {
        ProbeDiagnosticResult("OMV NAS", config.omvBaseUrl, true, ms, "Glances 正常 (CPU ${res.data.cpuPercent}%)")
      } else {
        ProbeDiagnosticResult("OMV NAS", config.omvWorkbenchUrl, true, ms, "Workbench 可达，待启 Glances :61208")
      }
      is SourceState.Offline -> ProbeDiagnosticResult("OMV NAS", config.omvBaseUrl, false, ms, res.reason)
      else -> ProbeDiagnosticResult("OMV NAS", "未配置", false, ms, "未配置 OMV 地址")
    }
  }

  private suspend fun probePve(config: FramePadConfig): ProbeDiagnosticResult {
    val start = System.currentTimeMillis()
    val res = PveClient().fetchOnce(config.pveBaseUrl, config.pveNode, config.pveToken, config.pveTrustSelfSigned)
    val ms = System.currentTimeMillis() - start
    return when (res) {
      is SourceState.Online -> {
        val names = res.data.nodes.joinToString(", ") { it.node }
        ProbeDiagnosticResult("PVE 集群", config.pveBaseUrl, true, ms, "已连通 ${res.data.nodes.size} 个节点 ($names)")
      }
      is SourceState.Offline -> ProbeDiagnosticResult("PVE 集群", config.pveBaseUrl, false, ms, res.reason)
      else -> ProbeDiagnosticResult("PVE 集群", "未配置", false, ms, "未配置地址或 Token")
    }
  }

  private suspend fun probeHttp(name: String, rawUrl: String): ProbeDiagnosticResult = withContext(Dispatchers.IO) {
    val trimmed = rawUrl.trim().trimEnd('/')
    if (trimmed.isEmpty()) return@withContext ProbeDiagnosticResult(name, "未配置", false, 0, "未配置地址")
    val url = if (trimmed.startsWith("http://", true) || trimmed.startsWith("https://", true)) trimmed else "http://$trimmed"
    val start = System.currentTimeMillis()
    return@withContext runCatching {
      val client = HttpClientFactory.createClient(trustSelfSigned = true)
      val req = Request.Builder().url(url).head().build()
      client.newCall(req).execute().use { resp ->
        ProbeDiagnosticResult(name, url, resp.code in 200..499, System.currentTimeMillis() - start, "HTTP ${resp.code}")
      }
    }.getOrElse { ex ->
      ProbeDiagnosticResult(name, url, false, System.currentTimeMillis() - start, ex.message ?: "不可达")
    }
  }
}
