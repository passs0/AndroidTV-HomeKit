<h1 align="center">AndroidTV-HomeKit</h1>

<p align="center">
  Native Apple HomeKit TV bridge for Android TV with low-latency ADB remote control and web keyboard input.
</p>

<p align="center">
  <img src="https://img.shields.io/badge/Android%20TV-HomeKit-black?logo=apple" alt="Android TV HomeKit" />
  <a href="LICENSE"><img src="https://img.shields.io/badge/license-MIT-green" alt="MIT License" /></a>
</p>

<p align="center">
  <img src="pairing_screen.png" width="600" alt="AndroidTV-HomeKit Pairing Screen" />
</p>

---

## What it does

- **Native Apple Home integration:** Exposes your Android TV as a HomeKit Television accessory with power, volume, input switching, and iOS Control Center Remote support.
- **Zero-lag remote control:** Uses a persistent in-memory ADB connection so D-pad, Select, Back, and Home commands respond instantaneously.
- **Web keyboard input:** Hosts a lightweight keyboard page on port `9124` so you can type passwords and search queries from your phone or Mac.
- **Generic Android TV & English UI:** Cleaned-up English interface with an Apple Remote-inspired icon that works across Android TV and Google TV devices.

## Install

Build and install over ADB:

```zsh
git clone https://github.com/passs0/AndroidTV-HomeKit.git && cd AndroidTV-HomeKit
./gradlew assembleDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

Launch **HomeKit TV** on your TV, scan the pairing QR code in Apple Home, and enable Wireless Debugging if prompted.

## Credits

- Upstream [ichZara/AndroidTV-HomeKit](https://github.com/ichZara/AndroidTV-HomeKit) and [samuelthomas2774/android-tv-homekit](https://github.com/samuelthomas2774/android-tv-homekit).
- Built with [Google Antigravity](https://antigravity.google) — persistent low-latency ADB injector, web keyboard server, generic Android TV support, and English UI polish on top of upstream, steered and tested by hand.

## License

[MIT](LICENSE)
