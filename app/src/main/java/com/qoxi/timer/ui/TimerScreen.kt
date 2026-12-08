// SPDX-License-Identifier: GPL-2.0-or-later

package com.qoxi.timer.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColor
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.qoxi.timer.Phase
import com.qoxi.timer.R
import com.qoxi.timer.formatOvertime
import com.qoxi.timer.formatTime
import com.qoxi.timer.phaseFor

private val ControlColor = Color.White.copy(alpha = 0.6f)
private val HintColor = Color.White.copy(alpha = 0.75f)

/**
 * The time on a phase-coloured background. It opens paused at the full time ([atStart]);
 * the corner buttons start, pause/resume and reset it, and while it is at the start,
 * "Change time" goes back to setup. The sound button turns the overtime alert on and off.
 */
@Composable
fun TimerScreen(
    remainingMs: Long,
    warningMs: Long,
    paused: Boolean,
    atStart: Boolean,
    soundEnabled: Boolean,
    alertMs: Long,
    onToggleSound: () -> Unit,
    onTogglePause: () -> Unit,
    onReset: () -> Unit,
    onBackToSetup: () -> Unit,
) {
    val phase = phaseFor(remainingMs, warningMs)
    var confirm by rememberSaveable { mutableStateOf(Confirm.NONE) }
    // Back leaves straight away before the talk; once time is used it asks first.
    BackHandler { if (atStart) onBackToSetup() else confirm = Confirm.LEAVE }

    // Where the hint and the Start button are, in window coordinates, for the arrow.
    var origin by remember { mutableStateOf(Offset.Zero) }
    var hintBounds by remember { mutableStateOf<Rect?>(null) }
    var startBounds by remember { mutableStateOf<Rect?>(null) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(backgroundColor(phase, pulsing = phase == Phase.RED && !paused))
            .onGloballyPositioned { origin = it.positionInWindow() },
    ) {
        BoxWithConstraints(
            modifier = Modifier.fillMaxSize().safeDrawingPadding(),
            contentAlignment = Alignment.Center,
        ) {
            val maxWidth = constraints.maxWidth
            val maxHeight = constraints.maxHeight
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                if (remainingMs <= 0) {
                    // Overtime: a sign the speaker can't miss, with how far over in smaller digits.
                    val sign = stringResource(R.string.time_is_up)
                    val signStyle = fittedTimeStyle(sign, maxWidth, maxHeight, heightFraction = 0.42f)
                    Text(sign, style = signStyle, color = Color.White, maxLines = 1, softWrap = false)
                    Text(
                        formatOvertime(remainingMs),
                        style = signStyle.copy(fontSize = signStyle.fontSize * OVERTIME_SCALE),
                        color = Color.White,
                        maxLines = 1,
                        softWrap = false,
                    )
                } else {
                    val text = formatTime(remainingMs)
                    Text(
                        text,
                        style = fittedTimeStyle(text, maxWidth, maxHeight),
                        color = Color.White,
                        maxLines = 1,
                        softWrap = false,
                    )
                }
                if (atStart) {
                    Text(
                        stringResource(R.string.press_start_hint),
                        modifier = Modifier.onGloballyPositioned { hintBounds = it.boundsInWindow() },
                        color = HintColor,
                        fontSize = 36.sp,
                    )
                } else if (paused) {
                    Text(
                        stringResource(R.string.paused),
                        color = Color.White,
                        fontSize = 40.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 8.sp,
                    )
                }
            }
        }

        Row(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .safeDrawingPadding()
                .padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (soundEnabled) {
                ControlButton(
                    stringResource(R.string.sound_at, formatTime(-alertMs)),
                    hint = stringResource(R.string.sound_at_hint),
                    onClick = onToggleSound,
                )
            } else {
                ControlButton(
                    stringResource(R.string.sound_off),
                    hint = stringResource(R.string.sound_off_hint),
                    onClick = onToggleSound,
                )
            }
            if (atStart) {
                ControlButton(stringResource(R.string.change_time), onClick = onBackToSetup)
            } else {
                ControlButton(stringResource(R.string.reset)) { confirm = Confirm.RESET }
            }
            val toggle = when {
                atStart -> R.string.start_timer
                paused -> R.string.resume
                else -> R.string.pause
            }
            ControlButton(
                stringResource(toggle),
                modifier = Modifier.onGloballyPositioned { startBounds = it.boundsInWindow() },
                onClick = onTogglePause,
            )
        }

        val hint = hintBounds
        val startButton = startBounds
        if (atStart && hint != null && startButton != null) {
            StartArrow(
                from = hint.translate(-origin),
                to = startButton.translate(-origin),
                color = HintColor,
                modifier = Modifier.fillMaxSize(),
            )
        }
    }

    when (confirm) {
        Confirm.NONE -> {}
        Confirm.RESET -> ConfirmDialog(
            title = stringResource(R.string.reset_timer_title),
            text = stringResource(R.string.reset_timer_text),
            action = stringResource(R.string.reset),
            onConfirm = onReset,
            onDismiss = { confirm = Confirm.NONE },
        )
        Confirm.LEAVE -> ConfirmDialog(
            title = stringResource(R.string.stop_timer_title),
            text = stringResource(R.string.stop_timer_text),
            action = stringResource(R.string.stop),
            onConfirm = onBackToSetup,
            onDismiss = { confirm = Confirm.NONE },
        )
    }
}

