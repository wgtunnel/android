package com.zaneschepke.wireguardautotunnel.ui.common.modifier

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.material3.LocalRippleConfiguration
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RippleConfiguration
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import com.zaneschepke.wireguardautotunnel.ui.LocalIsAndroidTV

/** Space between a control and its [outsideFocusRing], plus the ring's width. */
val OutsideFocusRingExtent = 6.dp

/**
 * On TV, an accent ring drawn just outside [shape] while focused. For controls where Material's
 * inset ring lands on their own border or fill and can't be seen. Use with [HideInsetFocusRing].
 */
@Composable
fun Modifier.outsideFocusRing(
    interactionSource: InteractionSource,
    shape: Shape,
    ringSize: DpSize? = null,
): Modifier {
    if (!LocalIsAndroidTV.current) return this
    val focused by interactionSource.collectIsFocusedAsState()
    val progress by animateFloatAsState(if (focused) 1f else 0f, label = "focusRing")
    val color = MaterialTheme.colorScheme.primary
    return drawWithContent {
        drawContent()
        if (progress == 0f) return@drawWithContent
        val stroke = RING_WIDTH.toPx()
        val gap = OutsideFocusRingExtent.toPx() - stroke
        val target = ringSize?.let { Size(it.width.toPx(), it.height.toPx()) } ?: size
        // Stroke is centered on the outline, so offset by half of it
        val grow = gap + stroke / 2
        val ring = Size(target.width + grow * 2, target.height + grow * 2)
        val topLeft = Offset((size.width - ring.width) / 2, (size.height - ring.height) / 2)
        translate(topLeft.x, topLeft.y) {
            drawOutline(
                shape.createOutline(ring, layoutDirection, this),
                color,
                alpha = progress,
                style = Stroke(stroke),
            )
        }
    }
}

/** Turns off Material's inset focus ring in [content], which draws [outsideFocusRing] instead. */
@Composable
fun HideInsetFocusRing(content: @Composable () -> Unit) {
    if (!LocalIsAndroidTV.current) return content()
    val config =
        RippleConfiguration(
            focus = RippleConfiguration.Focus.InsetRing(Color.Transparent, Color.Transparent),
            color = MaterialTheme.colorScheme.primary,
        )
    CompositionLocalProvider(LocalRippleConfiguration provides config, content = content)
}

private val RING_WIDTH: Dp = 2.dp
