// SPDX-License-Identifier: GPL-2.0-or-later

package com.qoxi.timer.ui

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import io.nayuki.qrcodegen.QrCode
import kotlin.math.floor

/** [text] as a QR code: black modules on white, with the quiet margin scanners need. */
@Composable
fun QrCodeImage(text: String, modifier: Modifier = Modifier) {
    val qr = remember(text) { QrCode.encodeText(text, QrCode.Ecc.MEDIUM) }
    Canvas(modifier) {
        drawRect(Color.White)
        val modules = qr.size + 2 * QUIET_MODULES
        // Whole pixels per module keep the edges sharp; the leftover is split around it.
        val cell = floor(size.minDimension / modules)
        val origin = Offset(
            (size.width - cell * modules) / 2 + cell * QUIET_MODULES,
            (size.height - cell * modules) / 2 + cell * QUIET_MODULES,
        )
        for (y in 0 until qr.size) {
            for (x in 0 until qr.size) {
                if (qr.getModule(x, y)) {
                    drawRect(Color.Black, origin + Offset(x * cell, y * cell), Size(cell, cell))
                }
            }
        }
    }
}

private const val QUIET_MODULES = 3
