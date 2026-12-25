<p align="center">
  <img src="app/src/main/res/mipmap-xxxhdpi/icon.png" width="160" height="160" alt="Android TV HomeKit Icon" />
</p>

<h1 align="center">Android TV HomeKit</h1>

<p align="center">
  Native Apple HomeKit TV bridge for Android TV with low-latency ADB remote control and web keyboard input.
</p>

<p align="center">
  <img src="https://img.shields.io/badge/Android%20TV-8.0%2B-black?logo=android" alt="Android TV 8.0+" />
  <a href="LICENSE"><img src="https://img.shields.io/badge/license-MIT-green" alt="MIT License" /></a>
</p>

<p align="center">
  <img src="assets/preview.png" width="600" alt="Android TV HomeKit" />
</p>

---

## What it does

- **Native Apple Home integration:** Exposes your Android TV as a HomeKit Television accessory with power, volume and mute, HDMI/app input switching, and iOS Control Center Remote support.
- **Zero-lag remote control:** Maintains a persistent local ADB connection on port `5555` with an in-memory key injector so D-pad, Select, Back, Home, and playback controls respond instantaneously.
- **Web keyboard input:** Hosts a lightweight keyboard page on port `9124` with live typing and quick navigation keys so you can enter text from your phone or Mac.
- **Universal Android TV setup:** Works across Android TV and Google TV devices (Android 8.0+) with an English TV setup dashboard, pairing reset, and an Apple Remote-inspired launcher icon.

## Install

Enable **Developer Options** and **ADB debugging** (with TCP/IP ADB listening on port `5555`) on your TV, then clone with submodules, build, connect, and install:

```zsh
git clone --recursive https://github.com/passs0/android-tv-homekit.git && cd android-tv-homekit
./gradlew assembleDebug
adb connect <TV_IP>:5555
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

Launch **HomeKit TV** on your TV, choose **Always allow** on the ADB authorization prompts (for both your computer and the TV's local loopback remote), and scan the pairing QR code in Apple Home. If the local remote stays disconnected after authorizing, select **Reconnect Local Remote (ADB)** on screen.

To keep the background HomeKit service running without Android TV Doze or standby killing it:

```zsh
adb shell dumpsys deviceidle whitelist +uk.org.fancy.AndroidTvHomeKit
adb shell am set-standby-bucket uk.org.fancy.AndroidTvHomeKit active
adb shell cmd appops set uk.org.fancy.AndroidTvHomeKit RUN_IN_BACKGROUND allow
adb shell cmd appops set uk.org.fancy.AndroidTvHomeKit RUN_ANY_IN_BACKGROUND allow
adb shell am start-foreground-service -n uk.org.fancy.AndroidTvHomeKit/.HomeKitService
```

## Credits

- Upstream [ichZara/AndroidTV-HomeKit](https://github.com/ichZara/AndroidTV-HomeKit) and [samuelthomas2774/android-tv-homekit](https://github.com/samuelthomas2774/android-tv-homekit).
- Built with [Google Antigravity](https://antigravity.google) — persistent low-latency ADB injector, web keyboard server, universal Android TV support, and English setup dashboard on top of upstream, steered and tested by hand.

## License

[MIT](LICENSE)
