# VoxSila Step 95 device compatibility checklist

No physical-device coverage is claimed until the following tests pass on the target devices.
Minimum Android version: 10 (API 29). Test API 29, 30, 31/32, 33, 34, 35 and newer available devices. Include lower-memory and high-memory ARM phones from several manufacturers. Verify APK native ABI support before testing.

| Test | Expected |
|---|---|
| Install, launch, choose language | No crash; correct settings |
| Internal audio permission denied | Clear message; retry available |
| Grant capture, play permitted media | Format shown; speech captions appear |
| Stereo unavailable, mono available | Fallback; no invalid audio interpretation |
| Protected or capture-disabled app | No attempt to bypass restrictions |
| Pause/resume | Old results invalidated; no extra permission while projection remains valid |
| Rotate phone, resize font, drag overlay | Caption readable; capture continues |
| Thai manual and auto, English to Thai | Benchmark and correct language; inspect errors separately |
| 30-minute session, monitor RAM/heat | Record observed metrics, drops, errors and interruptions |
| Close overlay, stop service | No lingering capture or monitor |

Record device model, Android API, ABI, capture format, RAM peak, thermal status, and exact test result. Do not infer compatibility from APK compilation alone.
