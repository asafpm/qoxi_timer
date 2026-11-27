// SPDX-License-Identifier: GPL-2.0-or-later

package com.qoxi.timer

import android.app.Application
import android.content.Context
import android.os.SystemClock
import androidx.core.content.edit
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

data class TimerUiState(
    val talkMinutes: Int,
    /** The setting as chosen; [effectiveWarningMinutes] is what the timer uses. */
    val warningMinutes: Int,
    /** Whether a sound plays once the overtime reaches [alertMinutes], then every 30 s. */
    val soundEnabled: Boolean,
    val alertMinutes: Int,
    /** Null on the setup screen. */
    val countdown: Countdown? = null,
    val remainingMs: Long = 0,
) {
    /** A warning longer than the talk would start orange, so it is capped at the talk length. */
    val effectiveWarningMinutes: Int get() = minOf(warningMinutes, talkMinutes)
}

class TimerViewModel(application: Application) : AndroidViewModel(application) {
    private val prefs = application.getSharedPreferences("settings", Context.MODE_PRIVATE)

    private val _state = MutableStateFlow(
        TimerUiState(
            talkMinutes = prefs.getInt(KEY_TALK, DEFAULT_TALK_MINUTES)
                .coerceIn(MIN_TALK_MINUTES, MAX_TALK_MINUTES),
            warningMinutes = prefs.getInt(KEY_WARNING, DEFAULT_WARNING_MINUTES)
                .coerceIn(MIN_WARNING_MINUTES, MAX_WARNING_MINUTES),
            soundEnabled = prefs.getBoolean(KEY_SOUND, false),
            alertMinutes = prefs.getInt(KEY_ALERT, DEFAULT_ALERT_MINUTES)
                .coerceIn(MIN_ALERT_MINUTES, MAX_ALERT_MINUTES),
        ),
    )
    val state: StateFlow<TimerUiState> = _state.asStateFlow()

    private var ticker: Job? = null
    private val sound = AlertSound()

    private fun now() = SystemClock.elapsedRealtime()

    fun setTalkMinutes(minutes: Int) {
        val value = minutes.coerceIn(MIN_TALK_MINUTES, MAX_TALK_MINUTES)
        _state.update { it.copy(talkMinutes = value) }
        prefs.edit { putInt(KEY_TALK, value) }
    }

    fun setWarningMinutes(minutes: Int) {
        val value = minutes.coerceIn(MIN_WARNING_MINUTES, MAX_WARNING_MINUTES)
        _state.update { it.copy(warningMinutes = value) }
        prefs.edit { putInt(KEY_WARNING, value) }
    }

    fun setSoundEnabled(enabled: Boolean) {
        _state.update { it.copy(soundEnabled = enabled) }
        prefs.edit { putBoolean(KEY_SOUND, enabled) }
    }

    fun setAlertMinutes(minutes: Int) {
        val value = minutes.coerceIn(MIN_ALERT_MINUTES, MAX_ALERT_MINUTES)
        _state.update { it.copy(alertMinutes = value) }
        prefs.edit { putInt(KEY_ALERT, value) }
    }

    /** Plays the alert now, to check it can be heard. */
    fun testSound() = sound.play()

    /** Opens the timer screen at the full time, paused until started with [togglePause]. */
    fun configure() {
        val s = _state.value
        val countdown = Countdown.ready(
            durationMs = s.talkMinutes * MS_PER_MINUTE,
            warningMs = s.effectiveWarningMinutes * MS_PER_MINUTE,
        )
        _state.update { it.copy(countdown = countdown, remainingMs = countdown.remaining(now())) }
    }

    /** Starts, pauses or resumes. */
    fun togglePause() {
        val countdown = _state.value.countdown ?: return
        if (countdown.isPaused) {
            val resumed = countdown.resume(now())
            _state.update { it.copy(countdown = resumed) }
            startTicker()
        } else {
            stopTicker()
            val paused = countdown.pause(now())
            _state.update { it.copy(countdown = paused, remainingMs = paused.remaining(now())) }
        }
    }

    /** Puts the time back to the full duration, paused, staying on the timer screen. */
    fun reset() {
        val countdown = _state.value.countdown ?: return
        stopTicker()
        val ready = countdown.reset()
        _state.update { it.copy(countdown = ready, remainingMs = ready.remaining(now())) }
    }

    /** Stops the timer and returns to the setup screen. */
    fun backToSetup() {
        stopTicker()
        _state.update { it.copy(countdown = null, remainingMs = 0) }
    }

    private fun startTicker() {
        stopTicker()
        ticker = viewModelScope.launch {
            var previous = _state.value.countdown?.remaining(now()) ?: return@launch
            while (isActive) {
                val s = _state.value
                val remaining = s.countdown?.remaining(now()) ?: break
                if (s.soundEnabled && overtimeAlertDue(previous, remaining, s.alertMinutes * MS_PER_MINUTE)) {
                    sound.play()
                }
                previous = remaining
                _state.update { it.copy(remainingMs = remaining) }
                delay(TICK_MS)
            }
        }
    }

    private fun stopTicker() {
        ticker?.cancel()
        ticker = null
    }

    override fun onCleared() {
        sound.release()
    }

    private companion object {
        const val KEY_TALK = "talk_minutes"
        const val KEY_WARNING = "warning_minutes"
        const val KEY_SOUND = "sound_enabled"
        const val KEY_ALERT = "alert_minutes"
        const val DEFAULT_TALK_MINUTES = 25
        const val DEFAULT_WARNING_MINUTES = 3
        const val DEFAULT_ALERT_MINUTES = 2
        const val TICK_MS = 100L
    }
}
