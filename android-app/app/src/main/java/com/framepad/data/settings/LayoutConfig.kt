package com.framepad.data.settings

import kotlinx.serialization.Serializable

@Serializable
enum class DashboardLayoutMode(val label: String) {
  STACKED("堆叠排布"),
  FLOATING("浮动排布")
}

@Serializable
enum class StackedFramePosition(val label: String) {
  LEFT("相框在左"),
  RIGHT("相框在右")
}

@Serializable
enum class FloatingAnchor(val label: String) {
  TOP_LEFT("左上角"),
  TOP_RIGHT("右上角"),
  BOTTOM_LEFT("左下角"),
  BOTTOM_RIGHT("右下角")
}

@Serializable
enum class DashboardWidgetType(val label: String, val description: String) {
  CLOCK_ENV("时钟与环境", "大号时间、农历与温湿度电量"),
  CALENDAR_AGENDA("日历与日程", "支持卡片内原地展开周历与弹框月历"),
  PC_OVERVIEW("Win PC 概览", "主机 CPU / GPU / 内存与媒体控制"),
  PVE_CLUSTER("PVE 集群汇总", "多节点 CPU、内存与 VM/LXC 计数"),
  PVE_NODES_DETAIL("PVE 节点与虚机", "单节点负载、虚机状态与存储池明细"),
  NAS_OVERVIEW("存储 NAS 概览", "聚合 CPU / 内存 / 最高温 / 最满卷"),
  NAS_TEMPS("NAS 硬盘温度墙", "OMV 与威联通全部传感器温度阵列"),
  NAS_VOLUMES("NAS 存储卷容量", "各物理盘与存储池容量占用条"),
  HAOS_ENV("米家环境与开关", "室内温湿度、人体存在与快捷控制"),
  ENERGY_POWER("全屋用电与功率", "实时总功率、设备功耗与国网电费统计")
}

object LayoutConfigHelper {
  const val DEFAULT_STACKED_ORDER = "CLOCK_ENV,CALENDAR_AGENDA,PC_OVERVIEW,PVE_CLUSTER,NAS_OVERVIEW"
  const val DEFAULT_FLOATING_TOP_LEFT = "CLOCK_ENV"
  const val DEFAULT_FLOATING_TOP_RIGHT = "CALENDAR_AGENDA"
  const val DEFAULT_FLOATING_BOTTOM_LEFT = "NAS_TEMPS,NAS_VOLUMES"
  const val DEFAULT_FLOATING_BOTTOM_RIGHT = "PVE_CLUSTER,NAS_OVERVIEW,PC_OVERVIEW"

  fun parseWidgetList(csv: String): List<DashboardWidgetType> {
    if (csv.isBlank()) return emptyList()
    return csv.split(',', '，', ';')
      .map { it.trim() }
      .filter { it.isNotEmpty() }
      .mapNotNull { name -> runCatching { DashboardWidgetType.valueOf(name) }.getOrNull() }
      .distinct()
  }

  fun encodeWidgetList(items: List<DashboardWidgetType>): String =
    items.distinct().joinToString(",") { it.name }

  fun resolveStackedWidgets(cfg: FramePadConfig): List<DashboardWidgetType> {
    val parsed = parseWidgetList(cfg.stackedWidgetOrderCsv)
    val base = if (parsed.isNotEmpty()) parsed else parseWidgetList(DEFAULT_STACKED_ORDER)
    return base.filter { widget ->
      when (widget) {
        DashboardWidgetType.CALENDAR_AGENDA -> cfg.showCalendarCard
        DashboardWidgetType.PC_OVERVIEW -> cfg.showPcCard
        DashboardWidgetType.PVE_CLUSTER -> cfg.showPveCard
        DashboardWidgetType.NAS_OVERVIEW -> cfg.showOmvCard
        else -> true
      }
    }
  }

  /**
   * Computes which stacked widgets should be displayed on the current rotation tick.
   * Keeps top [pinnedCount] fixed, and pages the remaining widgets in groups of [pageSize].
   */
  fun computeStackedVisibleSlice(
    allEnabled: List<DashboardWidgetType>,
    autoRotate: Boolean,
    pinnedCount: Int,
    pageSize: Int,
    tick: Int
  ): Pair<List<DashboardWidgetType>, Pair<Int, Int>> {
    if (!autoRotate || allEnabled.isEmpty()) {
      return allEnabled to (1 to 1)
    }
    val safePinned = pinnedCount.coerceIn(0, allEnabled.size)
    val pinned = allEnabled.take(safePinned)
    val pool = allEnabled.drop(safePinned)
    if (pool.isEmpty()) {
      return pinned to (1 to 1)
    }
    val safePageSize = pageSize.coerceIn(1, pool.size)
    val pages = pool.chunked(safePageSize)
    val pageIdx = ((tick % pages.size) + pages.size) % pages.size
    return (pinned + pages[pageIdx]) to ((pageIdx + 1) to pages.size)
  }

  fun anchorWidgets(cfg: FramePadConfig, anchor: FloatingAnchor): List<DashboardWidgetType> {
    val csv = when (anchor) {
      FloatingAnchor.TOP_LEFT -> cfg.floatingTopLeftCsv
      FloatingAnchor.TOP_RIGHT -> cfg.floatingTopRightCsv
      FloatingAnchor.BOTTOM_LEFT -> cfg.floatingBottomLeftCsv
      FloatingAnchor.BOTTOM_RIGHT -> cfg.floatingBottomRightCsv
    }
    return parseWidgetList(csv)
  }
}
