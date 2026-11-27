// SPDX-License-Identifier: GPL-2.0-or-later

package com.qoxi.timer.ui

import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.qoxi.timer.MAX_ALERT_MINUTES
import com.qoxi.timer.MAX_TALK_MINUTES
import com.qoxi.timer.MAX_WARNING_MINUTES
import com.qoxi.timer.MIN_ALERT_MINUTES
import com.qoxi.timer.MIN_TALK_MINUTES
import com.qoxi.timer.MIN_WARNING_MINUTES
import com.qoxi.timer.R
import kotlinx.coroutines.delay

private val PRESETS = listOf(25, 40)

@Composable
fun SetupScreen(
    talkMinutes: Int,
    warningMinutes: Int,
    soundEnabled: Boolean,
    alertMinutes: Int,
    onTalkMinutesChange: (Int) -> Unit,
    onWarningMinutesChange: (Int) -> Unit,
    onSoundEnabledChange: (Boolean) -> Unit,
    onAlertMinutesChange: (Int) -> Unit,
    onTestSound: () -> Unit,
    onStart: () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .safeDrawingPadding()
            .verticalScroll(rememberScrollState()),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier.padding(24.dp).widthIn(max = 900.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                stringResource(R.string.talk_length),
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Row(verticalAlignment = Alignment.CenterVertically) {
                StepButton("−", size = 88.dp, enabled = talkMinutes > MIN_TALK_MINUTES) {
                    onTalkMinutesChange(talkMinutes - 1)
                }
                Column(
                    modifier = Modifier.widthIn(min = 220.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        talkMinutes.toString(),
                        fontSize = 120.sp,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center,
                    )
                    Text(stringResource(R.string.minutes), style = MaterialTheme.typography.titleMedium)
                }
                StepButton("+", size = 88.dp, enabled = talkMinutes < MAX_TALK_MINUTES) {
                    onTalkMinutesChange(talkMinutes + 1)
                }
            }

            Spacer(Modifier.height(24.dp))

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                PRESETS.forEach { minutes ->
                    if (minutes == talkMinutes) {
                        Button(onClick = { onTalkMinutesChange(minutes) }) { PresetLabel(minutes) }
                    } else {
                        OutlinedButton(onClick = { onTalkMinutesChange(minutes) }) { PresetLabel(minutes) }
                    }
                }
            }

            Spacer(Modifier.height(40.dp))

            Text(
                stringResource(R.string.turn_orange_at),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                StepButton("−", size = 56.dp, enabled = warningMinutes > MIN_WARNING_MINUTES) {
                    onWarningMinutesChange(warningMinutes - 1)
                }
                Text(
                    stringResource(R.string.minutes_left, warningMinutes),
                    modifier = Modifier.widthIn(min = 200.dp),
                    style = MaterialTheme.typography.headlineMedium,
                    textAlign = TextAlign.Center,
                )
                StepButton(
                    "+",
                    size = 56.dp,
                    enabled = warningMinutes < minOf(MAX_WARNING_MINUTES, talkMinutes),
                ) {
                    onWarningMinutesChange(warningMinutes + 1)
                }
            }

            Spacer(Modifier.height(32.dp))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Text(
                    stringResource(R.string.sound_in_overtime),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Switch(checked = soundEnabled, onCheckedChange = onSoundEnabledChange)
            }
            Row(
                modifier = Modifier.alpha(if (soundEnabled) 1f else 0.38f),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                StepButton("−", size = 56.dp, enabled = soundEnabled && alertMinutes > MIN_ALERT_MINUTES) {
                    onAlertMinutesChange(alertMinutes - 1)
                }
                Text(
                    stringResource(R.string.minutes_over, alertMinutes),
                    modifier = Modifier.widthIn(min = 200.dp),
                    style = MaterialTheme.typography.headlineMedium,
                    textAlign = TextAlign.Center,
                )
                StepButton("+", size = 56.dp, enabled = soundEnabled && alertMinutes < MAX_ALERT_MINUTES) {
                    onAlertMinutesChange(alertMinutes + 1)
                }
                Spacer(Modifier.width(16.dp))
                TextButton(onClick = onTestSound, enabled = soundEnabled) {
                    Text(stringResource(R.string.test_sound), fontSize = 18.sp)
                }
            }

            Spacer(Modifier.height(40.dp))

            Button(
                onClick = onStart,
                modifier = Modifier.widthIn(min = 280.dp).height(88.dp),
            ) {
                Text(stringResource(R.string.start), fontSize = 36.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun PresetLabel(minutes: Int) {
    Text(stringResource(R.string.preset_minutes, minutes), fontSize = 20.sp)
}

/**
 * A round step button. Holding it repeats [onStep], speeding up the longer it is held;
 * a quick tap steps once.
 */
@Composable
private fun StepButton(label: String, size: Dp, enabled: Boolean, onStep: () -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val step by rememberUpdatedState(onStep)
    val canStep by rememberUpdatedState(enabled)
    // Set once holding has started repeating, so the release doesn't add one more step.
    var repeated by remember { mutableStateOf(false) }

    LaunchedEffect(pressed) {
        if (!pressed) return@LaunchedEffect
        repeated = false
        delay(REPEAT_START_MS)
        var interval = REPEAT_FIRST_INTERVAL_MS
        while (canStep) {
            repeated = true
            step()
            delay(interval)
            interval = maxOf(REPEAT_FASTEST_INTERVAL_MS, interval * 4 / 5)
        }
    }

    FilledTonalButton(
        onClick = { if (!repeated) step() },
        enabled = enabled,
        interactionSource = interaction,
        modifier = Modifier.size(size),
        contentPadding = PaddingValues(0.dp),
    ) {
        Text(label, fontSize = (size.value * 0.5f).sp, fontWeight = FontWeight.Bold)
    }
}

private const val REPEAT_START_MS = 400L
private const val REPEAT_FIRST_INTERVAL_MS = 150L
private const val REPEAT_FASTEST_INTERVAL_MS = 30L
