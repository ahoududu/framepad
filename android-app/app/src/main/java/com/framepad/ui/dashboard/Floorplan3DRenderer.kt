package com.framepad.ui.dashboard

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Lightbulb
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.framepad.data.haos.Box3D
import com.framepad.data.haos.Floorplan3DModel
import com.framepad.data.haos.Floorplan3DScene
import com.framepad.data.haos.FloorplanLightElement
import com.framepad.data.haos.ScreenPt
import com.framepad.data.haos.Vec3
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sqrt

private data class RenderQuad(
  val p0: ScreenPt,
  val p1: ScreenPt,
  val p2: ScreenPt,
  val p3: ScreenPt,
  val fill: Color,
  val stroke: Color?,
  val sortDepth: Float
)

@Composable
internal fun True3DFloorplanStage(
  lamps: List<Triple<FloorplanLightElement, String, Boolean>>,
  yawDeg: Float,
  pitchDeg: Float,
  zoom: Float,
  showLabels: Boolean,
  onOrbitDrag: (dx: Float, dy: Float) -> Unit,
  onWheelZoom: (deltaZoom: Float) -> Unit = {},
  onToggleEntity: (String) -> Unit,
  sceneModel: Floorplan3DModel = Floorplan3DScene.defaultModel,
  modifier: Modifier = Modifier
) {
  val density = LocalDensity.current
  val infinite = rememberInfiniteTransition(label = "lamp_3d_pulse")
  val glowPulse by infinite.animateFloat(
    initialValue = 0.88f,
    targetValue = 1.12f,
    animationSpec = infiniteRepeatable(
      animation = tween(1800, easing = FastOutSlowInEasing),
      repeatMode = RepeatMode.Reverse
    ),
    label = "lamp_3d_glow"
  )

  val litCountsByRoom = remember(lamps, sceneModel) {
    sceneModel.rooms.associate { room ->
      room.id to lamps.count { (el, _, isOn) -> isOn && Floorplan3DScene.roomContains(room, el.leftPct, el.topPct) }
    }
  }

  val latestOrbitDrag by rememberUpdatedState(onOrbitDrag)
  val latestWheelZoom by rememberUpdatedState(onWheelZoom)
  val latestToggleEntity by rememberUpdatedState(onToggleEntity)

  BoxWithConstraints(
    modifier = modifier
      .clip(RoundedCornerShape(16.dp))
      .background(
        Brush.radialGradient(
          listOf(Color(0xFF0E182E), Color(0xFF060A14), Color(0xFF03050A))
        )
      )
      .border(0.8.dp, Color(0xFF22304D), RoundedCornerShape(16.dp))
      .focusable()
      .onKeyEvent { ev ->
        if (ev.type != KeyEventType.KeyDown) return@onKeyEvent false
        when (ev.key) {
          Key.DirectionLeft -> { latestOrbitDrag(24f, 0f); true }
          Key.DirectionRight -> { latestOrbitDrag(-24f, 0f); true }
          Key.Plus, Key.Equals, Key.ZoomIn -> { latestWheelZoom(0.12f); true }
          Key.Minus, Key.ZoomOut -> { latestWheelZoom(-0.12f); true }
          else -> false
        }
      }
      .pointerInput(Unit) {
        awaitPointerEventScope {
          while (true) {
            val ev = awaitPointerEvent()
            if (ev.type == PointerEventType.Scroll) {
              val ch = ev.changes.firstOrNull() ?: continue
              val dy = ch.scrollDelta.y
              if (dy != 0f) {
                latestWheelZoom(if (dy < 0f) 0.12f else -0.12f)
                ch.consume()
              }
            }
          }
        }
      }
      .pointerInput(Unit) {
        detectDragGestures { change, dragAmount ->
          change.consume()
          latestOrbitDrag(dragAmount.x, dragAmount.y)
        }
      }
  ) {
    val wPx = with(density) { maxWidth.toPx() }
    val hPx = with(density) { maxHeight.toPx() }

    val projectedLamps = remember(lamps, yawDeg, pitchDeg, zoom, wPx, hPx) {
      lamps.map { (el, resolvedId, isOn) ->
        val nx = el.leftPct / 100f
        val ny = el.topPct / 100f
        val zTop = Floorplan3DScene.lampHeight(el.name)
        val floorPt = Floorplan3DScene.project(nx, ny, 0.004f, yawDeg, pitchDeg, zoom, wPx, hPx, sceneModel.centerX, sceneModel.centerY)
        val bulbPt = Floorplan3DScene.project(nx, ny, zTop, yawDeg, pitchDeg, zoom, wPx, hPx, sceneModel.centerX, sceneModel.centerY)
        ProjectedLamp(el, resolvedId, isOn, floorPt, bulbPt)
      }.sortedByDescending { it.bulbPt.depth }
    }

    Canvas(
      modifier = Modifier
        .fillMaxSize()
        .pointerInput(projectedLamps) {
          detectTapGestures { offset ->
            // Pick closest visible lamp bulb within 38dp radius
            val maxHitPx = with(density) { 40.dp.toPx() }
            val hit = projectedLamps
              .asReversed() // nearest first
              .minByOrNull { lamp ->
                val dx = offset.x - lamp.bulbPt.x
                val dy = offset.y - lamp.bulbPt.y
                dx * dx + dy * dy
              }
            if (hit != null) {
              val dx = offset.x - hit.bulbPt.x
              val dy = offset.y - hit.bulbPt.y
              if (dx * dx + dy * dy <= maxHitPx * maxHitPx) {
                latestToggleEntity(hit.resolvedId)
              }
            }
          }
        }
    ) {
      // 1. Subtle architectural grid lines projected on floor plane (z = -0.024)
      drawGroundGrid(yawDeg, pitchDeg, zoom, wPx, hPx)

      // 2. Architectural Plinth Base Slab (-0.024 .. 0.0) under building
      val plinthQuads = ArrayList<RenderQuad>(16)
      val boundsSrc = if (sceneModel.rooms.isNotEmpty()) {
        sceneModel.rooms.map { floatArrayOf(it.x0, it.y0, it.x1, it.y1) }
      } else {
        sceneModel.wallBoxes.map { floatArrayOf(it.x0, it.y0, it.x1, it.y1) }
      }
      val minX = ((boundsSrc.minOfOrNull { it[0] } ?: 0.1f) - 0.015f).coerceAtLeast(0f)
      val minY = ((boundsSrc.minOfOrNull { it[1] } ?: 0.1f) - 0.015f).coerceAtLeast(0f)
      val maxX = ((boundsSrc.maxOfOrNull { it[2] } ?: 0.9f) + 0.015f).coerceAtMost(1f)
      val maxY = ((boundsSrc.maxOfOrNull { it[3] } ?: 0.9f) + 0.015f).coerceAtMost(1f)
      val plinth = Box3D(
        x0 = minX, y0 = minY, z0 = -0.024f,
        x1 = maxX, y1 = maxY, z1 = 0f,
        topColor = Color(0xFF0C1322),
        sideColor = Color(0xFF17223B),
        edgeColor = Color(0xFF38BDF8).copy(alpha = 0.35f)
      )
      appendBoxQuads(plinth, yawDeg, pitchDeg, zoom, wPx, hPx, sceneModel.centerX, sceneModel.centerY, plinthQuads)
      plinthQuads.sortByDescending { it.sortDepth }
      plinthQuads.forEach { drawQuad(it) }

      // 3. Room floor slabs (z = 0.001) + dynamic warm glow when room lamps are ON
      val floorQuads = ArrayList<RenderQuad>(16)
      sceneModel.rooms.forEach { room ->
        val litCount = litCountsByRoom[room.id] ?: 0
        val col = Floorplan3DScene.floorColorFor(room.kind, litCount)
        val p0 = Floorplan3DScene.project(room.x0, room.y0, 0.001f, yawDeg, pitchDeg, zoom, wPx, hPx, sceneModel.centerX, sceneModel.centerY)
        val p1 = Floorplan3DScene.project(room.x1, room.y0, 0.001f, yawDeg, pitchDeg, zoom, wPx, hPx, sceneModel.centerX, sceneModel.centerY)
        val p2 = Floorplan3DScene.project(room.x1, room.y1, 0.001f, yawDeg, pitchDeg, zoom, wPx, hPx, sceneModel.centerX, sceneModel.centerY)
        val p3 = Floorplan3DScene.project(room.x0, room.y1, 0.001f, yawDeg, pitchDeg, zoom, wPx, hPx, sceneModel.centerX, sceneModel.centerY)
        floorQuads.add(
          RenderQuad(
            p0, p1, p2, p3,
            fill = col,
            stroke = Color(0xFF38BDF8).copy(alpha = if (litCount > 0) 0.25f else 0.10f),
            sortDepth = (p0.depth + p1.depth + p2.depth + p3.depth) * 0.25f
          )
        )
      }
      floorQuads.sortByDescending { it.sortDepth }
      floorQuads.forEach { drawQuad(it) }

      // 4. Floor light pools underneath ON lamps (soft elliptical radial spill on 3D floor)
      projectedLamps.filter { it.isOn }.forEach { lamp ->
        val r = (lamp.floorPt.scale * 0.095f * glowPulse).coerceIn(26f, 150f)
        drawCircle(
          brush = Brush.radialGradient(
            listOf(
              Color(0x88FBBF24),
              Color(0x38F59E0B),
              Color(0x0CF59E0B),
              Color.Transparent
            ),
            center = Offset(lamp.floorPt.x, lamp.floorPt.y),
            radius = r
          ),
          radius = r,
          center = Offset(lamp.floorPt.x, lamp.floorPt.y)
        )
      }

      // 5. All 3D Walls + 3D Windows + 3D Furniture sorted strictly back-to-front (Painter's Algorithm)
      val sceneQuads = ArrayList<RenderQuad>(340)
      sceneModel.furnitureBoxes.forEach { box ->
        appendBoxQuads(box, yawDeg, pitchDeg, zoom, wPx, hPx, sceneModel.centerX, sceneModel.centerY, sceneQuads)
      }
      sceneModel.wallBoxes.forEach { box ->
        appendBoxQuads(box, yawDeg, pitchDeg, zoom, wPx, hPx, sceneModel.centerX, sceneModel.centerY, sceneQuads)
      }
      sceneModel.windowBoxes.forEach { box ->
        appendBoxQuads(box, yawDeg, pitchDeg, zoom, wPx, hPx, sceneModel.centerX, sceneModel.centerY, sceneQuads)
      }
      sceneQuads.sortByDescending { it.sortDepth }
      sceneQuads.forEach { drawQuad(it) }

      // 6. Volumetric 3D light cones & vertical fixture stems sorted back-to-front
      projectedLamps.forEach { lamp ->
        // Vertical drop stem from bulb down to subtle floor anchor dot
        drawLine(
          color = if (lamp.isOn) Color(0xAAFDE68A) else Color(0x5594A3B8),
          start = Offset(lamp.bulbPt.x, lamp.bulbPt.y),
          end = Offset(lamp.floorPt.x, lamp.floorPt.y),
          strokeWidth = if (lamp.isOn) 2.2f else 1.2f
        )
        drawCircle(
          color = if (lamp.isOn) Color(0xCCFBBF24) else Color(0x55475569),
          radius = if (lamp.isOn) 4.2f else 2.5f,
          center = Offset(lamp.floorPt.x, lamp.floorPt.y)
        )

        if (lamp.isOn) {
          val spread = (lamp.floorPt.scale * 0.045f * glowPulse).coerceIn(14f, 52f)
          val conePath = Path().apply {
            moveTo(lamp.bulbPt.x, lamp.bulbPt.y)
            lineTo(lamp.floorPt.x - spread, lamp.floorPt.y)
            lineTo(lamp.floorPt.x + spread, lamp.floorPt.y)
            close()
          }
          drawPath(
            path = conePath,
            brush = Brush.verticalGradient(
              colors = listOf(Color(0x55FEF08A), Color(0x18FBBF24), Color.Transparent),
              startY = lamp.bulbPt.y,
              endY = lamp.floorPt.y + 4f
            )
          )
        }
      }
    }

    // 7. Interactive 3D Lamp Spheres & Floating Glass Badges
    projectedLamps.forEach { lamp ->
      val bulbDp = if (lamp.isOn) 30.dp else 24.dp
      val bulbPx = with(density) { bulbDp.toPx() }
      val slotHalfPx = with(density) { 42.dp.toPx() }
      Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
          .width(84.dp)
          .offset {
            IntOffset(
              x = (lamp.bulbPt.x - slotHalfPx).roundToInt(),
              y = (lamp.bulbPt.y - bulbPx * 0.5f).roundToInt()
            )
          }
          .clickable { latestToggleEntity(lamp.resolvedId) }
      ) {
        Box(
          contentAlignment = Alignment.Center,
          modifier = Modifier
            .size(bulbDp)
            .clip(CircleShape)
            .background(
              if (lamp.isOn) {
                Brush.radialGradient(listOf(Color(0xFFFFFBEB), Color(0xFFFBBF24), Color(0x99D97706)))
              } else {
                Brush.radialGradient(listOf(Color(0xFF334155), Color(0xFF0F172A)))
              }
            )
            .border(
              width = if (lamp.isOn) 1.4.dp else 0.8.dp,
              color = if (lamp.isOn) Color(0xFFFEF08A) else Color(0xFF64748B).copy(alpha = 0.7f),
              shape = CircleShape
            )
        ) {
          Icon(
            imageVector = Icons.Outlined.Lightbulb,
            contentDescription = lamp.element.name,
            tint = if (lamp.isOn) Color(0xFF78350F) else Color(0xFFCBD5E1),
            modifier = Modifier.size(if (lamp.isOn) 16.dp else 13.dp)
          )
        }
        if (showLabels) {
          Surface(
            shape = RoundedCornerShape(999.dp),
            color = if (lamp.isOn) Color(0xDD92400E) else Color(0xBB0A101F),
            border = BorderStroke(
              0.5.dp,
              if (lamp.isOn) Color(0xFFFBBF24).copy(alpha = 0.8f) else Color.White.copy(alpha = 0.16f)
            )
          ) {
            Text(
              text = lamp.element.name,
              color = if (lamp.isOn) Color(0xFFFEF3C7) else Color(0xFFE2E8F0),
              fontSize = 9.sp,
              fontWeight = if (lamp.isOn) FontWeight.SemiBold else FontWeight.Normal,
              maxLines = 1,
              modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
            )
          }
        }
      }
    }

    // Top-left interactive gesture hint pill
    Surface(
      shape = RoundedCornerShape(999.dp),
      color = Color(0x990B1120),
      border = BorderStroke(0.5.dp, Color.White.copy(alpha = 0.14f)),
      modifier = Modifier
        .align(Alignment.BottomStart)
        .padding(10.dp)
    ) {
      Text(
        text = "真 3D 矢量建筑模型 · 拖拽旋转 360° (方位 ${yawDeg.toInt()}° · 俯仰 ${pitchDeg.toInt()}° · ${String.format("%.1f", zoom)}x)",
        color = Color(0xFF94A3B8),
        fontSize = 10.sp,
        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
      )
    }
  }
}

