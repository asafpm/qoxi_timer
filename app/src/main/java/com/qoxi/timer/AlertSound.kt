// SPDX-License-Identifier: GPL-2.0-or-later

package com.qoxi.timer

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.min
import kotlin.math.sin

/**
 * The overtime alert: three bright "ding"s, about a second long, played at the alert mark and
 * every minute after it. It is generated in memory, so the app needs no sound file. It plays
 * on the media stream, so the tablet's volume buttons set how loud it is.
 */
class AlertSound {
    private var track: AudioTrack? = null

    fun play() {
        val t = track ?: build().also { track = it }
        if (t.playState == AudioTrack.PLAYSTATE_PLAYING) t.stop()
        t.reloadStaticData()
        t.play()
    }

    fun release() {
        track?.release()
        track = null
    }

    private fun build(): AudioTrack {
        val pcm = chime()
        return AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build(),
            )
            .setAudioFormat(
                AudioFormat.Builder()
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setSampleRate(SAMPLE_RATE)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build(),
            )
            .setTransferMode(AudioTrack.MODE_STATIC)
            .setBufferSizeInBytes(pcm.size * 2)
            .build()
            .apply { write(pcm, 0, pcm.size) }
    }

    private fun chime(): ShortArray {
        val note = SAMPLE_RATE * NOTE_MS / 1000
        val step = SAMPLE_RATE * (NOTE_MS + GAP_MS) / 1000
        val pcm = ShortArray(step * (NOTES - 1) + note)
        repeat(NOTES) { n ->
            for (i in 0 until note) {
                val t = i.toDouble() / SAMPLE_RATE
                // A short fade-in avoids a click; the decay makes it ring like a bell.
                val envelope = min(1.0, t / 0.005) * exp(-t * 6)
                // The octave above gives it a brighter, bell-like edge.
                val wave = 0.75 * sin(2 * PI * FREQUENCY * t) + 0.25 * sin(4 * PI * FREQUENCY * t)
                pcm[n * step + i] = (wave * envelope * 0.9 * Short.MAX_VALUE).toInt().toShort()
            }
        }
        return pcm
    }

    private companion object {
        const val SAMPLE_RATE = 44_100
        const val FREQUENCY = 1046.5 // C6
        const val NOTES = 3
        const val NOTE_MS = 300
        const val GAP_MS = 80
    }
}
