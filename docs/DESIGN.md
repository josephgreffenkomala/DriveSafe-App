# Design implementation

Reference: [DriveSafe Figma copy](https://www.figma.com/design/w7AYamLYpGHAecdab57ne4/DriveSafe--Copy-).

The newer, internally consistent three-tab screens are the baseline. Older four-tab/refined variants remain in the design file but are not mixed into this navigation.

| View | Figma frame | Source |
| --- | --- | --- |
| Connected dashboard | `5:1066` | `ui/home/HomeScreen.kt` |
| Offline dashboard | `6:1336` | `ui/home/HomeScreen.kt` |
| Contact list | `9:1827` | `ui/contacts/ContactsScreen.kt` |
| Add/edit contacts | `25:2103` | `ui/contacts/ContactsScreen.kt` |
| Connect device | `6:1499`, `6:1688` | `ui/device/DeviceScreen.kt` |
| Accident countdown | `25:2305` | `ui/emergency/EmergencyScreen.kt` |
| Incident details | `25:2343` | `ui/emergency/EmergencyScreen.kt` |
| Confirmed cancellation | `25:2474` | `ui/emergency/EmergencyScreen.kt` |

Screens use Inter, #1A73E8 interaction blue, #005BBF brand blue, #F8F9FA background, 24 dp horizontal page margins, 12 dp cards, and the shared 60 dp header / 66 dp navigation. Native safe areas and scroll containers adapt the Figma frames to different phones and larger text. The add-contact and pairing inputs retain the 48 dp field geometry.

`design/assets.json` records every downloaded asset's Figma frame/layer IDs, intrinsic dimensions, source file, portable PNG resource, and SHA-256. Original SVGs are preserved without path extraction or redrawing. Exact matching header assets are reused across tabs; their hashes match. Dynamic data is supplied by the device or stored configuration. The app icon in `assets/generated` is an original code-native vector for launcher use, which was absent from Figma.

Additional interfaces cover permission errors, scan results, local draft synchronization, device read-back/import, owner/countdown settings, USSD balance, calibration, test confirmations, sensor telemetry, and offline/empty/error states. These reuse the same typography, colors, and components.

Behavior changes required by the available protocol:

- BLE firmware advertises as DriveSafe-XXXX; the separate Wi-Fi preview firmware joins an existing network. Pairing instructions follow the selected transport.
- Home shows GPS fix/satellite information because STATUS has no live coordinates or street address.
- SOS opens a confirmed phone call to the primary contact. SIMCRASH is reserved for explicit device tests.
- “Send now” is omitted because the protocol has no such command.
- Incident details display the device's sending phase without claiming per-recipient SMS receipts. The map opens real event coordinates; the bundled map thumbnail is an illustration.
- A green cancellation screen requires CANCELLED, not just normal post-alert COOLDOWN. It does not invent a device cancellation timestamp.
- Configuration and diagnostic sections extend scrollable screens because these operations are present in the backend contract but absent from the latest compact designs.

Rendered previews are in `docs/previews`. Recreate them with:

```sh
./gradlew :shared:renderScreenshots
```

These use deterministic, explicitly isolated desktop fixtures. Android and iOS entrypoints do not use preview data. Review the rendered images alongside the listed Figma frames; device text, phone formatting, disabled controls, safe areas, and protocol-driven content will vary with real state.
