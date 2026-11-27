// SPDX-License-Identifier: GPL-2.0-or-later

package com.qoxi.timer.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

/**
 * A curved arrow from the "Press Start" hint ([from]) to the Start button ([to]), both in
 * this canvas's coordinates. It leaves the end of the text sideways and drops onto the
 * button from above. It draws itself in, then nudges gently toward the button.
 * Drawing only: it takes no touches, so the button underneath still works.
 */
@Composable
fun StartArrow(from: Rect, to: Rect, color: Color, modifier: Modifier = Modifier) {
    val drawn = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        drawn.animateTo(1f, tween(durationMillis = 900, delayMillis = 300, easing = FastOutSlowInEasing))
    }
    val nudge by rememberInfiniteTransition(label = "arrow").animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(800, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "nudge",
    )

    Canvas(modifier) {
        val gap = 16.dp.toPx()
        // Leave from the end of the text, or from under it when the button isn't off to its right.
        val start = if (from.right + 3 * gap < to.center.x) {
            Offset(from.right + gap, from.center.y)
        } else {
            Offset(from.center.x, from.bottom + gap / 2)
        }
        val end = Offset(to.center.x, to.top - gap + nudge * 6.dp.toPx() * drawn.value)
        // Sideways out of the text, straight down into the button.
        val c1 = Offset(start.x + (end.x - start.x) * 0.6f, start.y)
        val c2 = Offset(end.x, start.y)

        val curve = Path().apply {
            moveTo(start.x, start.y)
            cubicTo(c1.x, c1.y, c2.x, c2.y, end.x, end.y)
        }
        val measure = PathMeasure().apply { setPath(curve, false) }
        val visible = Path()
        measure.getSegment(0f, measure.length * drawn.value, visible, true)

        val stroke = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
        drawPath(visible, color, style = stroke)

        // The head grows in as the line arrives, pointing along the curve's last stretch.
        val headAlpha = ((drawn.value - 0.85f) / 0.15f).coerceIn(0f, 1f)
        if (headAlpha > 0f) {
            val dx = end.x - c2.x
            val dy = end.y - c2.y
            val length = hypot(dx, dy).takeIf { it > 0f } ?: return@Canvas
            val ux = dx / length
            val uy = dy / length
            val headLength = 16.dp.toPx() * headAlpha
            val head = Path().apply {
                for (angle in listOf(HEAD_ANGLE, -HEAD_ANGLE)) {
                    // The arrow's direction, reversed and turned by ±angle.
                    val bx = -(ux * cos(angle) - uy * sin(angle))
                    val by = -(ux * sin(angle) + uy * cos(angle))
                    moveTo(end.x, end.y)
                    lineTo(end.x + bx * headLength, end.y + by * headLength)
                }
            }
            drawPath(head, color.copy(alpha = color.alpha * headAlpha), style = stroke)
        }
    }
}

private const val HEAD_ANGLE = 0.5f // radians, about 29°
