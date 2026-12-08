// SPDX-License-Identifier: GPL-2.0-or-later

package com.qoxi.timer.remote

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager

/**
 * The tablet's battery right now, or null if the system doesn't say. Reads the system's
 * last battery broadcast, so it needs no permission and is cheap enough to call per request.
 */
fun Context.batteryStatus(): BatteryStatus? {
    val intent: Intent = registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED)) ?: return null
    val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
    val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, -1)
    if (level < 0 || scale <= 0) return null
    // Plugged in at all (even when full, or on a charger too weak to charge) is what matters
    // to the moderator: it won't run out.
    val pluggedIn = intent.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) != 0
    return BatteryStatus(percent = (level * 100 + scale / 2) / scale, pluggedIn = pluggedIn)
}
