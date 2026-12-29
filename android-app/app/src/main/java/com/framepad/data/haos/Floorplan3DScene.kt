package com.framepad.data.haos

import androidx.compose.ui.graphics.Color
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

internal enum class RoomKind {
  LIVING, DINING, KITCHEN, BEDROOM, BATHROOM, CORRIDOR, BALCONY, STORAGE, BAY_WINDOW
}

internal data class RoomFloor3D(
  val id: String,
  val label: String,
  val x0: Float,
  val y0: Float,
  val x1: Float,
  val y1: Float,
  val kind: RoomKind
)

internal data class Box3D(
  val x0: Float,
  val y0: Float,
  val z0: Float,
  val x1: Float,
  val y1: Float,
  val z1: Float,
  val topColor: Color,
  val sideColor: Color,
  val edgeColor: Color? = null,
  val isTranslucent: Boolean = false
)

internal data class Vec3(val x: Float, val y: Float, val z: Float)

internal data class ScreenPt(val x: Float, val y: Float, val depth: Float, val scale: Float)

internal data class Floorplan3DModel(
  val centerX: Float,
  val centerY: Float,
  val rooms: List<RoomFloor3D>,
  val wallBoxes: List<Box3D>,
  val windowBoxes: List<Box3D>,
  val furnitureBoxes: List<Box3D>
)

internal object Floorplan3DScene {
  const val CENTER_X = 0.49f
  const val CENTER_Y = 0.48f

  val rooms: List<RoomFloor3D> = listOf(
    RoomFloor3D("small_balcony", "小阳台", 0.205f, 0.118f, 0.395f, 0.222f, RoomKind.BALCONY),
    RoomFloor3D("dining", "餐厅", 0.205f, 0.222f, 0.395f, 0.422f, RoomKind.DINING),
    RoomFloor3D("living", "客厅", 0.121f, 0.422f, 0.395f, 0.789f, RoomKind.LIVING),
    RoomFloor3D("big_balcony", "大阳台", 0.121f, 0.789f, 0.395f, 0.878f, RoomKind.BALCONY),
    RoomFloor3D("kitchen", "厨房", 0.395f, 0.118f, 0.525f, 0.366f, RoomKind.KITCHEN),
    RoomFloor3D("storage", "储物", 0.395f, 0.366f, 0.620f, 0.422f, RoomKind.STORAGE),
    RoomFloor3D("corridor", "走廊", 0.395f, 0.422f, 0.702f, 0.523f, RoomKind.CORRIDOR),
    RoomFloor3D("bathroom", "主卫", 0.702f, 0.366f, 0.862f, 0.523f, RoomKind.BATHROOM),
    RoomFloor3D("xiaowu", "小屋", 0.525f, 0.118f, 0.766f, 0.366f, RoomKind.BEDROOM),
    RoomFloor3D("xiaowu_bay", "", 0.605f, 0.082f, 0.702f, 0.118f, RoomKind.BAY_WINDOW),
    RoomFloor3D("grandma", "奶奶屋", 0.395f, 0.523f, 0.618f, 0.752f, RoomKind.BEDROOM),
    RoomFloor3D("master", "主卧", 0.618f, 0.523f, 0.862f, 0.820f, RoomKind.BEDROOM),
    RoomFloor3D("master_bay", "", 0.685f, 0.820f, 0.815f, 0.868f, RoomKind.BAY_WINDOW)
  )

  private val wallColorTop = Color(0xFF475569)
  private val wallColorSide = Color(0xFF283548)
  private val wallColorEdge = Color(0xFF7DD3FC).copy(alpha = 0.35f)
  private val lowWallTop = Color(0xFF3B4A62)
  private val lowWallSide = Color(0xFF222E42)
  private val glassTop = Color(0xAA67E8F9)
  private val glassSide = Color(0x8838BDF8)
  private val glassEdge = Color(0xFFBAE6FD).copy(alpha = 0.75f)

