package com.framepad.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

@Composable
fun SparklineChart(
  values: List<Float>,
  lineColor: Color,
  modifier: Modifier = Modifier,
  height: Dp = 18.dp,
  maxValue: Float = 100f
) {
  if (values.size < 2) return
  Canvas(
    modifier = modifier
      .fillMaxWidth()
      .height(height)
  ) {
    val w = size.width
    val h = size.height
    val count = values.size
    val stepX = w / (count - 1).coerceAtLeast(1)
    val safeMax = maxValue.coerceAtLeast(1f)

    val linePath = Path()
    val fillPath = Path()

    values.forEachIndexed { idx, v ->
      val x = idx * stepX
      val norm = (v / safeMax).coerceIn(0f, 1f)
      val y = h - norm * (h - 4f) - 2f
      if (idx == 0) {
        linePath.moveTo(x, y)
        fillPath.moveTo(x, h)
        fillPath.lineTo(x, y)
      } else {
        linePath.lineTo(x, y)
        fillPath.lineTo(x, y)
      }
      if (idx == count - 1) {
        fillPath.lineTo(x, h)
        fillPath.close()
      }
    }

    drawPath(
      path = fillPath,
      brush = Brush.verticalGradient(
        colors = listOf(lineColor.copy(alpha = 0.28f), Color.Transparent),
        startY = 0f,
        endY = h
      )
    )
    drawPath(
      path = linePath,
      color = lineColor,
      style = Stroke(width = 2.2f, cap = StrokeCap.Round, join = StrokeJoin.Round)
    )

    val lastNorm = (values.last() / safeMax).coerceIn(0f, 1f)
    val lastY = h - lastNorm * (h - 4f) - 2f
    drawCircle(color = lineColor, radius = 3.5f, center = Offset(w, lastY))
  }
}
