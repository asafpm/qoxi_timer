# Qoxi Timer

A countdown timer for conference speakers, meant for a tablet facing the podium.

- **Green** while time remains.
- **Orange** from the warning time on (3 minutes left by default, adjustable from 1 to 10).
- **Red** at zero. The background then pulses and the time counts up as `+MM:SS`.

Optionally, a sound plays once the overtime reaches a set number of minutes, then every 30 seconds.

To use it:

1. Set the talk length with **−** / **+** (hold to go faster) or a preset (25 or 40 min), then press **SET**.
2. The countdown screen opens paused at the full time. Press **Start** in the bottom-right corner.
3. During the talk, the corner buttons pause/resume, reset the time to the start (after confirming),
   and turn the overtime sound on or off.

While the time is at its start, **Change time** goes back to setup.
The tablet stays awake while the countdown screen is shown.
The settings are remembered.

## Build

Requires the Android SDK (platform 37) and a JDK 17 or newer.

```sh
./gradlew testDebugUnitTest      # unit tests
./gradlew assembleDebug          # app/build/outputs/apk/debug/app-debug.apk
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

## License

GPL-2.0-or-later. See [LICENSE](LICENSE).
