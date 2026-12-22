package com.framepad.data.settings

import kotlinx.serialization.Serializable

@Serializable
enum class DashboardLayoutMode(val label: String) {
  STACKED("堆叠排布"),
  FLOATING("浮动排布")
}

@Serializable
enum class LayoutPreset(val label: String, val description: String) {
  BALANCED("均衡运维", "左57%相框 + 时钟/日程/PC/PVE/NAS"),
  FLOATING_IMMERSIVE("沉浸画框", "全屏照片底图 + 四角半透明自动轮换"),
  SMART_HOME("家居中控", "时钟/米家开关/全屋用电/日程"),
  TV_LIVING("电视客厅", "大号缩放1.18x + 沉浸相框与遥控适配"),
  OPS_WALL("运维大屏", "左47%相框 + 节点/温度墙/存储池轮换")
}

@Serializable
enum class StackedFramePosition(val label: String) {
  LEFT("相框在左"),
  RIGHT("相框在右")
}

@Serializable
enum class CalendarDefaultView(val label: String) {
  WEEK("周视图"),
  COLLAPSED("收起摘要"),
  MONTH("整月视图")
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
  ENERGY_POWER("全屋用电与功率", "实时总功率、设备功耗与国网电费统计"),
  HOME_APPLIANCES("家电与 UPS", "洗衣机、热水器、3D打印机与UPS状态")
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

  fun applyPreset(cfg: FramePadConfig, preset: LayoutPreset): FramePadConfig = when (preset) {
    LayoutPreset.BALANCED -> cfg.copy(
      layoutMode = cfg.layoutMode,
      stackedFramePosition = StackedFramePosition.LEFT,
      frameSplitRatio = 0.57f,
      stackedAutoRotateEnabled = false,
      stackedWidgetOrderCsv = DEFAULT_STACKED_ORDER,
      floatingTopLeftCsv = "CLOCK_ENV",
      floatingTopRightCsv = "CALENDAR_AGENDA",
      floatingBottomLeftCsv = "HAOS_ENV,PC_OVERVIEW",
      floatingBottomRightCsv = "PVE_CLUSTER,NAS_OVERVIEW",
      floatingAutoRotate = true,
      showCalendarCard = true,
      showPcCard = true,
      showPveCard = true,
      showOmvCard = true
    )
    LayoutPreset.FLOATING_IMMERSIVE -> cfg.copy(
      layoutMode = DashboardLayoutMode.FLOATING,
      stackedWidgetOrderCsv = DEFAULT_STACKED_ORDER,
      floatingBgAlpha = 0.42f,
      floatingCardScale = 1.0f,
      floatingAutoRotate = true,
      floatingShowPhotoMeta = true,
      floatingTopLeftCsv = DEFAULT_FLOATING_TOP_LEFT,
      floatingTopRightCsv = DEFAULT_FLOATING_TOP_RIGHT,
      floatingBottomLeftCsv = "HAOS_ENV,ENERGY_POWER,NAS_TEMPS",
      floatingBottomRightCsv = "PVE_CLUSTER,NAS_OVERVIEW,PC_OVERVIEW"
    )
    LayoutPreset.SMART_HOME -> cfg.copy(
      layoutMode = cfg.layoutMode,
      stackedFramePosition = StackedFramePosition.LEFT,
      frameSplitRatio = 0.58f,
      stackedAutoRotateEnabled = false,
      stackedWidgetOrderCsv = "CLOCK_ENV,HAOS_ENV,HOME_APPLIANCES,ENERGY_POWER,CALENDAR_AGENDA",
      floatingTopLeftCsv = "CLOCK_ENV",
      floatingTopRightCsv = "HAOS_ENV",
      floatingBottomLeftCsv = "HOME_APPLIANCES",
      floatingBottomRightCsv = "ENERGY_POWER,CALENDAR_AGENDA",
      floatingAutoRotate = true,
      showCalendarCard = true
    )
    LayoutPreset.TV_LIVING -> cfg.copy(
      layoutMode = DashboardLayoutMode.FLOATING,
      uiScale = 1.18f,
      floatingCardScale = 1.08f,
      floatingBgAlpha = 0.52f,
      floatingAutoRotate = true,
      floatingShowPhotoMeta = true,
      stackedWidgetOrderCsv = "CLOCK_ENV,HAOS_ENV,HOME_APPLIANCES,CALENDAR_AGENDA",
      floatingTopLeftCsv = "CLOCK_ENV",
      floatingTopRightCsv = "HAOS_ENV",
      floatingBottomLeftCsv = "HOME_APPLIANCES",
      floatingBottomRightCsv = "CALENDAR_AGENDA"
    )
    LayoutPreset.OPS_WALL -> cfg.copy(
      layoutMode = cfg.layoutMode,
      stackedFramePosition = StackedFramePosition.LEFT,
      frameSplitRatio = 0.47f,
      stackedAutoRotateEnabled = true,
      stackedPinnedCount = 2,
      stackedRotatePageSize = 3,
      widgetRotateIntervalSec = 10,
      stackedWidgetOrderCsv = "CLOCK_ENV,PC_OVERVIEW,PVE_NODES_DETAIL,NAS_TEMPS,NAS_VOLUMES,PVE_CLUSTER,NAS_OVERVIEW",
      floatingTopLeftCsv = "CLOCK_ENV",
      floatingTopRightCsv = "PC_OVERVIEW,PVE_CLUSTER",
      floatingBottomLeftCsv = "NAS_TEMPS,NAS_VOLUMES",
      floatingBottomRightCsv = "PVE_NODES_DETAIL,NAS_OVERVIEW",
      floatingAutoRotate = true,
      showCalendarCard = true,
      showPcCard = true,
      showPveCard = true,
      showOmvCard = true
    )
  }
}
