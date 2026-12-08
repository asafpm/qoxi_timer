// SPDX-License-Identifier: GPL-2.0-or-later

package com.qoxi.timer

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TimerLogicTest {
    private val warning = 3 * MS_PER_MINUTE

    @Test
    fun phaseBoundaries() {
        assertEquals(Phase.GREEN, phaseFor(20 * MS_PER_MINUTE, warning))
        assertEquals(Phase.GREEN, phaseFor(warning + 1, warning))
        assertEquals(Phase.ORANGE, phaseFor(warning, warning))
        assertEquals(Phase.ORANGE, phaseFor(1, warning))
        assertEquals(Phase.RED, phaseFor(0, warning))
        assertEquals(Phase.RED, phaseFor(-1, warning))
        assertEquals(Phase.RED, phaseFor(-10 * MS_PER_MINUTE, warning))
    }

    @Test
    fun orangeStartsWhenTheWarningTimeIsFirstShown() {
        // 03:01 is still green; the first 03:00 on screen is orange.
        assertEquals("03:01", formatTime(warning + 1))
        assertEquals(Phase.GREEN, phaseFor(warning + 1, warning))
        assertEquals("03:00", formatTime(warning))
        assertEquals(Phase.ORANGE, phaseFor(warning, warning))
    }

    @Test
    fun formatsCountdownRoundingUp() {
        assertEquals("20:00", formatTime(20 * MS_PER_MINUTE))
        assertEquals("20:00", formatTime(20 * MS_PER_MINUTE - 999))
        assertEquals("19:59", formatTime(20 * MS_PER_MINUTE - 1_000))
        assertEquals("00:01", formatTime(1))
        assertEquals("00:01", formatTime(1_000))
        assertEquals("01:00", formatTime(60_000))
    }

    @Test
    fun formatsZeroAndOvertime() {
        assertEquals("00:00", formatTime(0))
        assertEquals("00:00", formatTime(-999))
        assertEquals("+00:01", formatTime(-1_000))
        assertEquals("+01:23", formatTime(-83_500))
        assertEquals("+10:00", formatTime(-10 * MS_PER_MINUTE))
    }

    @Test
    fun formatsOvertimeUnderTheSign() {
        assertEquals("+00:00", formatOvertime(0))
        assertEquals("+00:00", formatOvertime(-999))
        assertEquals("+00:01", formatOvertime(-1_000))
        assertEquals("+01:23", formatOvertime(-83_500))
        assertEquals("+1:00:05", formatOvertime(-3_605_000))
    }

    @Test
    fun formatsHours() {
        assertEquals("59:59", formatTime(3_599_000))
        assertEquals("1:00:00", formatTime(60 * MS_PER_MINUTE))
        assertEquals("3:00:00", formatTime(180 * MS_PER_MINUTE))
        assertEquals("+1:00:05", formatTime(-3_605_000))
    }

    @Test
    fun countdownStartsPausedAtTheFullTime() {
        val countdown = Countdown.ready(durationMs = 60_000, warningMs = warning)
        assertTrue(countdown.isPaused)
        assertTrue(countdown.isAtStart)
        assertEquals(60_000, countdown.remaining(0))
        assertEquals(60_000, countdown.remaining(500_000))
    }

    @Test
    fun countdownFollowsTheClockOnceStarted() {
        val countdown = Countdown.ready(durationMs = 60_000, warningMs = warning).resume(nowMs = 1_000)
        assertFalse(countdown.isPaused)
        assertFalse(countdown.isAtStart)
        assertEquals(60_000, countdown.remaining(1_000))
        assertEquals(30_000, countdown.remaining(31_000))
        assertEquals(-5_000, countdown.remaining(66_000))
    }

    @Test
    fun pauseAndResumeNeitherLoseNorGainTime() {
        var countdown = Countdown.ready(durationMs = 60_000, warningMs = warning).resume(nowMs = 0)
        countdown = countdown.pause(nowMs = 10_000)
        assertTrue(countdown.isPaused)
        assertFalse(countdown.isAtStart)
        // Time stands still while paused.
        assertEquals(50_000, countdown.remaining(10_000))
        assertEquals(50_000, countdown.remaining(500_000))
        // Pausing again changes nothing.
        assertEquals(countdown, countdown.pause(nowMs = 600_000))

        countdown = countdown.resume(nowMs = 500_000)
        assertFalse(countdown.isPaused)
        assertEquals(50_000, countdown.remaining(500_000))
        assertEquals(40_000, countdown.remaining(510_000))
        // Resuming a running countdown changes nothing.
        assertEquals(countdown, countdown.resume(nowMs = 520_000))
    }

    @Test
    fun resetGoesBackToTheFullTimePaused() {
        val ready = Countdown.ready(durationMs = 60_000, warningMs = warning)
        // From running in overtime.
        val reset = ready.resume(nowMs = 0).reset()
        assertEquals(ready, reset)
        assertTrue(reset.isPaused)
        assertTrue(reset.isAtStart)
        assertEquals(60_000, reset.remaining(90_000))
        // From paused.
        assertEquals(ready, ready.resume(nowMs = 0).pause(nowMs = 5_000).reset())
    }

    @Test
    fun overtimeAlertSoundsAtTheMarkThenEveryMinute() {
        val after = 2 * MS_PER_MINUTE
        // Not before the first mark.
        assertFalse(overtimeAlertDue(10_000, 9_900, after))
        assertFalse(overtimeAlertDue(-after + 200, -after + 100, after))
        // At the first mark, whether a tick lands on it or steps over it.
        assertTrue(overtimeAlertDue(-after + 50, -after, after))
        assertTrue(overtimeAlertDue(-after + 50, -after - 50, after))
        // Not again until a minute later: in particular not at 30 s.
        assertFalse(overtimeAlertDue(-after, -after - 100, after))
        assertFalse(overtimeAlertDue(-after - 29_950, -after - 30_050, after))
        assertFalse(overtimeAlertDue(-after - 59_800, -after - 59_900, after))
        assertTrue(overtimeAlertDue(-after - 59_950, -after - 60_050, after))
        assertFalse(overtimeAlertDue(-after - 60_050, -after - 60_150, after))
        assertTrue(overtimeAlertDue(-after - 119_950, -after - 120_000, after))
        // Reset jumps back to the full time: no alert.
        assertFalse(overtimeAlertDue(-after - 5_000, 60_000, after))
    }

    @Test
    fun overtimeAlertSoundsAtEveryMarkOverTenMinutes() {
        val after = MS_PER_MINUTE
        var played = 0
        var previous = 1_000L
        // Ten minutes of 100 ms ticks: the mark at +1:00, then one a minute up to +10:00.
        for (remaining in 900L downTo -10 * MS_PER_MINUTE step 100) {
            if (overtimeAlertDue(previous, remaining, after)) played++
            previous = remaining
        }
        assertEquals(10, played)
    }
}
