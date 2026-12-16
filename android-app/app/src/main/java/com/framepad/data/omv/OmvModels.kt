package com.framepad.data.omv

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

data class OmvOverview(
  val cpuPercent: Double,
  val memPercent: Double,
  val maxSensorTempC: Double?,
  val sensors: List<OmvSensorItem>,
  val filesystems: List<OmvFsItem>,
  val rxMbps: Double,
  val txMbps: Double,
  val probeReady: Boolean,
  val workbenchReachable: Boolean
)

data class OmvSensorItem(
  val label: String,
  val valueC: Double,
  val type: String
)

data class OmvFsItem(
  val mountPoint: String,
  val usedTbOrGb: String,
  val totalTbOrGb: String,
  val percent: Double
)

@Serializable
internal data class GlancesQuicklookDto(
  val cpu: Double = 0.0,
  val mem: Double = 0.0
)

@Serializable
internal data class GlancesSensorDto(
  val label: String = "",
  val value: Double = 0.0,
  val type: String = ""
)

@Serializable
internal data class GlancesFsDto(
  @SerialName("mnt_point") val mntPoint: String = "",
  val size: Long = 0L,
  val used: Long = 0L,
  val percent: Double = 0.0
)

@Serializable
internal data class GlancesNetworkDto(
  @SerialName("interface_name") val interfaceName: String = "",
  @SerialName("bytes_recv_rate_per_sec") val bytesRecvRatePerSec: Double = 0.0,
  @SerialName("bytes_sent_rate_per_sec") val bytesSentRatePerSec: Double = 0.0
)
