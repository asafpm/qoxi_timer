// SPDX-License-Identifier: GPL-2.0-or-later

package com.qoxi.timer

import android.media.AudioManager
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.qoxi.timer.ui.QoxiTheme
import com.qoxi.timer.ui.SetupScreen
import com.qoxi.timer.ui.TimerScreen

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        // The volume buttons set the alert's loudness, even when nothing is playing.
        volumeControlStream = AudioManager.STREAM_MUSIC
        setContent {
            QoxiTheme {
                val viewModel: TimerViewModel = viewModel()
                val state by viewModel.state.collectAsStateWithLifecycle()
                val countdown = state.countdown

                // Surface also sets the default (light) text colour for both screens.
                Surface(Modifier.fillMaxSize()) {
                    if (countdown == null) {
                        SetupScreen(
                            talkMinutes = state.talkMinutes,
                            warningMinutes = state.effectiveWarningMinutes,
                            soundEnabled = state.soundEnabled,
                            alertMinutes = state.alertMinutes,
                            onTalkMinutesChange = viewModel::setTalkMinutes,
                            onWarningMinutesChange = viewModel::setWarningMinutes,
                            onSoundEnabledChange = viewModel::setSoundEnabled,
                            onAlertMinutesChange = viewModel::setAlertMinutes,
                            onTestSound = viewModel::testSound,
                            onStart = viewModel::configure,
                        )
                    } else {
                        TimerWindowMode()
                        TimerScreen(
                            remainingMs = state.remainingMs,
                            warningMs = countdown.warningMs,
                            paused = countdown.isPaused,
                            atStart = countdown.isAtStart,
                            soundEnabled = state.soundEnabled,
                            alertMs = state.alertMinutes * MS_PER_MINUTE,
                            onToggleSound = { viewModel.setSoundEnabled(!state.soundEnabled) },
                            onTogglePause = viewModel::togglePause,
                            onReset = viewModel::reset,
                            onBackToSetup = viewModel::backToSetup,
                        )
                    }
                }
            }
        }
    }
}

/**
 * While the timer screen is shown (running, paused or in overtime): keeps the tablet awake
 * and hides the system bars. Both are undone on leaving it, so the setup screen follows the
 * device's normal screen timeout. The flag belongs to the window, so it needs no permission
 * and stops applying by itself if the app goes to the background.
 */
@Composable
private fun TimerWindowMode() {
    val window = LocalActivity.current?.window ?: return
    DisposableEffect(window) {
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        val bars = WindowCompat.getInsetsController(window, window.decorView)
        bars.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        bars.hide(WindowInsetsCompat.Type.systemBars())
        onDispose {
            window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            bars.show(WindowInsetsCompat.Type.systemBars())
        }
    }
}
