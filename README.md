# Qoxi Timer

A countdown timer for conference speakers, meant for a tablet facing the podium.

- **Green** while time remains.
- **Orange** from the warning time on (3 minutes left by default, adjustable from 1 to 10).
- **Red** at zero. The background then pulses and the time counts up as `+MM:SS`.

Optionally, a sound plays once the overtime reaches a set number of minutes, then every minute.

To use it:

1. Set the talk length with **−** / **+** (hold to go faster) or a preset (25 or 40 min), then press **SET**.
2. The countdown screen opens paused at the full time. Press **Start** in the bottom-right corner.
3. During the talk, the corner buttons pause/resume, reset the time to the start (after confirming),
   and turn the overtime sound on or off.

While the time is at its start, **Change time** goes back to setup.
The tablet stays awake while the countdown screen is shown.
The settings are remembered.

## Remote control for the moderator

The tablet faces the speaker, so the moderator can follow and control the timer from a phone browser.
Nothing needs installing on the phone.

1. On the setup screen, turn on **Remote control for the moderator**.
   The tablet shows an address such as `http://192.168.1.23:8080` and a QR code for it.
2. On a phone connected to the **same Wi-Fi**, scan the QR code or type the address.
3. The page shows the time in the same colours as the tablet, updated every second.
   Its buttons start/pause/resume, reset, and turn the overtime sound on or off.
   It also shows the tablet's battery, and warns when it is at 15% or less and not plugged in.
4. While the tablet is on its setup screen, the page shows the same settings (talk length, warning,
   overtime sound) and a **Set on tablet** button. Before the timer starts, **Change time** goes back to them.
   Only the remote control switch itself stays on the tablet.

While remote control is on, the tablet also stays awake on the setup screen, so the moderator stays connected between talks.
Anyone on the same Wi-Fi who opens the address can use it, so turn it off when it isn't needed.

**If the page can't reach the tablet:** many venue (and some home) Wi-Fi networks block devices from talking to each other.
In that case, turn on the moderator phone's hotspot, connect the tablet to it, and open the new address the tablet shows.
Try this before the session.

## Build

Requires the Android SDK (platform 37) and a JDK 17 or newer.

```sh
./gradlew testDebugUnitTest      # unit tests
./gradlew assembleDebug          # app/build/outputs/apk/debug/app-debug.apk
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

## License

GPL-2.0-or-later. See [LICENSE](LICENSE).
