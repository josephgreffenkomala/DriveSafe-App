# Integration contract

## BLE

Source of truth: `DriveSafe-firmware/config.h`, `bleif.cpp`, `gsm.cpp`, and `DriveSafe.ino` (supplied 1.2.0, integrated as 1.2.1).

Discovered by `DriveSafe-` name prefix or service UUID `4f1a0000-9c1e-4a2b-8d33-7b21c0de5afe`.

| Characteristic suffix | Direction | Purpose |
| --- | --- | --- |
| `0001` | read / write with response | CONFIG |
| `0002` | read / notify | STATUS |
| `0003` | read / notify | EVENT |
| `0004` | write with response | plain-text command |

All suffixes share `4f1a` prefix and `-9c1e-4a2b-8d33-7b21c0de5afe` tail. Android negotiates MTU before discovery. Both notification subscriptions must succeed before READY. Operations are serialized, acknowledged, timed out, and invalidated after disconnect. CONFIG JSON is fragmented at the negotiated payload size. The firmware accumulates fragments until braces balance. EVENT is readable as well as notifiable: both native adapters read the full value after a truncated notification and after READY, recovering incidents already in progress. Reads share the serialized GATT operation path.

CONFIG write:

```json
{"owner":"Olivia","profile":"motor","countdown":30,"contacts":[{"n":"Ayah","p":"+628123456789","pr":1}]}
```

CONFIG read:

```json
{"dev":"DriveSafe-A1","own":"Olivia","prof":"motor","cd":30,"cnt":1,"max":5,"c":[{"n":"Ayah","p":"+628123456789","pr":1}],"bal":"Rp 10000","balage":120}
```

Read/write schemas intentionally differ. Every write includes `contacts`, including `contacts:[]`; firmware clears its contact store before parsing the array. Read-back must match owner, profile, countdown, contact count, names, phones, and priorities. Old firmware without readable CONFIG is left unconfirmed.

STATUS uses `st, bat, sens, gps, sat, gsm, spd, con, cd, prof`. Known states: BOOT, CALIB, MONITOR, VERIFY, COUNTDOWN, ALERT, CANCELLED, COOLDOWN, PAIRING. Unknown future states are not presented as safe monitoring. Heartbeat timestamps update even if repeated STATUS JSON has identical values; telemetry older than six seconds is no longer displayed as live.

EVENT uses `seq, ph, ts, g, j, r, roll, pitch, sev, sevn, type, typen, lat, lon, map`. Longitude is `lon`, not `lng`; `ts=0` means no GPS time. `{}` means no active event. SENDING and SENT share one sequence. SENT means the device finished its send routine; it is not proof of receipt by each contact. Dismissed sequences are suppressed until the connection session resets.

| Command | Verification / UI |
| --- | --- |
| CANCEL | Only during COUNTDOWN; wait for CANCELLED; physical-button fallback on failure |
| TEST_SMS | Confirm before writing; describe write acceptance without claiming SMS delivery |
| SIMCRASH | Confirm before writing; full incident/SMS flow can run |
| RECAL | Available in MONITOR; command accepted without a completion acknowledgment; keep the device still |
| CLEARCON | Legacy firmware command; app uses `contacts:[]` and verifies the empty readback |
| PULSA `<USSD>` | MONITOR only, 3–17 characters from digits/*/#; poll CONFIG up to 90 seconds; reject stale result; stop on VERIFY/COUNTDOWN/ALERT |

Firmware constraints: max 5 contacts, owner 19 UTF-8 bytes, contact name 15 UTF-8 bytes, phone 8–15 characters with optional leading `+`, profiles `sepeda/motor/mobil`, countdown 5–120, payload below 768 bytes. Quotes, slashes, backslashes, braces, control characters, and reserved JSON key names are rejected because the original device parser does not safely handle them.

Firmware integration fixes in 1.2.1:

- `waitFor` captures the complete USSD line rather than returning at `+CUSD:`. Its buffer accommodates UCS-2 replies.
- USSD registration/waits check the device state and abort when it leaves MONITOR, releasing the communications task for emergency handling.
- CONFIG readback fits the 512-byte GATT attribute limit. Optional balance text occupies the remaining space after complete settings/contacts; truncation preserves UTF-8 and JSON escapes.
- The phone still requires exact settings/contact readback before showing sync success. A fresh mismatch invalidates a previously saved sync marker.

## Wi-Fi firmware in this repo

The firmware is a **Wi-Fi station**, configured using `include/wifi_credentials.h` copied from the example. The app must join the same network, then use the ESP32 IP printed on serial output. It does not create the hotspot described in the original Figma text.

| Route / event | Payload |
| --- | --- |
| GET `/events`, event `gyro_readings` | JSON string numbers `gyroX,gyroY,gyroZ` |
| event `accelerometer_readings` | JSON string numbers `accX,accY,accZ` in m/s² |
| event `temperature_reading` | plain floating-point Celsius |
| GET `/reset` | reset all gyro axes |
| GET `/resetX`, `/resetY`, `/resetZ` | reset a single axis |

The client uses SSE, ignores malformed frames, and limits UI publication to 20 Hz while consuming the 200 Hz stream. It accepts local addresses only and remembers the last valid address. A valid sensor frame must arrive within ten seconds; six and a half seconds without one clears stale readings and disables resets. Reset success requires HTTP 2xx with the firmware body `OK`. Cancelled connection sessions cannot publish old values. Plain HTTP is necessary for this firmware and enabled for Android; iOS allows local networking in ATS. Actual device/OS behavior must be tested for numeric IPs and local network permission prompts.

## Hardware acceptance checklist

To reproduce the BLE board build with Arduino CLI:

```sh
arduino-cli core update-index --additional-urls https://espressif.github.io/arduino-esp32/package_esp32_index.json
arduino-cli core install esp32:esp32@3.3.12 --additional-urls https://espressif.github.io/arduino-esp32/package_esp32_index.json
arduino-cli lib install TinyGPSPlus@1.0.3
bash scripts/check-firmware.sh
bash scripts/build-firmware.sh
```

The script creates a correctly named temporary Arduino sketch, builds for ESP32 Dev Module / Huge APP, and exports binaries under `DriveSafe-firmware/build` (ignored by Git). It does not flash hardware. Use JDK 17 and `./gradlew :shared:desktopTest :app:assembleDebug :app:lintDebug` for the mobile checks.

1. Flash the supplied BLE firmware with the 1.2.1 integration fixes. Confirm its UUIDs, characteristic properties, and board wiring against config.h.
2. Android 11 and 12+: grant/deny/retry permissions, toggle Bluetooth, scan timeout, connect, reconnect, switch devices, and forget.
3. iPhone: Bluetooth denied/authorized, Bluetooth toggled, physical peripheral discovery, reconnect, long CONFIG writes, and notification subscription failures.
4. Save 1 and 5 contacts with distinct priorities; disconnect/restart both sides; read back exact data. Delete all contacts and confirm CONFIG/STATUS are empty.
5. Trigger a test incident with owned numbers: verify three-second cancellation lock, physical cancellation, BLE cancellation, command timeout, and loss of Bluetooth during countdown.
6. Confirm SENDING→SENT does not duplicate one incident; test restart/sequence reset and GPS timestamp zero.
7. Verify SMS on the actual carrier/SIM, low signal, no GPS, no balance, and USSD interruption during an incident. Do not infer recipient delivery from SENT.
8. Flash checked-in Wi-Fi firmware separately: verify all three SSE event types and four reset routes on both platforms.
9. Validate iOS on macOS/Xcode and physical iPhone before claiming release readiness. The Linux workspace cannot execute Apple builds.
