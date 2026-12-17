package com.framepad

import com.framepad.data.haos.Floorplan3DScene
import com.framepad.data.haos.FloorplanParser
import com.framepad.data.haos.RoomKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FloorplanParserTest {

  @Test
  fun `parses picture elements yaml and resolves unavailable sibling entities`() {
    val yaml = """
      type: picture-elements
      image: http://10.1.1.26/static/images/ha/pmt_dark_20240108.png
      elements:
        - type: image
          name: 浩浩台灯
          entity: light.philips_cn_250367584_sread3_s_2
          tap_action:
            action: toggle
          image: http://10.1.1.26/static/images/ha/icons/light_bulb_off.png
          state_image:
            'on': http://10.1.1.26/static/images/ha/icons/light_bulb_on.png
          style:
            top: 12%
            left: 75%
            width: 6%
        - type: image
          name: 主卧吸顶灯
          entity: switch.zimi_cn_1063762378_dhkg01_on_p_2_1
          image: http://10.1.1.26/static/images/ha/icons/light_bulb_off.png
          state_image:
            'on': http://10.1.1.26/static/images/ha/icons/light_bulb_on.png
          style:
            top: 72.5%
            left: 79%
            width: 7%
    """.trimIndent()

    val parsed = FloorplanParser.parse(yaml)
    assertNotNull(parsed)
    val cfg = parsed!!
    assertEquals("http://10.1.1.26/static/images/ha/pmt_dark_20240108.png", cfg.backgroundImageUrl)
    assertEquals(2, cfg.elements.size)
    assertEquals("浩浩台灯", cfg.elements[0].name)
    assertEquals(12f, cfg.elements[0].topPct, 0.01f)
    assertEquals(75f, cfg.elements[0].leftPct, 0.01f)
    assertEquals("http://10.1.1.26/static/images/ha/icons/light_bulb_on.png", cfg.elements[0].onImageUrl)
    assertEquals(72.5f, cfg.elements[1].topPct, 0.01f)

    val liveStates = mapOf(
      "light.philips_cn_250367584_sread3_s_2" to "unavailable",
      "light.philips_cn_250367584_sread3_s_2_light" to "on",
      "switch.zimi_cn_1063762378_dhkg01_on_p_2_1" to "off"
    )
    assertEquals(
      "light.philips_cn_250367584_sread3_s_2_light",
      FloorplanParser.resolveEntityId(cfg.elements[0].entityId, liveStates)
    )
    assertEquals(
      "switch.zimi_cn_1063762378_dhkg01_on_p_2_1",
      FloorplanParser.resolveEntityId(cfg.elements[1].entityId, liveStates)
    )
  }

  @Test
  fun `projects true 3d floorplan geometry and room lighting states`() {
    assertTrue(Floorplan3DScene.rooms.size >= 10)
    assertTrue(Floorplan3DScene.wallBoxes.size >= 30)
    assertTrue(Floorplan3DScene.windowBoxes.isNotEmpty())
    assertTrue(Floorplan3DScene.furnitureBoxes.isNotEmpty())

    // Ceiling fixture must sit higher in 3D space than desk lamp
    assertTrue(Floorplan3DScene.lampHeight("主卧吸顶灯") > Floorplan3DScene.lampHeight("浩浩台灯"))

    // Perspective projection places elevated ceiling lamp higher on screen (smaller y) than floor anchor
    val floorPt = Floorplan3DScene.project(0.5f, 0.5f, 0f, yawDeg = -28f, pitchDeg = 38f, zoom = 1.05f, canvasWidth = 1000f, canvasHeight = 800f)
    val bulbPt = Floorplan3DScene.project(0.5f, 0.5f, 0.098f, yawDeg = -28f, pitchDeg = 38f, zoom = 1.05f, canvasWidth = 1000f, canvasHeight = 800f)
    assertTrue(bulbPt.y < floorPt.y)

    // Room floor warms up when lights turn on
    val offColor = Floorplan3DScene.floorColorFor(RoomKind.BEDROOM, 0)
    val onColor = Floorplan3DScene.floorColorFor(RoomKind.BEDROOM, 2)
    assertTrue(onColor.red > offColor.red)
  }
}
