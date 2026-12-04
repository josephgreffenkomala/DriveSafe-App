# DriveSafe

Imported from the supplied `DriveSafe-App.zip` archive. Original repository: [lisaolivia/DriveSafe-App](https://github.com/lisaolivia/DriveSafe-App). This repository contains a snapshot of the archived project; the archive's Git history, build caches, and machine-specific configuration are excluded. The archived Android debug APK is available as a release asset.

Kotlin Multiplatform mobile app for Android and iOS, using Compose Multiplatform for shared screens and native Bluetooth adapters (Android BluetoothGatt / iOS CoreBluetooth).

Start with the [simple installation and usage guide](docs/INSTALL_AND_USE.md). Build evidence and remaining device checks are in [VALIDATION.md](docs/VALIDATION.md).

## Run

Use JDK 17 and Android SDK 36. Set `sdk.dir` in your **untracked** `local.properties` or set `ANDROID_HOME`. Android Studio can open this repository directly.

```sh
bash ./gradlew :app:assembleDebug
bash ./gradlew :shared:desktopTest
bash ./gradlew :app:lintDebug
```

Install `app/build/outputs/apk/debug/app-debug.apk` on an Android device. Grant Bluetooth permission from the IoT connection flow; Android 6–11 also require location permission and location services for BLE scanning.

On a Mac with Xcode and an Android SDK installed (the Gradle build configures both platforms):

```sh
open iosApp/DriveSafe.xcodeproj
```

The checked-in Xcode project opens directly. `iosApp/project.yml` can optionally regenerate it with XcodeGen. Select the DriveSafe scheme and your signing team, then run. The Xcode build phase compiles and embeds `DriveSafeShared`. iOS 15+ is targeted. Use a **physical iPhone** for Bluetooth testing. The simulator can exercise screens and Wi-Fi telemetry.

A desktop preview, with Bluetooth disabled, is available with `bash ./gradlew :shared:run`.

## App structure

- `shared/src/commonMain`: shared UI, firmware protocol, validation, configuration persistence contract, device state, Wi-Fi SSE client.
- `app`: Android launcher, runtime permission flow, Bluetooth GATT implementation, private preferences.
- `shared/src/iosMain`: CoreBluetooth implementation, NSUserDefaults persistence, Compose UIViewController entrypoint.
- `iosApp`: SwiftUI host and reproducible XcodeGen project spec.
- `shared/src/commonTest`: protocol and repository tests using a fake transport; no real SMS are sent by tests.
- `DriveSafe-firmware`: supplied ESP32 BLE emergency firmware, with version 1.2.1 integration fixes.
- `src/main.cpp`, `data/`, `platformio.ini`: separate original ESP32 Wi-Fi prototype.

## Device interfaces

This repository contains **two firmware targets**. `DriveSafe-firmware` implements BLE configuration, emergency states, SMS/calls, and USSD balance checking. `src/main.cpp` implements a separate Wi-Fi sensor preview. The app contract has been checked against the supplied BLE source. Physical hardware and carrier tests are still needed to verify SMS, cancellation, persistence, and balance end to end.

See [integration contract and hardware checklist](docs/INTEGRATION.md).

The UI follows the newer three-tab screens in the [DriveSafe Figma copy](https://www.figma.com/design/w7AYamLYpGHAecdab57ne4/DriveSafe--Copy-). Original exported assets are in `assets/figma`; portable raster versions and Inter font are bundled in Compose resources. Additional connection errors, empty states, sensor diagnostics, configuration forms, and confirmation dialogs use the same design tokens.

## Behavior

- Add, edit, remove, and prioritize up to five contacts; drafts survive app restarts.
- Save device owner, vehicle profile, and countdown (5–120 seconds). Vehicle name is local display metadata because firmware has no matching field.
- Configuration success requires matching CONFIG read-back; GATT write acceptance or matching contact count alone is not treated as confirmed synchronization.
- Emergency countdown comes from the device. Cancellation waits for CANCELLED before displaying the green confirmation screen. On disconnection the countdown view remains visible with physical-button guidance.
- Test SMS and simulated crashes require in-app confirmation and may send **real SMS** when used with hardware.
- SOS opens the phone dialer for the primary contact after a three-second hold and confirmation. There is no firmware command for manual SOS or “send now.”
- No fake street address or per-recipient SMS delivery receipt is shown: the BLE protocol does not provide these.
- Wi-Fi telemetry is explicitly a sensor preview, separate from BLE emergency monitoring.

## Validation limits

Automated tests verify the software contract, not physical sensor detection, carrier delivery, or background behavior on real phones. Android/iOS foreground operation is implemented; continuous background BLE monitoring and system emergency notifications are not implemented. The device must perform its own detection and SMS delivery independently.

No server credentials or cloud backend URL are needed for the checked-in interfaces. App Store signing, distribution, and device testing require the platform accounts and hardware.
