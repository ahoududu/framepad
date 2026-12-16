package com.framepad.data.settings

import com.framepad.data.photo.PhotoProtocol
import com.framepad.data.photo.PhotoScaleMode
import com.framepad.data.photo.PhotoSortOrder
import kotlinx.serialization.Serializable

@Serializable
data class FramePadConfig(
  val pcHost: String = "127.0.0.1",
  val pcPort: Int = 19800,
  val pcAutoDiscover: Boolean = true,
  val pveBaseUrl: String = "",
  val pveNode: String = "",
  val pveToken: String = "",
  val pveTrustSelfSigned: Boolean = true,
  val omvBaseUrl: String = "http://10.1.1.8:61208",
  val omvWorkbenchUrl: String = "http://10.1.1.8",
  val photoProtocol: PhotoProtocol = PhotoProtocol.WEBDAV,
  val photoSortOrder: PhotoSortOrder = PhotoSortOrder.SHUFFLE,
  val photoScaleMode: PhotoScaleMode = PhotoScaleMode.FIT,
  val photoSourceUrl: String = "",
  val photoUsername: String = "",
  val photoPassword: String = "",
  val photoIntervalSec: Int = 20,
  val icsUrl: String = "",
  val customEventsJson: String = "[]",
  val haosBaseUrl: String = "",
  val haosToken: String = "",
  val haosEntityIds: String = "",
  val haosTempEntityId: String = "",
  val haosHumidityEntityId: String = "",
  val haosOccupancyEntityId: String = "",
  val haosChargerSwitchId: String = "",
  val autoBrightnessSchedule: Boolean = true,
  val dayStartHour: Int = 8,
  val dayBrightnessPct: Int = 70,
  val eveningStartHour: Int = 20,
  val eveningBrightnessPct: Int = 25,
  val nightStartHour: Int = 23,
  val nightBrightnessPct: Int = 5,
  val batteryProtectionEnabled: Boolean = true,
  val batteryMinPct: Int = 20,
  val batteryMaxPct: Int = 80,
  val pollIntervalSec: Int = 5,
  val keepScreenOn: Boolean = true,
  val frameSplitRatio: Float = 0.57f,
  val showCalendarCard: Boolean = true,
  val showPcCard: Boolean = true,
  val showPveCard: Boolean = true,
  val showOmvCard: Boolean = true,
  val showSparklines: Boolean = true,
  val cpuAlertThresholdPct: Int = 85,
  val tempAlertThresholdC: Int = 75,
  val diskAlertThresholdPct: Int = 85
)
