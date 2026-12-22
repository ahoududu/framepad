package com.framepad

import com.framepad.data.settings.CalendarDefaultView
import com.framepad.data.settings.DashboardLayoutMode
import com.framepad.data.settings.DashboardWidgetType
import com.framepad.data.settings.FloatingAnchor
import com.framepad.data.settings.FramePadConfig
import com.framepad.data.settings.LayoutConfigHelper
import com.framepad.data.settings.LayoutPreset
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

  @Test
  fun `layout presets configure mode split ratio and widgets consistently`() {
    val base = FramePadConfig()
    val floating = LayoutConfigHelper.applyPreset(base, LayoutPreset.FLOATING_IMMERSIVE)
    assertEquals(DashboardLayoutMode.FLOATING, floating.layoutMode)
    assertEquals(0.42f, floating.floatingBgAlpha, 0.001f)
    assertEquals(1.0f, floating.floatingCardScale, 0.001f)

    val ops = LayoutConfigHelper.applyPreset(base, LayoutPreset.OPS_WALL)
    assertEquals(DashboardLayoutMode.STACKED, ops.layoutMode)
    assertEquals(0.47f, ops.frameSplitRatio, 0.001f)
    assertTrue(ops.stackedAutoRotateEnabled)
    assertTrue(LayoutConfigHelper.resolveStackedWidgets(ops).contains(DashboardWidgetType.PVE_NODES_DETAIL))
    assertTrue(DashboardWidgetType.PVE_NODES_DETAIL in LayoutConfigHelper.anchorWidgets(ops, FloatingAnchor.BOTTOM_RIGHT))

    val smartFloating = LayoutConfigHelper.applyPreset(base.copy(layoutMode = DashboardLayoutMode.FLOATING), LayoutPreset.SMART_HOME)
    assertEquals(DashboardLayoutMode.FLOATING, smartFloating.layoutMode)
    assertEquals(listOf(DashboardWidgetType.HOME_APPLIANCES), LayoutConfigHelper.anchorWidgets(smartFloating, FloatingAnchor.BOTTOM_LEFT))
    assertEquals(listOf(DashboardWidgetType.HAOS_ENV), LayoutConfigHelper.anchorWidgets(smartFloating, FloatingAnchor.TOP_RIGHT))

    val tvLiving = LayoutConfigHelper.applyPreset(base, LayoutPreset.TV_LIVING)
    assertEquals(DashboardLayoutMode.FLOATING, tvLiving.layoutMode)
    assertEquals(1.18f, tvLiving.uiScale, 0.001f)
    assertEquals(listOf(DashboardWidgetType.CLOCK_ENV), LayoutConfigHelper.anchorWidgets(tvLiving, FloatingAnchor.TOP_LEFT))
    assertEquals(listOf(DashboardWidgetType.HOME_APPLIANCES), LayoutConfigHelper.anchorWidgets(tvLiving, FloatingAnchor.BOTTOM_LEFT))
  }

  @Test
  fun `calendar default view defaults to week view`() {
    val cfg = FramePadConfig()
    assertEquals(CalendarDefaultView.WEEK, cfg.calendarDefaultView)
  }
}
