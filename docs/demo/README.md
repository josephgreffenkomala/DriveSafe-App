# DriveSafe product demo

**[Watch the 57-second demo](DriveSafe-demo-57s.mp4)**

1920 × 1080, 30 fps, H.264 / AAC MP4. English synthetic narration, burned-in English captions, animated phone framing, tap indicators, and an original synthesized music bed. A separate [English subtitle file](DriveSafe-demo.en.srt) and [poster](poster.jpg) are included.

The screens are rendered directly from the current shared Compose UI at 2× density. The Indonesian interface is preserved. A desktop-only fixture supplies example telemetry, contacts, and emergency states; it never connects to hardware, sends SMS, or opens a phone call. Example phone numbers and locations are demo data.

| Time | Story |
| --- | --- |
| 0–4 s | Solo-rider problem and introduction |
| 4–10 s | Bluetooth pairing and vehicle setup |
| 10–16 s | Emergency contacts and device synchronization |
| 16–22 s | Live battery, cellular signal, GPS, detection and speed |
| 22–27 s | Three-second SOS hold and call confirmation |
| 27–34 s | Accident countdown |
| 34–38 s | Confirmed false-alarm cancellation |
| 38–46 s | Alternate outcome: uncancelled alert and incident details |
| 46–52 s | SIM balance, calibration and emergency testing |
| 52–57 s | Closing product message |

The video identifies simulated device data throughout. Emergency SMS is performed by the ESP32 device; the app displays the device's report and does not verify individual SMS receipt. The uncancelled-alert section is a separate outcome from the cancelled false alarm. Physical sensor detection and carrier delivery are not demonstrated by this video. The separate optional Wi-Fi sensor preview is not part of this BLE-focused story.

## Verification

Export checked on 30 October 2026: exactly 57.000 seconds, 1,710 video frames, 1920 × 1080 at 30 fps, H.264 video and AAC audio. Full audio/video decoding completed without errors. Exported frames were visually reviewed, and all narration and subtitle cues fit their scene boundaries. The desktop Compose capture task compiled and completed successfully.

## Rebuild

From the repository root, with JDK 17 and the existing Android SDK configured:

```sh
bash ./gradlew :shared:renderDemoScreens
cd scripts/demo-video
npm ci
node node_modules/ffmpeg-static/install.js
npm run render
```

The renderer also needs `uv` to run the `edge-tts` CLI. The first run needs network access to download dependencies and synthesize narration through Microsoft Edge's TTS service. The narration contains only the scripted public product description. Cached audio is reused on subsequent runs; delete `docs/demo/source/voice-*.mp3` after changing narration. Temporary working audio and dependencies are gitignored.

Edit `scripts/demo-video/render.cjs` to change copy, timing, narration, visual styling or music. Edit the desktop-only `DemoCapture.kt` to update the captured states. Mobile entrypoints and production transport behavior are unchanged.

For still previews only, run `node render.cjs --previews-only` from `scripts/demo-video`. The generated `source/storyboard.json` records scene timing, narration and subtitle cues. The preview JPGs are review aids; the MP4 is the deliverable.
