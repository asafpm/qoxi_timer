// SPDX-License-Identifier: GPL-2.0-or-later

package com.qoxi.timer

import android.app.Application
import android.content.Context
import android.os.SystemClock
import androidx.core.content.edit
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.qoxi.timer.remote.RemoteController
import com.qoxi.timer.remote.RemoteServer
import com.qoxi.timer.remote.RemoteState
import com.qoxi.timer.remote.batteryStatus
import com.qoxi.timer.remote.localAddressUpdates
import com.qoxi.timer.remote.toRemoteState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext

data class TimerUiState(
    val talkMinutes: Int,
    /** The setting as chosen; [effectiveWarningMinutes] is what the timer uses. */
    val warningMinutes: Int,
    /** Whether a sound plays once the overtime reaches [alertMinutes], then every minute. */
    val soundEnabled: Boolean,
    val alertMinutes: Int,
    /** Whether the moderator's remote control (a web page on the local network) is on. */
    val remoteEnabled: Boolean = false,
    /** The port the remote server listens on; null while it is off or starting. */
    val remotePort: Int? = null,
    /** True when remote control is on but no port could be opened. */
    val remoteFailed: Boolean = false,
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
            remoteEnabled = prefs.getBoolean(KEY_REMOTE, false),
        ),
    )
    val state: StateFlow<TimerUiState> = _state.asStateFlow()

    /** The tablet's local network address, followed while the screen watches it. */
    val localAddress: StateFlow<String?> =
        localAddressUpdates().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    private var ticker: Job? = null
    private val sound = AlertSound()

    private var server: RemoteServer? = null
    private val page: ByteArray by lazy {
        application.assets.open("remote/index.html").use { it.readBytes() }
    }

    /** The remote page's commands, run on the main thread like the tablet's own buttons. */
    private val remoteController = object : RemoteController {
        override fun state(): RemoteState =
            _state.value.toRemoteState(now(), getApplication<Application>().batteryStatus())
        override fun start() = onMain { startOrResume() }
        override fun pause() = onMain { this@TimerViewModel.pause() }
        override fun reset() = onMain { this@TimerViewModel.reset() }
        override fun setSound(enabled: Boolean) = onMain { setSoundEnabled(enabled) }
        override fun setTalkMinutes(minutes: Int) = onMain { this@TimerViewModel.setTalkMinutes(minutes) }
        override fun setWarningMinutes(minutes: Int) = onMain { this@TimerViewModel.setWarningMinutes(minutes) }
        override fun setAlertMinutes(minutes: Int) = onMain { this@TimerViewModel.setAlertMinutes(minutes) }
        override fun testSound() = onMain { this@TimerViewModel.testSound() }
        override fun loadTimer() = onMain { configure() }
        override fun backToSetup() = onMain { this@TimerViewModel.backToSetup() }

        private fun onMain(action: () -> Unit) = runBlocking(Dispatchers.Main.immediate) { action() }
    }

    init {
        if (_state.value.remoteEnabled) startServer()
    }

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

    fun setRemoteEnabled(enabled: Boolean) {
        _state.update { it.copy(remoteEnabled = enabled) }
        prefs.edit { putBoolean(KEY_REMOTE, enabled) }
        if (enabled) startServer() else stopServer()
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
        if (_state.value.countdown?.isPaused == true) startOrResume() else pause()
    }

    /** Starts or resumes the countdown; nothing if it is already running or on setup. */
    fun startOrResume() {
        val countdown = _state.value.countdown ?: return
        if (!countdown.isPaused) return
        val resumed = countdown.resume(now())
        _state.update { it.copy(countdown = resumed, remainingMs = resumed.remaining(now())) }
        startTicker()
    }

    /** Pauses the countdown; nothing if it is already paused or on setup. */
    fun pause() {
        val countdown = _state.value.countdown ?: return
        if (countdown.isPaused) return
        stopTicker()
        val paused = countdown.pause(now())
        _state.update { it.copy(countdown = paused, remainingMs = paused.remaining(now())) }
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

    /** Opens the server off the main thread; keeps it only if remote control is still wanted. */
    private fun startServer() {
        if (server != null) return
        viewModelScope.launch(Dispatchers.IO) {
            val started = RemoteServer.startOnFreePort(remoteController) { page }
            withContext(Dispatchers.Main + NonCancellable) {
                if (!_state.value.remoteEnabled || server != null) {
                    started?.stop()
                } else {
                    server = started
                    _state.update { it.copy(remotePort = started?.listeningPort, remoteFailed = started == null) }
                }
            }
        }
    }

    private fun stopServer() {
        server?.stop()
        server = null
        _state.update { it.copy(remotePort = null, remoteFailed = false) }
    }

    override fun onCleared() {
        server?.stop()
        server = null
        sound.release()
    }

    private companion object {
        const val KEY_TALK = "talk_minutes"
        const val KEY_WARNING = "warning_minutes"
        const val KEY_SOUND = "sound_enabled"
        const val KEY_ALERT = "alert_minutes"
        const val KEY_REMOTE = "remote_enabled"
        const val DEFAULT_TALK_MINUTES = 25
        const val DEFAULT_WARNING_MINUTES = 3
        const val DEFAULT_ALERT_MINUTES = 2
        const val TICK_MS = 100L
    }
}