  // Architectural wall prisms extracted from pmt_bright.png
  val wallBoxes: List<Box3D> = listOf(
    wall(0.1129f, 0.4062f, 0.129f, 0.885f),
    wall(0.8548f, 0.3594f, 0.871f, 0.8281f),
    wall(0.1935f, 0.1094f, 0.2097f, 0.430f),
    wall(0.6129f, 0.5156f, 0.629f, 0.8281f),
    wall(0.3871f, 0.5156f, 0.4032f, 0.7969f),
    wall(0.5161f, 0.1094f, 0.5323f, 0.375f),
    wall(0.7581f, 0.1094f, 0.7742f, 0.375f),
    wall(0.6935f, 0.5156f, 0.8548f, 0.5312f),
    wall(0.3871f, 0.1094f, 0.4032f, 0.25f),
    wall(0.4032f, 0.5156f, 0.5484f, 0.5312f),
    wall(0.3871f, 0.3594f, 0.5161f, 0.375f),
    wall(0.5323f, 0.3594f, 0.629f, 0.375f),
    wall(0.4032f, 0.738f, 0.454f, 0.758f),
    wall(0.562f, 0.738f, 0.6129f, 0.758f),
    wall(0.5323f, 0.1094f, 0.608f, 0.125f),
    wall(0.698f, 0.1094f, 0.7581f, 0.125f),
    wall(0.6935f, 0.3594f, 0.7581f, 0.375f),
    wall(0.3226f, 0.7812f, 0.3871f, 0.7969f),
    wall(0.629f, 0.8125f, 0.6935f, 0.8281f),
    wall(0.8065f, 0.8125f, 0.8226f, 0.870f),
    wall(0.3871f, 0.375f, 0.4032f, 0.4219f),
    wall(0.6935f, 0.375f, 0.7097f, 0.4219f),
    wall(0.129f, 0.7812f, 0.1774f, 0.7969f),
    wall(0.5968f, 0.5156f, 0.6129f, 0.5312f),
    wall(0.6774f, 0.8281f, 0.6935f, 0.870f),
    wall(0.5968f, 0.0781f, 0.6129f, 0.1094f),
    wall(0.6935f, 0.0781f, 0.7097f, 0.1094f),
    wall(0.4032f, 0.1094f, 0.4355f, 0.125f),
    wall(0.2097f, 0.1094f, 0.228f, 0.130f),
    wall(0.2097f, 0.211f, 0.236f, 0.228f),
    wall(0.3871f, 0.3281f, 0.4032f, 0.3594f),
    wall(0.6129f, 0.375f, 0.629f, 0.408f),
    wall(0.174f, 0.4062f, 0.1935f, 0.430f),
    wall(0.6935f, 0.4844f, 0.7097f, 0.5156f),
    wall(0.8226f, 0.8125f, 0.8548f, 0.8281f),
    wall(0.366f, 0.211f, 0.3871f, 0.228f),
    wall(0.7742f, 0.3594f, 0.7903f, 0.375f)
  )

  // Raised window sills + translucent 3D glass panes
  val windowBoxes: List<Box3D> = buildWindowPrisms(
    listOf(
      QuadRect(0.129f, 0.872f, 0.387f, 0.886f),  // 大阳台大窗
      QuadRect(0.226f, 0.109f, 0.387f, 0.125f),  // 小阳台北窗
      QuadRect(0.693f, 0.856f, 0.807f, 0.870f),  // 主卧南飘窗
      QuadRect(0.610f, 0.078f, 0.696f, 0.090f),  // 小屋北飘窗
      QuadRect(0.436f, 0.109f, 0.516f, 0.125f),  // 厨房北窗
      QuadRect(0.464f, 0.742f, 0.556f, 0.758f),  // 奶奶屋南窗
      QuadRect(0.387f, 0.797f, 0.403f, 0.875f),  // 大阳台东侧窗
      QuadRect(0.790f, 0.357f, 0.855f, 0.372f),  // 厕所北窗
      QuadRect(0.129f, 0.406f, 0.174f, 0.422f)   // 入户防盗门
    )
  )

