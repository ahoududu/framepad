package com.framepad.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun TactileCard(
  modifier: Modifier = Modifier,
  backgroundColor: Color,
  borderColor: Color,
  accentBorderColor: Color = Color(0xFF38BDF8),
  cornerRadius: Dp = 14.dp,
  onClick: () -> Unit,
  content: @Composable ColumnScope.() -> Unit
) {
  val interactionSource = remember { MutableInteractionSource() }
  val isPressed by interactionSource.collectIsPressedAsState()
  val haptic = LocalHapticFeedback.current

  val scale by animateFloatAsState(
    targetValue = if (isPressed) 0.972f else 1f,
    animationSpec = spring(
      dampingRatio = Spring.DampingRatioMediumBouncy,
      stiffness = Spring.StiffnessMedium
    ),
    label = "card_press_scale"
  )
  val animatedBorder by animateColorAsState(
    targetValue = if (isPressed) accentBorderColor.copy(alpha = 0.75f) else borderColor,
    animationSpec = tween(160),
    label = "card_border_color"
  )

  Surface(
    shape = RoundedCornerShape(cornerRadius),
    color = backgroundColor,
    border = BorderStroke(1.dp, animatedBorder),
    modifier = modifier
      .fillMaxWidth()
      .graphicsLayer {
        scaleX = scale
        scaleY = scale
      }
      .clip(RoundedCornerShape(cornerRadius))
      .clickable(
        interactionSource = interactionSource,
        indication = null
      ) {
        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        onClick()
      }
  ) {
    androidx.compose.foundation.layout.Column(content = content)
  }
}

@Composable
fun BreathingStatusPill(
  text: String,
  color: Color,
  pulse: Boolean = false
) {
  val infinite = rememberInfiniteTransition(label = "status_pulse")
  val pulseAlpha by infinite.animateFloat(
    initialValue = if (pulse) 0.35f else 1f,
    targetValue = 1f,
    animationSpec = infiniteRepeatable(
      animation = tween(1100),
      repeatMode = RepeatMode.Reverse
    ),
    label = "dot_alpha"
  )

  Surface(shape = RoundedCornerShape(999.dp), color = color.copy(alpha = 0.14f)) {
    Row(
      modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
      Box(
        modifier = Modifier
          .size(6.dp)
          .alpha(if (pulse) pulseAlpha else 1f)
          .clip(CircleShape)
          .background(color)
      )
      Text(text, color = color, fontSize = 11.sp, fontWeight = FontWeight.Medium, maxLines = 1)
    }
  }
}
