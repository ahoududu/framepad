package com.framepad

import com.framepad.data.haos.ApplianceAutomationRule
import com.framepad.data.haos.ApplianceRuleAction
import com.framepad.data.haos.HaosClient
import com.framepad.data.haos.HaosPickerCategory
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
        {"entity_id":"sensor.outdoor_north_temp","state":"6.2","attributes":{"friendly_name":"室外温湿度北 温度","device_class":"temperature","unit_of_measurement":"°C"}},
        {"entity_id":"weather.pizhou","state":"cloudy","attributes":{"friendly_name":"邳州天气 邳州","condition_desc":"多云","temperature":3.8,"temperature_unit":"°C","wind_bearing":"西南风"}},
        {"entity_id":"weather.zhenjiang","state":"sunny","attributes":{"friendly_name":"镇江天气 镇江","condition_desc":"晴","temperature":4.4,"humidity":63,"pressure":1026.0,"visibility":6.0,"wind_speed":3.0,"aqi":"80","forecast_minutely":"未来2小时不会下雨","temperature_unit":"°C","wind_bearing":"东北风","forecast":[{"datetime":"2026-12-17T00:00:00+08:00","condition":"partlycloudy","native_temperature":5.0,"native_templow":0.0,"native_precipitation":0.0}]}},
        {"entity_id":"sun.sun","state":"below_horizon","attributes":{"next_rising":"2026-12-17T22:56:29+00:00","next_setting":"2026-12-18T09:00:16+00:00"}},
        {"entity_id":"text.xiaomi_cn_keting_play_text_a_5_1","state":"","attributes":{"friendly_name":"小爱客厅 播放文本"}},
        {"entity_id":"camera.living_c700","state":"idle","attributes":{"friendly_name":"小米C700"}},
        {"entity_id":"binary_sensor.desk_occupancy","state":"on","attributes":{}},
        {"entity_id":"binary_sensor.balcony_window","state":"on","attributes":{"friendly_name":"主卧阳台窗","device_class":"window"}},
        {"entity_id":"light.study_lamp","state":"on","attributes":{"friendly_name":"书房台灯","brightness":128}},
        {"entity_id":"light.plug_indicator_light","state":"on","attributes":{"friendly_name":"插座 指示灯"}},
        {"entity_id":"climate.study_ac","state":"cool","attributes":{"friendly_name":"书房空调","temperature":25.5,"current_temperature":18.2,"hvac_modes":["off","cool","heat","dry"]}},
        {"entity_id":"fan.air_purifier","state":"on","attributes":{"friendly_name":"空气净化器","percentage":60}},
        {"entity_id":"switch.tablet_charger","state":"off","attributes":{"friendly_name":"平板插座"}},
        {"entity_id":"switch.tablet_physical_control_locked","state":"off","attributes":{"friendly_name":"物理控制锁"}},
        {"entity_id":"sensor.last_electricity_usage_7657","state":"10.65","attributes":{"device_class":"energy","unit_of_measurement":"kWh"}},
        {"entity_id":"sensor.month_electricity_usage_7657","state":"560","attributes":{"device_class":"energy","unit_of_measurement":"kWh"}},
        {"entity_id":"sensor.month_electricity_charge_7657","state":"274","attributes":{"device_class":"monetary","unit_of_measurement":"CNY"}},
        {"entity_id":"sensor.template_state_grid_7657_dangqian_jieti","state":"第一阶梯","attributes":{}},
        {"entity_id":"sensor.cuco_cn_958201458_v3_electric_power_p_11_2","state":"57","attributes":{"friendly_name":"pve12  功耗参数 电功率（单位：1W）","device_class":"power","unit_of_measurement":"W"}},
        {"entity_id":"sensor.cuco_v3_3eb1_electric_power","state":"63.0","attributes":{"friendly_name":"pve12 电功率（单位：1W）","device_class":"power","unit_of_measurement":"W"}},
        {"entity_id":"sensor.cuco_v3_3eb1_power_cost_today","state":"1.02","attributes":{"friendly_name":"pve12 日电量","device_class":"energy","unit_of_measurement":"kWh"}},
        {"entity_id":"sensor.zimi_zncz01_13f5_electric_power","state":"150.0","attributes":{"friendly_name":"小阳台供电 电功率","device_class":"power","unit_of_measurement":"W"}},
        {"entity_id":"sensor.zimi_zncz01_13f5_electric_power_2","state":"1.5","attributes":{"friendly_name":"小阳台供电 功率","device_class":"power","unit_of_measurement":"W"}}
      ]
    """.trimIndent()

    val cfg = HaosWatchConfig(
      baseUrl = "http://10.1.1.9:8123",
      token = "tok",
      controlEntityIds = listOf("light.study_lamp"),
      tempEntityId = "",
      humidityEntityId = "",
      weatherEntityId = "weather.zhenjiang",
      occupancyEntityId = "binary_sensor.desk_occupancy",
      chargerSwitchId = "switch.tablet_charger"
    )
    val overview = HaosClient().buildSnapshotForTest(json, cfg)
    assertEquals("23.4°C", overview.indoorTempC)
    assertEquals("48%", overview.indoorHumidityPct)
    assertEquals("6.2°C", overview.outdoorTempC)
    assertEquals("镇江 晴 · 4.4°C · 东北风", overview.weatherSummary)
    val wd = overview.weatherDetail!!
    assertEquals("63%", wd.humidityPct)
    assertEquals("1026.0 hPa", wd.pressureText)
    assertEquals("6.0 km", wd.visibilityText)
    assertEquals("未来2小时不会下雨", wd.forecastMinutely)
    assertEquals("80", wd.aqi)
    assertEquals(1, wd.dailyForecasts.size)
    assertEquals(5.0, wd.dailyForecasts.first().tempHighC ?: 0.0, 0.01)
    assertEquals(2, overview.candidatesFor(HaosPickerCategory.WEATHER).size)
    assertEquals(2, overview.candidatesFor(HaosPickerCategory.TEMPERATURE).size)
    assertEquals(1, overview.candidatesFor(HaosPickerCategory.CHARGER_SWITCH).size)
    assertEquals(4, overview.candidatesFor(HaosPickerCategory.CONTROLLABLE).size)
    assertEquals(1, overview.speakers.size)
    assertEquals(1, overview.cameras.size)
    assertEquals(listOf("主卧阳台窗"), overview.securityAlerts)
    assertEquals(true, overview.isOccupied)
    assertEquals("off", overview.chargerSwitchState)
    assertEquals(1, overview.controls.size)
    assertEquals(4, overview.allControllable.size)
    assertFalse(overview.allControllable.any { "indicator_light" in it.entityId || "physical_control" in it.entityId })
    assertEquals("书房台灯", overview.controls.first().friendlyName)
    assertEquals(50, overview.controls.first().brightnessPct)
    assertEquals("50%", overview.controls.first().extraLabel)
    val ac = overview.allControllable.first { it.entityId == "climate.study_ac" }
    assertEquals(25.5, ac.targetTempC ?: 0.0, 0.01)
    assertEquals(18.2, ac.currentTempC ?: 0.0, 0.01)
    assertEquals(listOf("off", "cool", "heat", "dry"), ac.hvacModes)
    assertEquals("制冷 25.5°C", ac.extraLabel)
    val fan = overview.allControllable.first { it.entityId == "fan.air_purifier" }
    assertEquals(60, fan.fanPercentage)
    assertEquals("60%", fan.extraLabel)
    val energy = overview.energySummary!!
    assertEquals(207.0, energy.totalPowerWatts, 0.1)
    assertEquals(10.65, energy.lastDayKwh ?: 0.0, 0.01)
    assertEquals(560.0, energy.monthKwh ?: 0.0, 0.01)
    assertEquals("第一阶梯", energy.currentTier)
    assertEquals(2, energy.powerDevices.size)
    assertEquals(1.02, energy.powerDevices.first { it.name == "pve12" }.todayKwh ?: 0.0, 0.01)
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

    // With Night Clock enabled, screen must stay awake dimly at night (instead of locking off)
    val nightClockCfg = FramePadConfig(autoNightClockMode = true, eveningStartHour = 22, nightStartHour = 21)
    val nightClock = BrightnessScheduler.decide(LocalTime.of(23, 30), true, true, null, nightClockCfg)
    assertTrue(nightClock.isNightWindow)
    assertTrue(nightClock.keepScreenAwake)
  }

  @Test
  fun `parses haos history json into indoor outdoor and humidity series`() {
    val body = """
      [
        [
          {"entity_id":"sensor.in_t","state":"22.1","last_changed":"2026-12-17T01:00:00+00:00"},
          {"state":"unavailable","last_changed":"2026-12-17T02:00:00+00:00"},
          {"state":"23.4","last_changed":"2026-12-17T03:00:00+00:00"}
        ],
        [
          {"entity_id":"sensor.out_t","state":"3.2","last_changed":"2026-12-17T01:00:00+00:00"},
          {"state":"5.8","last_changed":"2026-12-17T03:00:00+00:00"}
        ]
      ]
    """.trimIndent()
    val (inPts, outPts, humPts) = HaosClient().parseHistoryResponse(body, "sensor.in_t", "sensor.out_t", null)
    assertEquals(2, inPts.size)
    assertEquals(22.1f, inPts[0].value, 0.01f)
    assertEquals(23.4f, inPts[1].value, 0.01f)
    assertEquals(2, outPts.size)
    assertEquals(3.2f, outPts[0].value, 0.01f)
    assertTrue(humPts.isEmpty())
  }

  @Test
  fun `builds home appliances summary and weather warnings from haos states`() {
    val statesJson = """
      [
        {"entity_id":"binary_sensor.zhenjiang_warning","state":"on","attributes":{"friendly_name":"镇江天气 预警","title":"道路结冰黄色预警"}},
        {"entity_id":"sensor.mibx2_t24_aeba_run_status","state":"washing","attributes":{"friendly_name":"洗衣机 运行状态"}},
        {"entity_id":"sensor.mibx2_t24_aeba_left_time","state":"38","attributes":{}},
        {"entity_id":"sensor.haier_outwatertemp","state":"42.0","attributes":{}},
        {"entity_id":"binary_sensor.haier_flamestatus","state":"on","attributes":{}},
        {"entity_id":"sensor.a1_03919d_print_status","state":"running","attributes":{}},
        {"entity_id":"sensor.a1_03919d_print_progress","state":"65","attributes":{}},
        {"entity_id":"sensor.qnapups_status_2","state":"Online","attributes":{}},
        {"entity_id":"sensor.qnapups_battery_charge_2","state":"100","attributes":{}},
        {"entity_id":"sensor.qnapups_load_2","state":"22","attributes":{}}
      ]
    """.trimIndent()
    val ov = HaosClient().buildSnapshotForTest(
      statesJson,
      HaosWatchConfig("http://10.1.1.21:8123", "tok", emptyList(), "", "", "", "", "", "")
    )
    assertEquals(listOf("道路结冰黄色预警"), ov.weatherWarnings)
    val items = ov.appliances?.items.orEmpty()
    assertEquals(4, items.size)
    assertEquals("洗涤中", items[0].statusText)
    assertTrue(items[0].isActive)
    assertEquals("🔥 加热中", items[1].statusText)
    assertEquals("打印中 65%", items[2].statusText)
    assertEquals("Online", items[3].statusText)
  }

  @Test
  fun `builds appliance controls network status and rain window warning`() {
    val statesJson = """
      [
        {"entity_id":"sensor.pfsense_interface_wan_status_2","state":"no carrier","attributes":{}},
        {"entity_id":"sensor.pfsense_gateway_langw_status_2","state":"online","attributes":{}},
        {"entity_id":"sensor.haier_outwatertemp","state":"42.0","attributes":{}},
        {"entity_id":"number.haier_targettemp","state":"42","attributes":{}},
        {"entity_id":"sensor.mibx2_run_status","state":"washing","attributes":{}},
        {"entity_id":"button.mibx2_pause","state":"unknown","attributes":{}},
        {"entity_id":"binary_sensor.rain_sensor","state":"on","attributes":{"friendly_name":"领普雨水传感器"}},
        {"entity_id":"binary_sensor.balcony_win","state":"on","attributes":{"device_class":"window","friendly_name":"阳台窗"}}
      ]
    """.trimIndent()
    val ov = HaosClient().buildSnapshotForTest(
      statesJson,
      HaosWatchConfig("http://10.1.1.21:8123", "tok", emptyList(), "", "", "", "", "", "", doorbellEntityId = "binary_sensor.rain_sensor")
    )
    assertTrue(ov.doorbellTriggered == true)
    val ap = ov.appliances!!
    assertTrue(!ap.networkHealthy)
    assertTrue(ap.rainDetected)
    assertEquals(1, ap.openWindowsCount)
    val heater = ap.items.first { it.category == "heater" }
    assertEquals(42, heater.targetTempC)
    assertEquals("number.haier_targettemp", heater.tempNumberEntityId)
    val washer = ap.items.first { it.category == "washer" }
    assertEquals("button.mibx2_pause", washer.pauseButtonEntityId)
  }

  @Test
  fun `builds rich yuba and kitchen stove appliance controls and select options`() {
    val statesJson = """
      [
        {"entity_id":"switch.zinguo_b5m_3d31_heating","state":"on","attributes":{"friendly_name":"浴霸 加热/制热1"}},
        {"entity_id":"sensor.zinguo_b5m_3d31_temperature","state":"26.0","attributes":{"friendly_name":"浴霸 温度","unit_of_measurement":"°C"}},
        {"entity_id":"select.zinguo_b5m_3d31_link","state":"Warm1","attributes":{"friendly_name":"浴霸 联动","options":["Noset","Warm1"]}},
        {"entity_id":"switch.cykj_cn_752673387_jyj22_on_p_2_1","state":"on","attributes":{"friendly_name":"米家净烟机P1 电源"}},
        {"entity_id":"fan.cykj_cn_752673387_jyj22_s_3_fan_control","state":"on","attributes":{"friendly_name":"米家净烟机P1 风机控制","percentage":75}},
        {"entity_id":"sensor.cykj_cn_752673387_jyj22_pm2_5_density_p_4_4","state":"38","attributes":{"friendly_name":"PM2.5"}},
        {"entity_id":"sensor.cykj_jyj22_27bc_left_stove_level","state":"2","attributes":{"friendly_name":"左灶"}}
      ]
    """.trimIndent()
    val client = HaosClient()
    val ov = client.buildSnapshotForTest(
      statesJson,
      HaosWatchConfig("http://10.1.1.21:8123", "tok", emptyList(), "", "", "", "", "", "")
    )
    val items = ov.appliances?.items.orEmpty()
    assertTrue(items.any { it.category == "yuba" && it.isActive && "暖风1" in it.statusText })
    assertTrue(items.any { it.category == "kitchen_stove" && it.isActive && "燃气灶" in it.statusText })
    assertEquals(3, ov.applianceEntities["yuba"]?.size)
    assertEquals(4, ov.applianceEntities["kitchen_stove"]?.size)
    val notif = client.buildCallServicePayload(20, "", "persistent_notification", "create", """{"title":"t","message":"m"}""")
    assertFalse(notif.contains("\"target\""))
  }

  @Test
  fun `builds space zones occupancy water leak alerts and xiaoai directive payload`() {
    val statesJson = """
      [
        {"entity_id":"binary_sensor.linp_cn_1_occupancy_sensor_p_2_1","state":"on","attributes":{"friendly_name":"客厅人在传感器 全局无人有人状态","device_class":"occupancy"}},
        {"entity_id":"binary_sensor.linp_cn_2_occupancy_sensor_p_2_1","state":"off","attributes":{"friendly_name":"主卧人在传感器 全局状态","device_class":"occupancy"}},
        {"entity_id":"sensor.客厅_temperature","state":"22.5","attributes":{"friendly_name":"客厅温度","device_class":"temperature"}},
        {"entity_id":"binary_sensor.kitchen_leak","state":"on","attributes":{"friendly_name":"厨房水浸传感器","device_class":"moisture"}},
        {"entity_id":"light.living_main","state":"on","attributes":{"friendly_name":"客厅主灯"}},
        {"entity_id":"switch.xiaomi_rr6r00_c3b1_eco","state":"on","attributes":{"friendly_name":"客厅空调 ECO"}}
      ]
    """.trimIndent()
    val client = HaosClient()
    val ov = client.buildSnapshotForTest(
      statesJson,
      HaosWatchConfig("http://10.1.1.21:8123", "tok", listOf("light.living_main"), "", "", "", "", "", "")
    )
    assertEquals(listOf("厨房水浸传感器"), ov.waterLeakAlerts)
    val living = ov.spaceZones.firstOrNull { it.name == "客厅" }
    assertTrue(living != null && living.occupied == true && living.activeDeviceCount >= 1)
    assertTrue(ov.applianceEntities["climate_features"]?.any { it.entityId.endsWith("_eco") } == true)
    val directivePayload = client.buildCallServicePayload(
      25,
      "text.xiaomi_lx06_5004_execute_text_directive",
      "text",
      "set_value",
      """{"value":"打开客厅空调"}"""
    )
    assertTrue(directivePayload.contains("\"domain\":\"text\""))
    assertTrue(directivePayload.contains("\"service\":\"set_value\""))
    assertTrue(directivePayload.contains("execute_text_directive"))

    val washerPauseRule = ApplianceAutomationRule(
      id = "washer_disinfectant",
      category = "washer",
      title = "剩17分钟暂停加消毒液",
      triggerType = "numeric_lte",
      watchEntityId = "sensor.mibx2_t24_aeba_left_time",
      guardEntityId = "sensor.mibx2_t24_aeba_run_status",
      triggerValue = "17",
      requirePositive = true,
      oneShot = true,
      actionEntityId = "button.mibx2_t24_aeba_pause",
      actionCommand = "press",
      speakText = "请加入消毒液后继续洗衣",
      speakerEntityIds = listOf("text.xiaomi_lx06_5004_play_text"),
      extraActions = listOf(
        ApplianceRuleAction(entityId = "switch.balcony_light", command = "turn_on", label = "开阳台灯"),
        ApplianceRuleAction(command = "xiaoai_directive", value = "打开阳台灯", label = "小爱静默开灯")
      )
    )
    val autoPayload = client.buildAutomationConfigPayload("framepad_wash_17", washerPauseRule)
    assertTrue(autoPayload.contains("button.press"))
    assertTrue(autoPayload.contains("switch.turn_on"))
    assertTrue(autoPayload.contains("execute_text_directive"))
    assertTrue(autoPayload.contains("\"below\":17.5"))
    assertTrue(autoPayload.contains("\"above\":0"))
    assertTrue(autoPayload.contains("automation.turn_off"))
    assertTrue(autoPayload.contains("sensor.mibx2_t24_aeba_run_status"))
  }

  @Test
  fun `deduplicates parent-child power topology and handles cycles safely`() {
    val statesJson = """
      [
        {"entity_id":"sensor.zimi_cn_1186139359_zncz01_electric_power_p_3_1","state":"140","attributes":{"friendly_name":"小阳台供电 功耗参数 电功率","unit_of_measurement":"W","device_class":"power"}},
        {"entity_id":"sensor.cuco_cn_958201458_v3_electric_power_p_11_2","state":"53","attributes":{"friendly_name":"pve12 功耗参数 电功率","unit_of_measurement":"W","device_class":"power"}},
        {"entity_id":"sensor.router_power","state":"12","attributes":{"friendly_name":"主卧路由器 功耗参数 电功率","unit_of_measurement":"W","device_class":"power"}},
        {"entity_id":"sensor.excl_power","state":"30","attributes":{"friendly_name":"测试插座 功耗参数 电功率","unit_of_measurement":"W","device_class":"power"}}
      ]
    """.trimIndent()
    val topoJson = """
      {
        "parents": {
          "sensor.cuco_cn_958201458_v3_electric_power_p_11_2": "sensor.zimi_cn_1186139359_zncz01_electric_power_p_3_1"
        },
        "excluded": ["sensor.excl_power"]
      }
    """.trimIndent()
    val client = HaosClient()
    val ov = client.buildSnapshotForTest(
      statesJson,
      HaosWatchConfig("http://10.1.1.21:8123", "tok", emptyList(), "", "", "", "", "", "", "", topoJson)
    )
    val energy = ov.energySummary!!
    assertEquals(152.0, energy.totalPowerWatts, 0.1)
    assertEquals(235.0, energy.rawSumPowerWatts, 0.1)
    assertEquals(83.0, energy.deduplicatedWatts, 0.1)
    val balcony = energy.powerDevices.first { "1186139359" in it.entityId }
    assertEquals(1, balcony.childrenCount)
    assertEquals(53.0, balcony.childrenWatts, 0.1)
    assertEquals(87.0, balcony.unaccountedWatts!!, 0.1)
    val pve = energy.powerDevices.first { "958201458" in it.entityId }
    assertEquals("小阳台供电", pve.parentName)
    assertFalse(pve.countsTowardTotal)

    val url72 = client.buildHistoryUrl("http://10.1.1.21:8123", listOf("sensor.in_t", "sensor.out_t"), 72)
    assertTrue(url72.contains("end_time="))
    assertTrue(url72.contains("minimal_response"))
  }

  @Test
  fun `auto-discovers brand-new haos plugins semantically and applies user-taught schema`() {
    val statesJson = """
      [
        {"entity_id":"sensor.midea_washer_remain_min","state":"17","attributes":{"friendly_name":"美的洗衣机 剩余时间","unit_of_measurement":"min"}},
        {"entity_id":"sensor.midea_washer_state","state":"washing","attributes":{"friendly_name":"美的洗衣机 状态"}},
        {"entity_id":"button.midea_washer_hold","state":"unknown","attributes":{"friendly_name":"美的洗衣机 暂停"}},
        {"entity_id":"vacuum.roborock_s8_robot","state":"docked","attributes":{"friendly_name":"石头扫拖机器人"}},
        {"entity_id":"switch.tuya_mystery_device_sw","state":"on","attributes":{"friendly_name":"卧室神秘新设备"}}
      ]
    """.trimIndent()
    val devicesJson = """
      [
        {"id":"dev_midea_1","name":"美的滚筒洗衣机","manufacturer":"Midea","model":"MG100"},
        {"id":"dev_roborock_1","name":"石头 S8","manufacturer":"Roborock","model":"S8"},
        {"id":"dev_tuya_1","name":"卧室神秘新设备","manufacturer":"Tuya","model":"TY-01"}
      ]
    """.trimIndent()
    val entityRegJson = """
      [
        {"entity_id":"sensor.midea_washer_remain_min","device_id":"dev_midea_1","platform":"midea_ac_lan"},
        {"entity_id":"sensor.midea_washer_state","device_id":"dev_midea_1","platform":"midea_ac_lan"},
        {"entity_id":"button.midea_washer_hold","device_id":"dev_midea_1","platform":"midea_ac_lan"},
        {"entity_id":"vacuum.roborock_s8_robot","device_id":"dev_roborock_1","platform":"roborock"},
        {"entity_id":"switch.tuya_mystery_device_sw","device_id":"dev_tuya_1","platform":"tuya"}
      ]
    """.trimIndent()
    val learnedJson = """
      {
        "deviceCategoryOverrides": { "dev_tuya_1": "yuba" },
        "roleBindings": { "washer.left_time": "sensor.midea_washer_remain_min", "washer.run_status": "sensor.midea_washer_state", "washer.pause": "button.midea_washer_hold" }
      }
    """.trimIndent()

    val client = HaosClient()
    val ov = client.buildSnapshotForTest(
      statesJson = statesJson,
      config = HaosWatchConfig("http://10.1.1.21:8123", "tok", emptyList(), "", "", "", "", "", "", "", "{}", learnedJson),
      devicesJson = devicesJson,
      entityRegJson = entityRegJson
    )
    assertTrue(ov.platformCounts.containsKey("midea_ac_lan"))
    assertTrue(ov.platformCounts.containsKey("roborock"))
    val washer = ov.appliances?.items?.firstOrNull { it.category == "washer" }
    assertTrue(washer != null && washer.isActive && "17 分钟" in washer.detailText)
    assertEquals("button.midea_washer_hold", washer?.pauseButtonEntityId)
    val tuyaDev = ov.discoveredDevices.first { it.deviceKey == "dev_tuya_1" }
    assertTrue(tuyaDev.isUserTaught)
    assertEquals("yuba", tuyaDev.inferredCategory)
    assertTrue(ov.applianceEntities["yuba"]?.any { it.entityId == "switch.tuya_mystery_device_sw" } == true)

    val bypassRouterStates = """
      [
        {"entity_id":"sensor.ikuai_wan_ip","state":"153.101.189.193","attributes":{"friendly_name":"iKuai Wan_ip"}},
        {"entity_id":"sensor.pfsense_interface_wan_status_2","state":"no carrier","attributes":{}},
        {"entity_id":"sensor.pfsense_gateway_langw_status_2","state":"online","attributes":{}}
      ]
    """.trimIndent()
    val netOv = client.buildSnapshotForTest(
      bypassRouterStates,
      HaosWatchConfig("http://10.1.1.21:8123", "tok", emptyList(), "", "", "", "", "", "")
    )
    assertTrue(netOv.appliances?.networkHealthy == true)
    assertTrue(netOv.appliances?.networkStatusText?.contains("153.101.189.193") == true)

    val mediaRouterSceneStates = """
      [
        {"entity_id":"media_player.miir_ir01_tv","state":"on","attributes":{"friendly_name":"客厅小米红外电视","source":"频道+","source_list":["频道+","频道-","HDMI1"]}},
        {"entity_id":"media_player.xiaomi_cn_lx06_speaker","state":"playing","attributes":{"friendly_name":"客厅小爱音箱","volume_level":0.45,"is_volume_muted":false,"media_title":"晴天"}},
        {"entity_id":"sensor.ikuai_wan_ip","state":"153.101.189.193","attributes":{"friendly_name":"iKuai Wan_ip"}},
        {"entity_id":"sensor.ikuai_upload","state":"12.4","attributes":{"unit_of_measurement":"MB/s"}},
        {"entity_id":"sensor.ikuai_download","state":"58.2","attributes":{"unit_of_measurement":"MB/s"}},
        {"entity_id":"button.ikuai_reconnect_wan","state":"unknown","attributes":{"friendly_name":"重连WAN"}},
        {"entity_id":"sensor.pfsense_gateway_langw_status_2","state":"online","attributes":{"friendly_name":"pfsense Gateway LANGW status"}},
        {"entity_id":"sensor.pfsense_gateway_langw_delay_2","state":"8.5","attributes":{}},
        {"entity_id":"sensor.pfsense_gateway_langw_loss_2","state":"0.0","attributes":{}},
        {"entity_id":"scene.good_night","state":"scening","attributes":{"friendly_name":"晚安场景"}},
        {"entity_id":"automation.auto_curtain","state":"on","attributes":{"friendly_name":"日落关窗帘"}},
        {"entity_id":"notify.xiao_mi_10s","state":"unknown","attributes":{"friendly_name":"小米10S"}},
        {"entity_id":"conversation.home_assistant","state":"unknown","attributes":{"friendly_name":"Home Assistant"}}
      ]
    """.trimIndent()
    val fullOv = client.buildSnapshotForTest(
      mediaRouterSceneStates,
      HaosWatchConfig("http://10.1.1.21:8123", "tok", emptyList(), "", "", "", "", "", "")
    )
    assertEquals(2, fullOv.mediaPlayers.size)
    val irTv = fullOv.mediaPlayers.first { it.entityId == "media_player.miir_ir01_tv" }
    assertEquals(listOf("频道+", "频道-", "HDMI1"), irTv.sourceList)
    val xiaoai = fullOv.mediaPlayers.first { it.entityId == "media_player.xiaomi_cn_lx06_speaker" }
    assertEquals(0.45f, xiaoai.volumeLevel ?: 0f, 0.001f)
    assertEquals("153.101.189.193", fullOv.routerStats?.wanIp)
    assertEquals("58.2MB/s", fullOv.routerStats?.downloadRate)
    assertEquals("button.ikuai_reconnect_wan", fullOv.routerStats?.reconnectButtonId)
    assertEquals(1, fullOv.routerStats?.gateways?.size)
    assertEquals("8.5ms · 丢包 0.0%", fullOv.routerStats?.gateways?.first()?.third)
    assertEquals(2, fullOv.haosScenesAndAutomations.size)
    assertEquals(1, fullOv.notifyTargets.size)
    assertTrue(fullOv.hasAssist)
  }
}
