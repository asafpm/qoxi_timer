// SPDX-License-Identifier: GPL-2.0-or-later

package com.qoxi.timer.remote

import com.qoxi.timer.Countdown
import com.qoxi.timer.MS_PER_MINUTE
import com.qoxi.timer.TimerUiState
import org.junit.Assert.assertEquals
import org.junit.Test

class RemoteStateTest {
    private val setup = TimerUiState(talkMinutes = 25, warningMinutes = 3, soundEnabled = true, alertMinutes = 2)
    private val ready = Countdown.ready(durationMs = 25 * MS_PER_MINUTE, warningMs = 3 * MS_PER_MINUTE)

    @Test
    fun setupScreen() {
        assertEquals(
            """{"screen":"setup","remainingMs":0,"warningMs":0,"running":false,"atStart":false,"soundEnabled":true,"alertMs":120000,"batteryPercent":null,"pluggedIn":false,"talkMinutes":25,"warningMinutes":3}""",
            setup.toRemoteState(nowMs = 5_000).toJson(),
        )
    }

    @Test
    fun readyToStart() {
        val state = setup.copy(countdown = ready, soundEnabled = false)
            .toRemoteState(nowMs = 5_000, battery = BatteryStatus(percent = 57, pluggedIn = true))
        assertEquals(
            """{"screen":"timer","remainingMs":1500000,"warningMs":180000,"running":false,"atStart":true,"soundEnabled":false,"alertMs":120000,"batteryPercent":57,"pluggedIn":true,"talkMinutes":25,"warningMinutes":3}""",
            state.toJson(),
        )
    }

    @Test
    fun runningReadsTheTimeFresh() {
        val running = setup.copy(countdown = ready.resume(nowMs = 0), remainingMs = 999)
        val state = running.toRemoteState(nowMs = 60_000)
        assertEquals(24 * MS_PER_MINUTE, state.remainingMs)
        assertEquals(true, state.running)
        assertEquals(false, state.atStart)
    }

    @Test
    fun batteryUnplugged() {
        val json = setup.toRemoteState(nowMs = 0, battery = BatteryStatus(percent = 12, pluggedIn = false)).toJson()
        assertEquals(true, json.contains(""","batteryPercent":12,"pluggedIn":false,"""))
    }

    @Test
    fun warningIsSentAsTheTimerWillUseIt() {
        // A 5 min warning on a 2 min talk is capped at the talk length, as on the tablet.
        val state = setup.copy(talkMinutes = 2, warningMinutes = 5).toRemoteState(nowMs = 0)
        assertEquals(2, state.talkMinutes)
        assertEquals(2, state.warningMinutes)
    }

    @Test
    fun pausedAndOvertime() {
        val paused = setup.copy(countdown = ready.resume(nowMs = 0).pause(nowMs = 10_000))
        assertEquals(
            RemoteState(
                true, 25 * MS_PER_MINUTE - 10_000, 3 * MS_PER_MINUTE, false, false, true, 2 * MS_PER_MINUTE,
                talkMinutes = 25, warningMinutes = 3,
            ),
            paused.toRemoteState(nowMs = 99_000),
        )
        val overtime = setup.copy(countdown = ready.resume(nowMs = 0)).toRemoteState(nowMs = 26 * MS_PER_MINUTE)
        assertEquals(-MS_PER_MINUTE, overtime.remainingMs)
        assertEquals(""""remainingMs":-60000""", Regex(""""remainingMs":-?\d+""").find(overtime.toJson())?.value)
    }
}