private data class ProjectedLamp(
  val element: FloorplanLightElement,
  val resolvedId: String,
  val isOn: Boolean,
  val floorPt: ScreenPt,
  val bulbPt: ScreenPt
)

private fun DrawScope.drawGroundGrid(
  yawDeg: Float,
  pitchDeg: Float,
  zoom: Float,
  wPx: Float,
  hPx: Float
) {
  val minG = 0.02f
  val maxG = 0.96f
  val step = 0.08f
  val lineColor = Color(0xFF38BDF8).copy(alpha = 0.07f)
  var v = minG
  while (v <= maxG + 0.001f) {
    val a1 = Floorplan3DScene.project(v, minG, -0.025f, yawDeg, pitchDeg, zoom, wPx, hPx)
    val a2 = Floorplan3DScene.project(v, maxG, -0.025f, yawDeg, pitchDeg, zoom, wPx, hPx)
    drawLine(lineColor, Offset(a1.x, a1.y), Offset(a2.x, a2.y), strokeWidth = 1f)

    val b1 = Floorplan3DScene.project(minG, v, -0.025f, yawDeg, pitchDeg, zoom, wPx, hPx)
    val b2 = Floorplan3DScene.project(maxG, v, -0.025f, yawDeg, pitchDeg, zoom, wPx, hPx)
    drawLine(lineColor, Offset(b1.x, b1.y), Offset(b2.x, b2.y), strokeWidth = 1f)
    v += step
  }
}

