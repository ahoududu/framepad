package com.framepad.data.pve

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

data class PveOverview(
  val nodes: List<PveNodeOverview>
) {
  val totalRunningVms: Int get() = nodes.sumOf { it.runningVms }
  val totalVms: Int get() = nodes.sumOf { it.totalVms }
  val totalRunningLxcs: Int get() = nodes.sumOf { it.runningLxcs }
  val totalLxcs: Int get() = nodes.sumOf { it.totalLxcs }
  val avgCpuPercent: Double
    get() = if (nodes.isEmpty()) 0.0 else (nodes.sumOf { it.cpuPercent } / nodes.size)
  val totalMemUsedGb: Double get() = nodes.sumOf { it.memoryUsedGb }
  val totalMemGb: Double get() = nodes.sumOf { it.memoryTotalGb }
}

data class PveNodeOverview(
  val node: String,
  val cpuPercent: Double,
  val load1m: Double,
  val memoryUsedGb: Double,
  val memoryTotalGb: Double,
  val uptimeSec: Long,
  val runningVms: Int,
  val totalVms: Int,
  val runningLxcs: Int,
  val totalLxcs: Int,
  val guests: List<PveGuestItem>,
  val storages: List<PveStorageItem>
)

data class PveGuestItem(
  val vmid: Int,
  val name: String,
  val type: String,
  val status: String,
  val cpuPercent: Double,
  val memUsedGb: Double,
  val memMaxGb: Double
)

data class PveStorageItem(
  val storage: String,
  val type: String,
  val usedGb: Double,
  val totalGb: Double
)

@Serializable
internal data class PveResponse<T>(val data: T)

@Serializable
internal data class PveClusterNodeDto(
  val node: String = "",
  val status: String = ""
)

@Serializable
internal data class PveNodeStatusDto(
  val cpu: Double = 0.0,
  val loadavg: List<String> = emptyList(),
  val memory: PveMemDto = PveMemDto(),
  val uptime: Long = 0L
)

@Serializable
internal data class PveMemDto(
  val used: Long = 0L,
  val total: Long = 0L
)

@Serializable
internal data class PveGuestDto(
  val vmid: Int = 0,
  val name: String = "",
  val status: String = "",
  val cpu: Double = 0.0,
  val mem: Long = 0L,
  val maxmem: Long = 0L
)

@Serializable
internal data class PveStorageDto(
  val storage: String = "",
  val type: String = "",
  val used: Long = 0L,
  val total: Long = 0L,
  @SerialName("active") val active: Int = 1
)
