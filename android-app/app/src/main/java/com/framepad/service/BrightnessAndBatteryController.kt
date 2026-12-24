package com.framepad.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import com.framepad.data.settings.FramePadConfig
import java.time.LocalTime

data class BatteryStatus(
  val levelPercent: Int = -1,
  val isCharging: Boolean = false,
  val tempCelsius: Float? = null,
  val hasBattery: Boolean = false,
  val guardNote: String = "未读取电池"
)

object BrightnessScheduler {

  data class ScheduleDecision(
    val brightnessFraction: Float,
    val keepScreenAwake: Boolean,
    val periodLabel: String,
    val isNightWindow: Boolean
  )

  fun decide(
    now: LocalTime = LocalTime.now(),
    autoScheduleEnabled: Boolean,
    userKeepScreenOn: Boolean,
    haosOccupied: Boolean?,
    config: FramePadConfig = FramePadConfig()
  ): ScheduleDecision {
    val hour = now.hour
    val dayStart = config.dayStartHour.coerceIn(5, 11)
    val eveningStart = config.eveningStartHour.coerceIn(16, 22)
    val nightStart = config.nightStartHour.coerceIn((eveningStart + 1).coerceAtMost(23), 23)

    val inDay = hour in dayStart until eveningStart
    val inEvening = hour in eveningStart until nightStart
    val inNight = !inDay && !inEvening

    val dayPct = config.dayBrightnessPct.coerceIn(10, 100)
    val evPct = config.eveningBrightnessPct.coerceIn(5, 80)
    val nightPct = config.nightBrightnessPct.coerceIn(3, 50)
    val (fraction, label) = when {
      !autoScheduleEnabled -> -1f to "系统亮度"
      inDay -> (dayPct / 100f) to "日间 ${dayPct}%"
      inEvening -> (evPct / 100f) to "护眼 ${evPct}%"
      else -> (nightPct / 100f) to "夜间 ${nightPct}%"
    }

    val nightOrClockKeepAwake = config.autoNightClockMode || config.autoNightUnoccupiedMinutes > 0
    val keepAwake = when {
      !userKeepScreenOn -> false
      haosOccupied == false && nightOrClockKeepAwake -> true
      haosOccupied == false -> false
      haosOccupied == true -> true
      !autoScheduleEnabled -> true
      config.autoNightClockMode -> true
      else -> inDay || inEvening
    }
    return ScheduleDecision(fraction, keepAwake, label, inNight)
  }
}

class BatteryMonitor(private val context: Context, private val onUpdate: (BatteryStatus) -> Unit) {
  private var registered = false

  private val receiver = object : BroadcastReceiver() {
    override fun onReceive(ctx: Context?, intent: Intent?) {
      if (intent == null) return
      val present = intent.getBooleanExtra(BatteryManager.EXTRA_PRESENT, true)
      val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
      val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, 100).coerceAtLeast(1)
      val pct = if (present && level >= 0) (level * 100 / scale) else -1
      val hasBatt = present && pct in 0..100
      val status = intent.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
      val charging = status == BatteryManager.BATTERY_STATUS_CHARGING || status == BatteryManager.BATTERY_STATUS_FULL
      val rawTemp = intent.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, -1)
      val tempC = if (hasBatt && rawTemp > 0) rawTemp / 10f else null
      val note = when {
        !hasBatt -> "外接电源常供电（电视盒子/无电池）"
        pct in 0..20 -> "低电量 建议开启充电"
        pct >= 80 -> "高电量 建议断开充电防鼓包"
        else -> "健康保护区间"
      }
      onUpdate(BatteryStatus(pct, charging, tempC, hasBatt, note))
    }
  }

  fun start() {
    if (registered) return
    val sticky = context.registerReceiver(receiver, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
    if (sticky != null) receiver.onReceive(context, sticky)
    registered = true
  }

  fun stop() {
    if (!registered) return
    runCatching { context.unregisterReceiver(receiver) }
    registered = false
  }
}