  // Minimalist 3D furniture inside rooms for rich architectural depth
  val furnitureBoxes: List<Box3D> = listOf(
    // Entrance Shoe Cabinet (original cyan bar in hallway)
    furn(0.132f, 0.492f, 0.002f, 0.212f, 0.520f, 0.036f, Color(0xFF0EA5E9), Color(0xFF0369A1)),
    // Living room L-Sofa (West side)
    furn(0.140f, 0.565f, 0.002f, 0.205f, 0.720f, 0.026f, Color(0xFF475569), Color(0xFF334155)),
    furn(0.140f, 0.565f, 0.026f, 0.160f, 0.720f, 0.040f, Color(0xFF64748B), Color(0xFF475569)),
    furn(0.205f, 0.675f, 0.002f, 0.250f, 0.720f, 0.024f, Color(0xFF475569), Color(0xFF334155)),
    // Coffee Table + TV Console (East living wall)
    furn(0.228f, 0.605f, 0.002f, 0.285f, 0.650f, 0.018f, Color(0xFF785A40), Color(0xFF543C29)),
    furn(0.348f, 0.575f, 0.002f, 0.382f, 0.705f, 0.022f, Color(0xFF334155), Color(0xFF1E293B)),
    // Dining Table (Dining room)
    furn(0.265f, 0.285f, 0.002f, 0.338f, 0.365f, 0.028f, Color(0xFF8C6239), Color(0xFF5D4024)),
    // Kitchen L-Countertop
    furn(0.465f, 0.130f, 0.002f, 0.514f, 0.345f, 0.032f, Color(0xFF64748B), Color(0xFF475569)),
    furn(0.405f, 0.130f, 0.002f, 0.465f, 0.175f, 0.032f, Color(0xFF64748B), Color(0xFF475569)),
    // 小屋 Study Desks (浩浩 & 糖糖) & Bed
    furn(0.715f, 0.130f, 0.002f, 0.755f, 0.225f, 0.028f, Color(0xFFA16207), Color(0xFF713F12)),
    furn(0.715f, 0.260f, 0.002f, 0.755f, 0.345f, 0.028f, Color(0xFFA16207), Color(0xFF713F12)),
    furn(0.540f, 0.132f, 0.002f, 0.628f, 0.265f, 0.022f, Color(0xFFCBD5E1), Color(0xFF94A3B8)), // 小屋床
    furn(0.545f, 0.132f, 0.022f, 0.622f, 0.155f, 0.038f, Color(0xFF92400E), Color(0xFF78350F)),
    // 奶奶屋 Bed + Wardrobe
    furn(0.455f, 0.555f, 0.002f, 0.585f, 0.680f, 0.022f, Color(0xFFCBD5E1), Color(0xFF94A3B8)),
    furn(0.455f, 0.555f, 0.022f, 0.585f, 0.575f, 0.038f, Color(0xFF78350F), Color(0xFF5C280B)),
    furn(0.405f, 0.540f, 0.002f, 0.440f, 0.700f, 0.068f, Color(0xFF6B4F35), Color(0xFF4A3623)),
    // 主卧 King Bed + Nightstands + Wardrobe
    furn(0.665f, 0.570f, 0.002f, 0.805f, 0.710f, 0.024f, Color(0xFFE2E8F0), Color(0xFF94A3B8)),
    furn(0.665f, 0.570f, 0.024f, 0.805f, 0.592f, 0.042f, Color(0xFF78350F), Color(0xFF5C280B)),
    furn(0.818f, 0.540f, 0.002f, 0.852f, 0.720f, 0.070f, Color(0xFF6B4F35), Color(0xFF4A3623)), // 主卧衣柜
    // 主卫 Vanity & Toilet & Shower Glass
    furn(0.818f, 0.435f, 0.002f, 0.852f, 0.510f, 0.030f, Color(0xFFCBD5E1), Color(0xFF64748B)),
    furn(0.768f, 0.375f, 0.002f, 0.850f, 0.425f, 0.008f, Color(0xFF1E3A5F), Color(0xFF0F2540))
  )

  private fun wall(x0: Float, y0: Float, x1: Float, y1: Float): Box3D =
    Box3D(x0, y0, 0f, x1, y1, 0.092f, wallColorTop, wallColorSide, wallColorEdge)

  private fun furn(x0: Float, y0: Float, z0: Float, x1: Float, y1: Float, z1: Float, top: Color, side: Color): Box3D =
    Box3D(x0, y0, z0, x1, y1, z1, top, side, Color.White.copy(alpha = 0.14f))

  private data class QuadRect(val x0: Float, val y0: Float, val x1: Float, val y1: Float)

  private fun buildWindowPrisms(rects: List<QuadRect>): List<Box3D> {
    val out = ArrayList<Box3D>(rects.size * 2)
    rects.forEach { r ->
      out.add(Box3D(r.x0, r.y0, 0f, r.x1, r.y1, 0.022f, lowWallTop, lowWallSide, wallColorEdge))
      out.add(Box3D(r.x0, r.y0, 0.022f, r.x1, r.y1, 0.084f, glassTop, glassSide, glassEdge, isTranslucent = true))
    }
    return out
  }

  /**
   * Projects normalized floorplan coordinates `(nx, ny, nz)` into 2D screen coordinates
   * with full 360-degree yaw orbit and 3D perspective camera projection.
   */
  val defaultModel: Floorplan3DModel by lazy {
    Floorplan3DModel(
      centerX = CENTER_X,
      centerY = CENTER_Y,
      rooms = rooms,
      wallBoxes = wallBoxes,
      windowBoxes = windowBoxes,
      furnitureBoxes = furnitureBoxes
    )
  }

