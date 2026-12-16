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
        {"entity_id":"light.study_lamp","state":"on","attributes":{"friendly_name":"书房台灯"}},
        {"entity_id":"switch.tablet_charger","state":"off","attributes":{"friendly_name":"平板插座"}}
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
    assertEquals(2, overview.allControllable.size)
    assertEquals("书房台灯", overview.controls.first().friendlyName)
  }

  @Test
  fun `brightness scheduler respects time windows and occupancy`() {
    val day = BrightnessScheduler.decide(LocalTime.of(14, 0), true, true, null)
    assertEquals(0.70f, day.brightnessFraction, 0.01f)
    assertTrue(day.keepScreenAwake)

    val night = BrightnessScheduler.decide(LocalTime.of(1, 0), true, true, null)
    assertEquals(0.05f, night.brightnessFraction, 0.01f)
    assertFalse(night.keepScreenAwake)

    val dayUnoccupied = BrightnessScheduler.decide(LocalTime.of(14, 0), true, true, false)
    assertFalse(dayUnoccupied.keepScreenAwake)

    val customCfg = FramePadConfig(dayStartHour = 9, dayBrightnessPct = 85, eveningStartHour = 19, eveningBrightnessPct = 30)
    val customDay = BrightnessScheduler.decide(LocalTime.of(10, 0), true, true, null, customCfg)
    assertEquals(0.85f, customDay.brightnessFraction, 0.01f)
  }
}
