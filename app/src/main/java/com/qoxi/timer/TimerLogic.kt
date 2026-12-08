// SPDX-License-Identifier: GPL-2.0-or-later

package com.qoxi.timer

import java.util.Locale

/** Background colour stage shown to the speaker. */
enum class Phase { GREEN, ORANGE, RED }

const val MS_PER_SECOND = 1_000L
const val MS_PER_MINUTE = 60_000L

const val MIN_TALK_MINUTES = 1
const val MAX_TALK_MINUTES = 180
const val MIN_WARNING_MINUTES = 1
const val MAX_WARNING_MINUTES = 10
const val MIN_ALERT_MINUTES = 1
const val MAX_ALERT_MINUTES = 30

/**
 * GREEN while more than [warningMs] remains, ORANGE once at or under it, RED from zero on.
 * The boundaries match [formatTime]: the screen turns orange as it first shows the warning
 * time (e.g. 03:00) and red as it shows 00:00.
 */
fun phaseFor(remainingMs: Long, warningMs: Long): Phase = when {
    remainingMs <= 0 -> Phase.RED
    remainingMs <= warningMs -> Phase.ORANGE
    else -> Phase.GREEN
}

/** Once the overtime alert has sounded, it sounds again every this often. */
const val ALERT_REPEAT_MS = 60_000L

/**
 * True when, between two readings of the remaining time, the overtime reaches [alertAfterMs]
 * or one more [ALERT_REPEAT_MS] past it. Comparing readings (rather than remembering what
 * has played) makes it sound once per mark, never on a reset, and, if the sound is switched
 * on late, from the next mark on.
 */
fun overtimeAlertDue(previousRemainingMs: Long, remainingMs: Long, alertAfterMs: Long): Boolean =
    alertMarksPassed(remainingMs, alertAfterMs) > alertMarksPassed(previousRemainingMs, alertAfterMs)

/** How many alert marks (at [alertAfterMs] of overtime, then every minute) are behind us. */
private fun alertMarksPassed(remainingMs: Long, alertAfterMs: Long): Long {
    val pastFirstMark = -remainingMs - alertAfterMs
    return if (pastFirstMark < 0) 0 else pastFirstMark / ALERT_REPEAT_MS + 1
}

/**
 * Before zero: `MM:SS`, rounding seconds up so a 20-minute talk starts at 20:00 and the last
 * second shows 00:01. At zero: 00:00. Overtime: `+MM:SS`, counting whole seconds over.
 * From one hour on the minutes gain an hours field: `H:MM:SS`.
 */
fun formatTime(remainingMs: Long): String {
    if (remainingMs > 0) return clock((remainingMs + MS_PER_SECOND - 1) / MS_PER_SECOND)
    val overSeconds = -remainingMs / MS_PER_SECOND
    return if (overSeconds == 0L) clock(0) else "+" + clock(overSeconds)
}

/**
 * The overtime under the "Time is up" sign: `+MM:SS` (or `+H:MM:SS`) of whole seconds past
 * zero, from `+00:00` at zero itself.
 */
fun formatOvertime(remainingMs: Long): String = "+" + clock(maxOf(0L, -remainingMs) / MS_PER_SECOND)

private fun clock(totalSeconds: Long): String {
    val hours = totalSeconds / 3600
    val minutes = totalSeconds / 60 % 60
    val seconds = totalSeconds % 60
    return if (hours > 0) {
        String.format(Locale.ROOT, "%d:%02d:%02d", hours, minutes, seconds)
    } else {
        String.format(Locale.ROOT, "%02d:%02d", minutes, seconds)
    }
}

/**
 * A countdown measured against a monotonic clock, so it never drifts: while running it only
 * remembers when it ends; while paused it remembers how much was left.
 * It begins paused at its full duration ([ready]) and is started with [resume].
 */
data class Countdown(
    val durationMs: Long,
    val warningMs: Long,
    private val endAtMs: Long = 0,
    private val pausedRemainingMs: Long? = durationMs,
) {
    val isPaused: Boolean get() = pausedRemainingMs != null

    /** Paused with no time used yet: never started, or just reset. */
    val isAtStart: Boolean get() = pausedRemainingMs == durationMs

    fun remaining(nowMs: Long): Long = pausedRemainingMs ?: (endAtMs - nowMs)

    fun pause(nowMs: Long): Countdown =
        if (isPaused) this else copy(pausedRemainingMs = remaining(nowMs))

    fun resume(nowMs: Long): Countdown =
        pausedRemainingMs?.let { copy(endAtMs = nowMs + it, pausedRemainingMs = null) } ?: this

    /** Back to the full duration, paused, waiting to be started again. */
    fun reset(): Countdown = ready(durationMs, warningMs)

    companion object {
        fun ready(durationMs: Long, warningMs: Long): Countdown =
            Countdown(durationMs = durationMs, warningMs = warningMs)
    }
}
