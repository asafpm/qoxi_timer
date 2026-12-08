// SPDX-License-Identifier: GPL-2.0-or-later

package com.qoxi.timer.remote

import com.qoxi.timer.MS_PER_MINUTE
import com.qoxi.timer.TimerUiState

/** What the moderator's page shows: a snapshot of the tablet's timer. */
data class RemoteState(
    /** False while the tablet is on the setup screen (no countdown loaded). */
    val onTimerScreen: Boolean,
    val remainingMs: Long,
    val warningMs: Long,
    val running: Boolean,
    val atStart: Boolean,
    val soundEnabled: Boolean,
    val alertMs: Long,
    /** The tablet's battery, so the moderator can tell when to plug it in; null if unknown. */
    val battery: BatteryStatus? = null,
    /** Setup screen: the talk length the next SET loads. */
    val talkMinutes: Int = 0,
    /** Setup screen: minutes left at which it turns orange, as the timer will use it. */
    val warningMinutes: Int = 0,
) {
    /** All values are numbers, booleans or fixed words, so no escaping is needed. */
    fun toJson(): String =
        "{\"screen\":\"${if (onTimerScreen) "timer" else "setup"}\"," +
            "\"remainingMs\":$remainingMs," +
            "\"warningMs\":$warningMs," +
            "\"running\":$running," +
            "\"atStart\":$atStart," +
            "\"soundEnabled\":$soundEnabled," +
            "\"alertMs\":$alertMs," +
            "\"batteryPercent\":${battery?.percent}," +
            "\"pluggedIn\":${battery?.pluggedIn ?: false}," +
            "\"talkMinutes\":$talkMinutes," +
            "\"warningMinutes\":$warningMinutes}"
}

/** Battery charge from 0 to 100, and whether the tablet is plugged into power. */
data class BatteryStatus(val percent: Int, val pluggedIn: Boolean)

/** The tablet's state as the page sees it, with the remaining time read fresh at [nowMs]. */
fun TimerUiState.toRemoteState(nowMs: Long, battery: BatteryStatus? = null): RemoteState {
    val countdown = countdown
    return RemoteState(
        onTimerScreen = countdown != null,
        remainingMs = countdown?.remaining(nowMs) ?: 0,
        warningMs = countdown?.warningMs ?: 0,
        running = countdown != null && !countdown.isPaused,
        atStart = countdown?.isAtStart ?: false,
        soundEnabled = soundEnabled,
        alertMs = alertMinutes * MS_PER_MINUTE,
        battery = battery,
        talkMinutes = talkMinutes,
        warningMinutes = effectiveWarningMinutes,
    )
}

/**
 * What the remote page can do. Each command says the result it wants rather than toggling,
 * so a repeated or delayed request can't flip the timer back.
 */
interface RemoteController {
    fun state(): RemoteState

    /** Starts the countdown, or resumes it; nothing if already running or on setup. */
    fun start()

    fun pause()

    /** Back to the full time, paused. */
    fun reset()

    fun setSound(enabled: Boolean)

    // The setup screen. Values are clamped to their ranges, as with the tablet's buttons.

    fun setTalkMinutes(minutes: Int)

    fun setWarningMinutes(minutes: Int)

    fun setAlertMinutes(minutes: Int)

    /** Plays the overtime sound on the tablet, to check it can be heard. */
    fun testSound()

    /** Like the tablet's SET: opens the timer screen at the full time, paused. */
    fun loadTimer()

    /** Like the tablet's "Change time": back to the setup screen. */
    fun backToSetup()
}
