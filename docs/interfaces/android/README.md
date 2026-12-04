# DriveSafe Android interfaces

23 individual PNG interfaces, each **1080 × 2400 pixels**, portrait **20:9**. These use the existing app design, Inter font, original assets, and Indonesian interface text. Each file presents a feature or distinct feature state, including its surrounding app navigation where applicable.

The images render the production Compose screens with isolated example data and illustrative Android system bars. They are interface previews, rather than screenshots captured on physical Android hardware. No hardware, SMS, calls, or external services are used during export.

| File | Feature |
| --- | --- |
| [01-dashboard-monitoring.png](png/01-dashboard-monitoring.png) | Device connection, battery, cellular signal, contacts, GPS, detection and speed |
| [02-notifications.png](png/02-notifications.png) | Notifications |
| [03-sos-call-confirmation.png](png/03-sos-call-confirmation.png) | SOS emergency call confirmation |
| [04-emergency-contacts.png](png/04-emergency-contacts.png) | Emergency contact list |
| [05-add-contact.png](png/05-add-contact.png) | Add a contact |
| [06-edit-contact-priority.png](png/06-edit-contact-priority.png) | Edit a contact and set the primary contact |
| [07-delete-contact-confirmation.png](png/07-delete-contact-confirmation.png) | Delete a contact |
| [08-sync-and-read-device-contacts.png](png/08-sync-and-read-device-contacts.png) | Save contacts to the device and read them back |
| [09-import-device-configuration.png](png/09-import-device-configuration.png) | Import device contacts and settings |
| [10-vehicle-owner-countdown-settings.png](png/10-vehicle-owner-countdown-settings.png) | Owner, vehicle profile, countdown and local/device saving |
| [11-sim-balance-ussd.png](png/11-sim-balance-ussd.png) | SIM balance and carrier USSD code |
| [12-sensor-calibration.png](png/12-sensor-calibration.png) | Sensor calibration and diagnostic controls |
| [13-test-sms-confirmation.png](png/13-test-sms-confirmation.png) | Test SMS confirmation |
| [14-accident-simulation-confirmation.png](png/14-accident-simulation-confirmation.png) | Accident simulation confirmation |
| [15-accident-countdown-cancel.png](png/15-accident-countdown-cancel.png) | Accident countdown and cancellation |
| [16-cancellation-confirmed.png](png/16-cancellation-confirmed.png) | Confirmed false-alarm cancellation |
| [17-incident-details-and-location.png](png/17-incident-details-and-location.png) | Incident data, impact force and map action |
| [18-emergency-sending-status.png](png/18-emergency-sending-status.png) | Device sending status and emergency recipient priorities |
| [19-wifi-sensor-connection.png](png/19-wifi-sensor-connection.png) | Wi-Fi sensor connection |
| [20-live-sensors-and-axis-reset.png](png/20-live-sensors-and-axis-reset.png) | Orientation, all/X/Y/Z reset, acceleration and temperature |
| [21-dashboard-offline.png](png/21-dashboard-offline.png) | Offline dashboard |
| [22-bluetooth-pairing.png](png/22-bluetooth-pairing.png) | Vehicle setup and Bluetooth pairing |
| [23-bluetooth-scan-results.png](png/23-bluetooth-scan-results.png) | Bluetooth scanning and device selection |

Recreate the PNGs from the project root:

```sh
./gradlew -I scripts/interface-export/render.gradle :shared:renderFeatureInterfaces
```

Use JDK 17 and the project's configured Android SDK. The exporter is separate from the app's Android/iOS source sets.
