# Validation record

Checked on Linux on 30 October 2026 using JDK 17, Android SDK 36, and the supplied BLE firmware (1.2.0 plus integration fixes, now 1.2.1).

| Check | Result |
| --- | --- |
| Kotlin protocol, persistence, sync, balance, emergency state, and event recovery tests | 29 passed |
| Real loopback HTTP/SSE integration and stream lifecycle tests | 5 passed |
| Android debug APK | Assembled; APK v2 signature verified; lint passed (0 errors, 35 warnings) |
| Firmware host tests (USSD response completion, bounded JSON/UTF-8 escaping) | Passed; also checked with AddressSanitizer/UndefinedBehaviorSanitizer |
| ESP32 BLE board compile | Passed: 1,215,455 bytes flash (38% of Huge APP), 81,260 bytes static RAM (24%) |
| Compose previews | 10 rendered and visually inspected |
| Figma assets | 73 source hashes and bundled resource files verified |
| Xcode project, shared scheme, Info.plist | Parsed successfully |

The new tests cover current settings reaching CONFIG, failed validation preserving the draft, exact readback verification, transient read failures, disconnects, stale balance rejection, truncated EVENT recovery, reconnect isolation, SSE first-data/stall timeouts, saved addresses, server switching, and reset acknowledgment bodies. Automated tests send no real SMS.

The settings and sensor previews are in `docs/previews/device-settings.png` and `docs/previews/sensor-offline.png`. They extend the same design tokens as the eight original Figma-derived previews. No temporary Figma asset URLs are used by runtime Kotlin code.

Reproduce the mobile and firmware host checks:

```sh
./gradlew :shared:desktopTest :shared:renderScreenshots :app:assembleDebug :app:lintDebug
bash scripts/check-firmware.sh
```

For the board compile, install Arduino CLI 1.5.1, Espressif ESP32 core 3.3.12, and TinyGPSPlus 1.0.3, then run:

```sh
bash scripts/build-firmware.sh
```

This targets ESP32 Dev Module with **Huge APP (3 MB No OTA/1 MB SPIFFS)** and exports binaries to `DriveSafe-firmware/build`. [Integration details](INTEGRATION.md) include tool installation commands.

Not executed here: Apple compilation/simulator tests, physical BLE permission/MTU/reconnection behavior, sensor crash detection, persistent configuration after power cycling, carrier USSD, actual SMS/calls, and phone background behavior. The iOS callback changes were reviewed but need a Mac/iPhone run. macOS CI is configured and has not been run in this workspace. Host tests and successful compilation do not establish physical-device compatibility.

Use the [hardware acceptance checklist](INTEGRATION.md#hardware-acceptance-checklist) before release. App monitoring currently runs in the foreground; the ESP32 performs detection and emergency delivery independently.