private fun DrawScope.drawQuad(q: RenderQuad) {
  val path = Path().apply {
    moveTo(q.p0.x, q.p0.y)
    lineTo(q.p1.x, q.p1.y)
    lineTo(q.p2.x, q.p2.y)
    lineTo(q.p3.x, q.p3.y)
    close()
  }
  drawPath(path = path, color = q.fill)
  q.stroke?.let { st ->
    drawPath(path = path, color = st, style = Stroke(width = 1.1f))
  }
}

private fun appendBoxQuads(
  box: Box3D,
  yawDeg: Float,
  pitchDeg: Float,
  zoom: Float,
  wPx: Float,
  hPx: Float,
  centerX: Float,
  centerY: Float,
  out: MutableList<RenderQuad>
) {
  val c000 = Floorplan3DScene.project(box.x0, box.y0, box.z0, yawDeg, pitchDeg, zoom, wPx, hPx, centerX, centerY)
  val c100 = Floorplan3DScene.project(box.x1, box.y0, box.z0, yawDeg, pitchDeg, zoom, wPx, hPx, centerX, centerY)
  val c110 = Floorplan3DScene.project(box.x1, box.y1, box.z0, yawDeg, pitchDeg, zoom, wPx, hPx, centerX, centerY)
  val c010 = Floorplan3DScene.project(box.x0, box.y1, box.z0, yawDeg, pitchDeg, zoom, wPx, hPx, centerX, centerY)

  val c001 = Floorplan3DScene.project(box.x0, box.y0, box.z1, yawDeg, pitchDeg, zoom, wPx, hPx, centerX, centerY)
  val c101 = Floorplan3DScene.project(box.x1, box.y0, box.z1, yawDeg, pitchDeg, zoom, wPx, hPx, centerX, centerY)
  val c111 = Floorplan3DScene.project(box.x1, box.y1, box.z1, yawDeg, pitchDeg, zoom, wPx, hPx, centerX, centerY)
  val c011 = Floorplan3DScene.project(box.x0, box.y1, box.z1, yawDeg, pitchDeg, zoom, wPx, hPx, centerX, centerY)

  // Determine which vertical sides face the camera via rotated normal components
  val vCenter = Floorplan3DScene.viewSpaceVector((box.x0 + box.x1) * 0.5f, (box.y0 + box.y1) * 0.5f, (box.z0 + box.z1) * 0.5f, yawDeg, pitchDeg, centerX, centerY)
  val camDir = cameraDirectionWorld(yawDeg, pitchDeg)

  // North face (-Y normal)
  val showNorth = -camDir.y > 0.01f
  // South face (+Y normal)
  val showSouth = camDir.y > 0.01f
  // West face (-X normal)
  val showWest = -camDir.x > 0.01f
  // East face (+X normal)
  val showEast = camDir.x > 0.01f

  // Directional architectural shading so each face has distinct 3D light vs shadow contrast
  val sunEastFactor = 0.86f + 0.16f * (-camDir.x)
  val boxCenterDepth = 2.45f - vCenter.z

  // Top cap (always visible when elevated)
  val dTop = ((c001.depth + c101.depth + c111.depth + c011.depth) * 0.25f) * 0.72f + boxCenterDepth * 0.28f
  out.add(RenderQuad(c001, c101, c111, c011, box.topColor, box.edgeColor, dTop))

  if (showNorth || box.isTranslucent) {
    val dN = ((c000.depth + c100.depth + c101.depth + c001.depth) * 0.25f) * 0.72f + boxCenterDepth * 0.28f
    out.add(RenderQuad(c000, c100, c101, c001, Floorplan3DScene.shadeColor(box.sideColor, 0.82f), box.edgeColor, dN))
  }
  if (showSouth || box.isTranslucent) {
    val dS = ((c010.depth + c110.depth + c111.depth + c011.depth) * 0.25f) * 0.72f + boxCenterDepth * 0.28f
    out.add(RenderQuad(c010, c110, c111, c011, Floorplan3DScene.shadeColor(box.sideColor, 1.12f), box.edgeColor, dS))
  }
  if (showWest || box.isTranslucent) {
    val dW = ((c000.depth + c010.depth + c011.depth + c001.depth) * 0.25f) * 0.72f + boxCenterDepth * 0.28f
    out.add(RenderQuad(c000, c010, c011, c001, Floorplan3DScene.shadeColor(box.sideColor, 0.94f), box.edgeColor, dW))
  }
  if (showEast || box.isTranslucent) {
    val dE = ((c100.depth + c110.depth + c111.depth + c101.depth) * 0.25f) * 0.72f + boxCenterDepth * 0.28f
    out.add(RenderQuad(c100, c110, c111, c101, Floorplan3DScene.shadeColor(box.sideColor, sunEastFactor.coerceIn(0.7f, 1.2f)), box.edgeColor, dE))
  }
  if (abs(vCenter.x) > 100f) return // keep unused field warning quiet
}

private fun cameraDirectionWorld(yawDeg: Float, pitchDeg: Float): Vec3 {
  val yawRad = Math.toRadians(yawDeg.toDouble())
  val cosY = kotlin.math.cos(yawRad).toFloat()
  val sinY = kotlin.math.sin(yawRad).toFloat()
  val tiltFromTopRad = Math.toRadians((90f - pitchDeg.coerceIn(15f, 89f)).toDouble())
  val cosA = kotlin.math.cos(tiltFromTopRad).toFloat()
  val sinA = kotlin.math.sin(tiltFromTopRad).toFloat()
  // Direction from object toward camera in world space = R_z(-yaw) * (0, sinA, cosA)
  val cx = sinY * sinA
  val cy = cosY * sinA
  return Vec3(cx, cy, cosA)
}
