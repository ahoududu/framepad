package com.framepad.data.pc

import kotlinx.serialization.Serializable

@Serializable
data class PcMetrics(
  val type: String = "pc_metrics",
  val timestamp: Long = 0L,
  val hostname: String = "",
  val cpu: PcCpuMetrics = PcCpuMetrics(),
  val gpu: PcGpuMetrics? = null,
  val memory: PcMemoryMetrics = PcMemoryMetrics(),
  val network: PcNetworkMetrics = PcNetworkMetrics()
)

@Serializable
data class PcCpuMetrics(
  val name: String = "CPU",
  val usagePercent: Double = 0.0,
  val tempCelsius: Double? = null,
  val powerWatts: Double? = null
)

@Serializable
data class PcGpuMetrics(
  val name: String = "GPU",
  val usagePercent: Double = 0.0,
  val tempCelsius: Double? = null,
  val vramUsedGb: Double? = null,
  val vramTotalGb: Double? = null
)

@Serializable
data class PcMemoryMetrics(
  val usedGb: Double = 0.0,
  val totalGb: Double = 0.0,
  val usagePercent: Double = 0.0
)

@Serializable
data class PcNetworkMetrics(
  val uploadMbps: Double = 0.0,
  val downloadMbps: Double = 0.0
)

@Serializable
data class UdpDiscoveryPayload(
  val service: String = "",
  val wsPort: Int = 19800,
  val host: String = ""
)

sealed interface SourceState<out T> {
  data object Unconfigured : SourceState<Nothing>
  data object Connecting : SourceState<Nothing>
  data class Online<T>(val data: T, val updatedAtMs: Long, val detailNote: String? = null) : SourceState<T>
  data class Offline<T>(val reason: String, val lastData: T? = null, val lastUpdatedAtMs: Long? = null) : SourceState<T>
}