private enum class Confirm { NONE, RESET, LEAVE }

@Composable
private fun ConfirmDialog(
    title: String,
    text: String,
    action: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { Text(text) },
        confirmButton = {
            TextButton(onClick = {
                onDismiss()
                onConfirm()
            }) { Text(action) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

/** Phase colour, fading between phases; overtime pulses between two reds. */
@Composable
private fun backgroundColor(phase: Phase, pulsing: Boolean): Color {
    val steady by animateColorAsState(phase.color(), animationSpec = tween(600), label = "phase")
    if (!pulsing) return steady
    val pulse by rememberInfiniteTransition(label = "overtime").animateColor(
        initialValue = TimeRed,
        targetValue = TimeRedBright,
        animationSpec = infiniteRepeatable(tween(PULSE_HALF_PERIOD_MS), RepeatMode.Reverse),
        label = "pulse",
    )
    return pulse
}

/**
 * The largest bold style at which [text] fits [widthFraction] of the width and
 * [heightFraction] of the height.
 * Every digit is measured as "0", so the size stays put as the seconds change and only
 * moves when the shape changes (e.g. the "+" of overtime).
 */
@Composable
private fun fittedTimeStyle(
    text: String,
    maxWidthPx: Int,
    maxHeightPx: Int,
    widthFraction: Float = 0.9f,
    heightFraction: Float = 0.7f,
): TextStyle {
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val template = text.map { if (it.isDigit()) '0' else it }.joinToString("")
    val reference = TextStyle(fontSize = 100.sp, fontWeight = FontWeight.Bold, fontFeatureSettings = "tnum")
    return remember(template, maxWidthPx, maxHeightPx, widthFraction, heightFraction, density) {
        val size = measurer.measure(template, reference, softWrap = false, maxLines = 1).size
        val scale = minOf(
            maxWidthPx * widthFraction / size.width,
            maxHeightPx * heightFraction / size.height,
        )
        reference.copy(fontSize = 100.sp * scale)
    }
}

/** A discreet corner button; [hint] adds a smaller second line saying what pressing does. */
@Composable
private fun ControlButton(
    label: String,
    modifier: Modifier = Modifier,
    hint: String? = null,
    onClick: () -> Unit,
) {
    OutlinedButton(
        onClick = onClick,
        modifier = modifier,
        border = BorderStroke(1.dp, ControlColor),
        shape = if (hint == null) ButtonDefaults.outlinedShape else RoundedCornerShape(16.dp),
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(label, color = ControlColor, fontSize = 18.sp)
            if (hint != null) Text(hint, color = ControlColor, fontSize = 13.sp)
        }
    }
}

private const val PULSE_HALF_PERIOD_MS = 600

/** The overtime digits' size relative to the "Time is up" sign. */
private const val OVERTIME_SCALE = 0.5f