  /**
   * Parses a server-hosted `scene-3d.json` payload into a rotatable [Floorplan3DModel].
   */
  fun fromJson(jsonText: String): Floorplan3DModel? = runCatching {
    val root = org.json.JSONObject(jsonText)
    val cx = root.optDouble("centerX", 0.5).toFloat()
    val cy = root.optDouble("centerY", 0.5).toFloat()

    fun parseColor(raw: String?, fallback: Color): Color {
      if (raw.isNullOrBlank()) return fallback
      val hex = raw.trim().removePrefix("#")
      val v = hex.toLongOrNull(16) ?: return fallback
      return when (hex.length) {
        6 -> Color(0xFF000000L or v)
        8 -> Color(v)
        else -> fallback
      }
    }

    val roomsArr = root.optJSONArray("rooms")
    val parsedRooms = mutableListOf<RoomFloor3D>()
    if (roomsArr != null) {
      for (i in 0 until roomsArr.length()) {
        val o = roomsArr.optJSONObject(i) ?: continue
        val kind = o.optString("kind", "LIVING").uppercase().let { k ->
          runCatching { RoomKind.valueOf(k) }.getOrDefault(RoomKind.LIVING)
        }
        parsedRooms.add(
          RoomFloor3D(
            id = o.optString("id", "r$i"),
            label = o.optString("label", ""),
            x0 = o.optDouble("x0", 0.0).toFloat(),
            y0 = o.optDouble("y0", 0.0).toFloat(),
            x1 = o.optDouble("x1", 0.0).toFloat(),
            y1 = o.optDouble("y1", 0.0).toFloat(),
            kind = kind
          )
        )
      }
    }

    val wallsArr = root.optJSONArray("walls")
    val parsedWalls = mutableListOf<Box3D>()
    if (wallsArr != null) {
      for (i in 0 until wallsArr.length()) {
        val o = wallsArr.optJSONObject(i) ?: continue
        val h = o.optDouble("h", 0.092).toFloat()
        parsedWalls.add(
          Box3D(
            o.optDouble("x0").toFloat(), o.optDouble("y0").toFloat(), o.optDouble("z0", 0.0).toFloat(),
            o.optDouble("x1").toFloat(), o.optDouble("y1").toFloat(), o.optDouble("z1", h.toDouble()).toFloat(),
            wallColorTop, wallColorSide, wallColorEdge
          )
        )
      }
    }

    val winsArr = root.optJSONArray("windows")
    val parsedWindows = mutableListOf<Box3D>()
    if (winsArr != null) {
      for (i in 0 until winsArr.length()) {
        val o = winsArr.optJSONObject(i) ?: continue
        val x0 = o.optDouble("x0").toFloat()
        val y0 = o.optDouble("y0").toFloat()
        val x1 = o.optDouble("x1").toFloat()
        val y1 = o.optDouble("y1").toFloat()
        parsedWindows.add(Box3D(x0, y0, 0f, x1, y1, 0.022f, lowWallTop, lowWallSide, wallColorEdge))
        parsedWindows.add(Box3D(x0, y0, 0.022f, x1, y1, 0.084f, glassTop, glassSide, glassEdge, isTranslucent = true))
      }
    }

    val furnArr = root.optJSONArray("furniture")
    val parsedFurn = mutableListOf<Box3D>()
    if (furnArr != null) {
      for (i in 0 until furnArr.length()) {
        val o = furnArr.optJSONObject(i) ?: continue
        val top = parseColor(o.optString("topColor"), Color(0xFF785A40))
        val side = parseColor(o.optString("sideColor"), Color(0xFF543C29))
        parsedFurn.add(
          Box3D(
            o.optDouble("x0").toFloat(), o.optDouble("y0").toFloat(), o.optDouble("z0", 0.0).toFloat(),
            o.optDouble("x1").toFloat(), o.optDouble("y1").toFloat(), o.optDouble("z1", 0.032).toFloat(),
            top, side, Color.White.copy(alpha = 0.14f)
          )
        )
      }
    }

    if (parsedRooms.isEmpty() && parsedWalls.isEmpty()) return@runCatching null
    Floorplan3DModel(cx, cy, parsedRooms, parsedWalls, parsedWindows, parsedFurn)
  }.getOrNull()

