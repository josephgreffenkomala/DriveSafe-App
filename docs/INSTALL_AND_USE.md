# Install and use DriveSafe

## Install on Android

Requires Android 7.0+ and Bluetooth LE.

1. Copy `app/build/outputs/apk/debug/app-debug.apk` to your phone and open it. Allow installation from that file manager when Android asks. This is a development build.
2. Open **DriveSafe** and turn on Bluetooth.
3. Open **IoT → CARI & HUBUNGKAN** and allow **Nearby devices/Bluetooth**. On Android 7–11, also allow location and turn on location services for scanning.

To build the APK yourself, open this repository in Android Studio, use **JDK 17**, and install **Android SDK 36**. Set the SDK path through Android Studio or `sdk.dir` in your untracked `local.properties`.

```sh
./gradlew :app:assembleDebug
# Optional, with USB debugging enabled and Android platform-tools installed:
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

## Install on iPhone

Requires a Mac with Xcode, JDK 17, Android SDK 36, and an iPhone on iOS 15+.

1. Open `iosApp/DriveSafe.xcodeproj` in Xcode.
2. Select the **DriveSafe** scheme, your iPhone, and your signing team under **Signing & Capabilities**. Set a unique bundle identifier if required by your team.
3. Build and run. Xcode builds the shared Kotlin framework automatically.
4. Allow Bluetooth. Allow local-network access if using the optional Wi-Fi preview.

Use a physical iPhone for BLE; the simulator cannot connect to the ESP32. Apple builds still need verification on a Mac; this workspace was checked on Linux.

## Prepare the device

Use the BLE firmware in [`DriveSafe-firmware`](../DriveSafe-firmware/README.md), including the **1.2.1 integration fixes** in this repository. The separate `src/main.cpp` firmware only supports Wi-Fi sensor previews.

1. Copy the files directly inside `DriveSafe-firmware` into an Arduino sketch folder named **DriveSafe** and open `DriveSafe.ino`.
2. Install the **esp32 by Espressif Systems** board package and **TinyGPSPlus by Mikal Hart**.
3. Select **ESP32 Dev Module**, flash size **4 MB**, and **Huge APP (3 MB No OTA/1 MB SPIFFS)**. Upload, then open Serial Monitor at **115200 baud**.
4. Keep the device still during startup calibration. BLE advertises as **DriveSafe-XXXX** after startup. If it is not discoverable, enter `pair` in Serial Monitor.

Wiring follows `DriveSafe-firmware/config.h` (the button uses **GPIO4**). Follow the firmware guide for sensor, GPS, SIM800L, and power setup. A working SIM and carrier signal are needed for SMS and balance checks.

## First setup

1. Open **IoT**, enter your vehicle name/type, choose **CARI & HUBUNGKAN**, and select your **DriveSafe-XXXX** device. Wait for connection readiness.
2. Scroll to **Pengaturan**. Enter the owner name, select `sepeda`, `motor`, or `mobil`, and set a countdown of **5–120 seconds**. Choose **Simpan di HP** before switching tabs.
3. Open **Kontak** and add your emergency contacts. Use a valid international number such as `+628123456789`; the device supports **five contacts**. Set the main contact as priority 1.
4. Choose **SIMPAN KE ALAT** on Kontak or **Kirim ke alat** under Pengaturan to send the configuration. In **Pengaturan**, this sends the fields currently shown along with your saved contacts. Wait for confirmation that the device contents match.
5. **Simpan di HP** saves a local draft only. After editing, deleting, or changing contact priority, send again. Deleting all contacts also clears them on the device after successful sync.

Names are limited by firmware storage: owner **19 UTF-8 bytes**, contact name **15 bytes**; phone numbers **8–15 characters** including `+`. The app explains invalid entries. Vehicle names are display metadata stored on the phone.

If the device already has the correct configuration, choose **Baca kontak dari alat**, then **Gunakan data dari alat** on Kontak; this replaces the phone’s saved contacts/settings with the device values.

## Everyday use and testing

- **Beranda** shows device status, battery, GPS, signal, and contact count. Keep the app open to view live monitoring. Data becomes unavailable if the device stops reporting.
- **Cek pulsa** under IoT sends your carrier’s USSD code, for example `*888#`. Enter the code appropriate to the device SIM; allow up to **90 seconds**. It is available while the device is monitoring.
- **Kirim SMS uji** sends a real test SMS to the primary contact after confirmation. Check receipt on that person’s phone; accepting the command does not prove delivery.
- **Simulasi kecelakaan** runs the device’s emergency flow and can send real SMS/calls. Use numbers you control. During the countdown, wait for the cancellation button to unlock (at least three seconds), then choose **SAYA BAIK-BAIK SAJA**. The green screen appears only after device confirmation.
- If cancellation is unconfirmed or Bluetooth drops, use the **physical device button** while the countdown is still active.
- **Kalibrasi ulang** requires the device to remain still for at least two seconds before moving it.
- Holding **SOS** for three seconds opens a confirmation and the phone dialer for your primary contact.

The device performs accident detection and SMS delivery independently. This app currently supports foreground monitoring; continuous background BLE alerts are not implemented.

## Optional Wi-Fi sensor preview

Flash the separate PlatformIO firmware (`src/main.cpp`) and configure its Wi-Fi credentials using the example in `include/`. Join the phone to the **same Wi-Fi network**, then open **IoT → Buka sensor melalui Wi-Fi** and enter the ESP32 IP printed in Serial Monitor, such as `192.168.1.100`. This firmware joins an existing network; it does not create a hotspot.

The preview shows gyro, acceleration, and temperature, with reset controls for all axes or X/Y/Z. The address is saved. If readings stop, reconnect after checking power, Wi-Fi, and the IP. Wi-Fi preview does not provide emergency SMS or BLE cancellation.

## If something fails

| Symptom | Action |
| --- | --- |
| Device missing | Check power, Bluetooth permissions, distance, and firmware advertising (`pair`). Android 7–11 also need location services. |
| Permission denied permanently | Open the app’s system settings, allow Bluetooth/location as applicable, then return and scan again. |
| Sync unconfirmed | Reconnect, read the device contents, and send again. Use the updated BLE firmware. |
| No SMS or balance result | Check the device SIM, signal, carrier USSD code, and GSM logs (`gsm`, `gsmlog`). |
| Sensor preview offline | Use the Wi-Fi firmware, same network, and current ESP32 IP. |

Build/test evidence and remaining physical-device checks are recorded in [VALIDATION.md](VALIDATION.md).
