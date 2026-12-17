package com.framepad

import com.framepad.data.settings.DashboardWidgetType
import com.framepad.data.settings.FloatingAnchor
import com.framepad.data.settings.FramePadConfig
import com.framepad.data.settings.LayoutConfigHelper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LayoutConfigTest {

  @Test
  fun `parses widget csv ignoring duplicates and invalid entries`() {
    val parsed = LayoutConfigHelper.parseWidgetList("CLOCK_ENV, INVALID_ONE, NAS_TEMPS, CLOCK_ENV, PVE_NODES_DETAIL")
    assertEquals(
      listOf(DashboardWidgetType.CLOCK_ENV, DashboardWidgetType.NAS_TEMPS, DashboardWidgetType.PVE_NODES_DETAIL),
      parsed
    )
  }

  @Test
  fun `stacked slice keeps pinned items fixed and rotates lower page`() {
    val all = listOf(
      DashboardWidgetType.CLOCK_ENV,
      DashboardWidgetType.CALENDAR_AGENDA,
      DashboardWidgetType.PC_OVERVIEW,
      DashboardWidgetType.PVE_CLUSTER,
      DashboardWidgetType.NAS_TEMPS,
      DashboardWidgetType.NAS_VOLUMES
    )

    val (page0, info0) = LayoutConfigHelper.computeStackedVisibleSlice(all, autoRotate = true, pinnedCount = 2, pageSize = 2, tick = 0)
    assertEquals(1 to 2, info0)
    assertEquals(
      listOf(DashboardWidgetType.CLOCK_ENV, DashboardWidgetType.CALENDAR_AGENDA, DashboardWidgetType.PC_OVERVIEW, DashboardWidgetType.PVE_CLUSTER),
      page0
    )

    val (page1, info1) = LayoutConfigHelper.computeStackedVisibleSlice(all, autoRotate = true, pinnedCount = 2, pageSize = 2, tick = 1)
    assertEquals(2 to 2, info1)
    assertEquals(
      listOf(DashboardWidgetType.CLOCK_ENV, DashboardWidgetType.CALENDAR_AGENDA, DashboardWidgetType.NAS_TEMPS, DashboardWidgetType.NAS_VOLUMES),
      page1
    )
  }

  @Test
  fun `legacy card visibility flags filter matching stacked widgets`() {
    val cfg = FramePadConfig(showCalendarCard = false, showPcCard = false)
    val resolved = LayoutConfigHelper.resolveStackedWidgets(cfg)
    assertFalse(DashboardWidgetType.CALENDAR_AGENDA in resolved)
    assertFalse(DashboardWidgetType.PC_OVERVIEW in resolved)
    assertTrue(DashboardWidgetType.CLOCK_ENV in resolved)
    assertTrue(DashboardWidgetType.NAS_OVERVIEW in resolved)
  }

  @Test
  fun `floating anchor lists parse configured corner slots`() {
    val cfg = FramePadConfig(
      floatingTopLeftCsv = "CLOCK_ENV",
      floatingBottomRightCsv = "NAS_TEMPS,PVE_NODES_DETAIL"
    )
    assertEquals(listOf(DashboardWidgetType.CLOCK_ENV), LayoutConfigHelper.anchorWidgets(cfg, FloatingAnchor.TOP_LEFT))
    assertEquals(listOf(DashboardWidgetType.NAS_TEMPS, DashboardWidgetType.PVE_NODES_DETAIL), LayoutConfigHelper.anchorWidgets(cfg, FloatingAnchor.BOTTOM_RIGHT))
  }
}
