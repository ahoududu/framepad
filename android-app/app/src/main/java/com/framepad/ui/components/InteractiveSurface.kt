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
import androidx.compose.foundation.IndicationNodeFactory
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.interaction.FocusInteraction
import androidx.compose.foundation.interaction.HoverInteraction
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsHoveredAsState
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.node.DelegatableNode
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.invalidateDraw
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch

/**
 * Shared indication rendering crisp focus rings for TV D-Pad navigation and subtle borders on mouse hover.
 */
object TvFocusHoverIndication : IndicationNodeFactory {
  override fun create(interactionSource: InteractionSource): DelegatableNode =
    TvFocusHoverNode(interactionSource)

  override fun hashCode(): Int = -1
  override fun equals(other: Any?) = other === this
}

private class TvFocusHoverNode(
  private val interactionSource: InteractionSource
) : Modifier.Node(), DrawModifierNode {
  private var focusCount = 0
  private var hoverCount = 0
  private var pressCount = 0

  override fun onAttach() {
    focusCount = 0
    hoverCount = 0
    pressCount = 0
    coroutineScope.launch {
      interactionSource.interactions.collect { interaction ->
        when (interaction) {
          is FocusInteraction.Focus -> focusCount++
          is FocusInteraction.Unfocus -> focusCount = (focusCount - 1).coerceAtLeast(0)
          is HoverInteraction.Enter -> hoverCount++
          is HoverInteraction.Exit -> hoverCount = (hoverCount - 1).coerceAtLeast(0)
          is PressInteraction.Press -> pressCount++
          is PressInteraction.Release, is PressInteraction.Cancel -> pressCount = (pressCount - 1).coerceAtLeast(0)
        }
        invalidateDraw()
      }
    }
  }

  override fun onReset() {
    focusCount = 0
    hoverCount = 0
    pressCount = 0
    super.onReset()
  }

  override fun onDetach() {
    focusCount = 0
    hoverCount = 0
    pressCount = 0
    super.onDetach()
  }

  override fun ContentDrawScope.draw() {
    drawContent()
    val corner = CornerRadius(8.dp.toPx(), 8.dp.toPx())
    when {
      focusCount > 0 -> {
        drawRoundRect(
          color = Color(0xFF38BDF8),
          cornerRadius = corner,
          style = Stroke(width = 2.dp.toPx())
        )
      }
      hoverCount > 0 || pressCount > 0 -> {
        drawRoundRect(
          color = Color(0x6638BDF8),
          cornerRadius = corner,
          style = Stroke(width = 1.2.dp.toPx())
        )
      }
    }
  }
}

/**
 * Translates vertical mouse-wheel scrolling into horizontal ScrollState deltas for chip bars and docks.
 */
fun Modifier.horizontalWheelScroll(scrollState: ScrollState): Modifier =
  this.pointerInput(scrollState) {
    awaitPointerEventScope {
      while (true) {
        val event = awaitPointerEvent()
        if (event.type == PointerEventType.Scroll && scrollState.maxValue > 0) {
          val change = event.changes.firstOrNull() ?: continue
          val delta = change.scrollDelta.x + change.scrollDelta.y
          if (delta != 0f) {
            scrollState.dispatchRawDelta(delta * 56f)
            change.consume()
          }
        }
      }
    }
  }

@Composable
fun Modifier.horizontalWheelScrollRow(): Modifier {
  val scrollState = rememberScrollState()
  return this.horizontalScroll(scrollState).horizontalWheelScroll(scrollState)
}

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
  val isFocused by interactionSource.collectIsFocusedAsState()
  val isHovered by interactionSource.collectIsHoveredAsState()
  val haptic = LocalHapticFeedback.current

  val scale by animateFloatAsState(
    targetValue = when {
      isPressed -> 0.972f
      isFocused -> 1.012f
      else -> 1f
    },
    animationSpec = spring(
      dampingRatio = Spring.DampingRatioMediumBouncy,
      stiffness = Spring.StiffnessMedium
    ),
    label = "card_press_scale"
  )
  val animatedBorder by animateColorAsState(
    targetValue = when {
      isFocused -> accentBorderColor
      isPressed || isHovered -> accentBorderColor.copy(alpha = 0.75f)
      else -> borderColor
    },
    animationSpec = tween(160),
    label = "card_border_color"
  )

  Surface(
    shape = RoundedCornerShape(cornerRadius),
    color = backgroundColor,
    border = BorderStroke(if (isFocused) 2.dp else 1.dp, animatedBorder),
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
