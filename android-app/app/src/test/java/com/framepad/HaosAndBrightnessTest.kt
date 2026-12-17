package com.framepad

import com.framepad.data.haos.HaosClient
import com.framepad.data.haos.HaosWatchConfig
import com.framepad.data.settings.FramePadConfig
import com.framepad.service.BrightnessScheduler
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalTime

class HaosAndBrightnessTest {

  @Test
  fun `parses haos sensors occupancy and controls`() {
    val json = """
      [
        {"entity_id":"sensor.room_temp","state":"23.4","attributes":{"device_class":"temperature","unit_of_measurement":"°C"}},
        {"entity_id":"sensor.room_hum","state":"48","attributes":{"device_class":"humidity","unit_of_measurement":"%"}},
        {"entity_id":"binary_sensor.desk_occupancy","state":"on","attributes":{}},
        {"entity_id":"light.study_lamp","state":"on","attributes":{"friendly_name":"书房台灯","brightness":128}},
        {"entity_id":"light.plug_indicator_light","state":"on","attributes":{"friendly_name":"插座 指示灯"}},
        {"entity_id":"climate.study_ac","state":"cool","attributes":{"friendly_name":"书房空调","temperature":25.5}},
        {"entity_id":"switch.tablet_charger","state":"off","attributes":{"friendly_name":"平板插座"}},
        {"entity_id":"switch.tablet_physical_control_locked","state":"off","attributes":{"friendly_name":"物理控制锁"}}
      ]
    """.trimIndent()

    val cfg = HaosWatchConfig(
      baseUrl = "http://10.1.1.9:8123",
      token = "tok",
      controlEntityIds = listOf("light.study_lamp"),
      tempEntityId = "",
      humidityEntityId = "",
      occupancyEntityId = "binary_sensor.desk_occupancy",
      chargerSwitchId = "switch.tablet_charger"
    )
    val overview = HaosClient().buildSnapshotForTest(json, cfg)
    assertEquals("23.4°C", overview.indoorTempC)
    assertEquals("48%", overview.indoorHumidityPct)
    assertEquals(true, overview.isOccupied)
    assertEquals("off", overview.chargerSwitchState)
    assertEquals(1, overview.controls.size)
    assertEquals(3, overview.allControllable.size)
    assertFalse(overview.allControllable.any { "indicator_light" in it.entityId || "physical_control" in it.entityId })
    assertEquals("书房台灯", overview.controls.first().friendlyName)
    assertEquals(50, overview.controls.first().brightnessPct)
    assertEquals("50%", overview.controls.first().extraLabel)
    val ac = overview.allControllable.first { it.entityId == "climate.study_ac" }
    assertEquals(25.5, ac.targetTempC ?: 0.0, 0.01)
    assertEquals("25.5°C", ac.extraLabel)
  }

  @Test
  fun `builds haos service_data payloads for light brightness and climate temp`() {
    val client = HaosClient()
    val lightPayload = client.buildCallServicePayload(11, "light.study_lamp", "light", "turn_on", """{"brightness_pct":75}""")
    assertTrue(lightPayload.contains(""""service_data":{"brightness_pct":75}"""))
    assertTrue(lightPayload.contains(""""entity_id":"light.study_lamp""""))
    val acPayload = client.buildCallServicePayload(12, "climate.study_ac", "climate", "set_temperature", """{"temperature":26.0}""")
    assertTrue(acPayload.contains(""""service":"set_temperature""""))
    assertTrue(acPayload.contains(""""temperature":26.0"""))
  }

  @Test
  fun `brightness scheduler respects time windows and occupancy`() {
    val day = BrightnessScheduler.decide(LocalTime.of(14, 0), true, true, null)
    assertEquals(0.70f, day.brightnessFraction, 0.01f)
    assertTrue(day.keepScreenAwake)

    val night = BrightnessScheduler.decide(LocalTime.of(1, 0), true, true, null)
    assertEquals(0.05f, night.brightnessFraction, 0.01f)
    assertFalse(night.keepScreenAwake)
    assertTrue(night.isNightWindow)

    val dayUnoccupied = BrightnessScheduler.decide(LocalTime.of(14, 0), true, true, false)
    assertFalse(dayUnoccupied.keepScreenAwake)
    assertFalse(dayUnoccupied.isNightWindow)

    val customCfg = FramePadConfig(dayStartHour = 9, dayBrightnessPct = 85, eveningStartHour = 19, eveningBrightnessPct = 30)
    val customDay = BrightnessScheduler.decide(LocalTime.of(10, 0), true, true, null, customCfg)
    assertEquals(0.85f, customDay.brightnessFraction, 0.01f)
  }
}
