// SPDX-License-Identifier: GPL-2.0-or-later

package com.qoxi.timer.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import com.qoxi.timer.Phase

val TimeGreen = Color(0xFF2E7D32)
val TimeOrange = Color(0xFFEF6C00)
val TimeRed = Color(0xFFC62828)

/** The bright end of the overtime pulse. */
val TimeRedBright = Color(0xFFF44336)

val SetupBackground = Color(0xFF121212)

fun Phase.color(): Color = when (this) {
    Phase.GREEN -> TimeGreen
    Phase.ORANGE -> TimeOrange
    Phase.RED -> TimeRed
}

@Composable
fun QoxiTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = Color(0xFF66BB6A),
            onPrimary = Color.Black,
            primaryContainer = TimeGreen,
            onPrimaryContainer = Color.White,
            secondaryContainer = Color(0xFF3A3A3A),
            onSecondaryContainer = Color.White,
            background = SetupBackground,
            surface = SetupBackground,
        ),
        content = content,
    )
}