  fun project(
    nx: Float,
    ny: Float,
    nz: Float,
    yawDeg: Float,
    pitchDeg: Float,
    zoom: Float,
    canvasWidth: Float,
    canvasHeight: Float,
    centerX: Float = CENTER_X,
    centerY: Float = CENTER_Y
  ): ScreenPt {
    val wx = nx - centerX
    val wy = ny - centerY
    val wz = nz

    val yawRad = Math.toRadians(yawDeg.toDouble())
    val cosY = cos(yawRad).toFloat()
    val sinY = sin(yawRad).toFloat()

    val rx = wx * cosY - wy * sinY
    val ry = wx * sinY + wy * cosY

    // pitchDeg: elevation angle above floor (e.g. 38° = architectural 3D, 90° = pure top-down)
    val tiltFromTopRad = Math.toRadians((90f - pitchDeg.coerceIn(15f, 89f)).toDouble())
    val cosA = cos(tiltFromTopRad).toFloat()
    val sinA = sin(tiltFromTopRad).toFloat()

    val viewY = ry * cosA - wz * sinA
    val camDist = 2.45f
    val depth = (camDist - (ry * sinA + wz * cosA)).coerceAtLeast(0.45f)
    val focal = 2.45f
    val persp = focal / depth
    val baseScale = min(canvasWidth, canvasHeight) * 0.92f * zoom

    return ScreenPt(
      x = canvasWidth * 0.5f + rx * persp * baseScale,
      y = canvasHeight * 0.52f + viewY * persp * baseScale,
      depth = depth,
      scale = persp * baseScale
    )
  }

  /**
   * Maps a normalized `(nx, ny)` point into rotated camera space `(camDepth, dotViewNormalX, dotViewNormalY, dotViewNormalZ)`
   * to support accurate back-face culling and directional lighting.
   */
  fun viewSpaceVector(
    nx: Float,
    ny: Float,
    nz: Float,
    yawDeg: Float,
    pitchDeg: Float,
    centerX: Float = CENTER_X,
    centerY: Float = CENTER_Y
  ): Vec3 {
    val wx = nx - centerX
    val wy = ny - centerY
    val yawRad = Math.toRadians(yawDeg.toDouble())
    val cosY = cos(yawRad).toFloat()
    val sinY = sin(yawRad).toFloat()
    val rx = wx * cosY - wy * sinY
    val ry = wx * sinY + wy * cosY
    val tiltFromTopRad = Math.toRadians((90f - pitchDeg.coerceIn(15f, 89f)).toDouble())
    val cosA = cos(tiltFromTopRad).toFloat()
    val sinA = sin(tiltFromTopRad).toFloat()
    val viewY = ry * cosA - nz * sinA
    val camZ = ry * sinA + nz * cosA // points toward camera!
    return Vec3(rx, viewY, camZ)
  }

  fun roomContains(room: RoomFloor3D, leftPct: Float, topPct: Float): Boolean {
    val nx = leftPct / 100f
    val ny = topPct / 100f
    return nx >= room.x0 && nx <= room.x1 && ny >= room.y0 && ny <= room.y1
  }

  fun floorColorFor(kind: RoomKind, litCount: Int): Color {
    val base = when (kind) {
      RoomKind.LIVING, RoomKind.DINING -> Color(0xFF172236)
      RoomKind.BEDROOM -> Color(0xFF33261D)
      RoomKind.KITCHEN, RoomKind.BATHROOM, RoomKind.CORRIDOR, RoomKind.BALCONY -> Color(0xFF152530)
      RoomKind.STORAGE -> Color(0xFF233044)
      RoomKind.BAY_WINDOW -> Color(0xFF1E293B)
    }
    if (litCount <= 0) return base
    val boost = (0.28f + (litCount - 1) * 0.12f).coerceAtMost(0.55f)
    val warm = Color(0xFFB45309)
    return Color(
      red = base.red * (1f - boost) + warm.red * boost,
      green = base.green * (1f - boost) + warm.green * boost,
      blue = base.blue * (1f - boost) + warm.blue * boost,
      alpha = 1f
    )
  }

  fun roomLabelCenter(room: RoomFloor3D): Pair<Float, Float> =
    ((room.x0 + room.x1) * 0.5f) to ((room.y0 + room.y1) * 0.5f)

  fun lampHeight(name: String): Float = when {
    "台灯" in name || "床头灯" in name || "阅读灯" in name -> 0.056f
    else -> 0.098f
  }

  fun shadeColor(base: Color, factor: Float): Color = Color(
    red = max(0f, min(1f, base.red * factor)),
    green = max(0f, min(1f, base.green * factor)),
    blue = max(0f, min(1f, base.blue * factor)),
    alpha = base.alpha
  )
}
