# VoxSila — pre-release safety checklist (Step 120)
Updated 2026-12-23. Private development/testing only; not legal clearance or approval to publish. This branch preserves the test billing preview; it does not enable paid subscriptions.

## Release blockers (owner must resolve before public/commercial distribution)
- [ ] Identify the legal developer/data controller, public support contact, applicable address/contact requirements, effective date, purposes, legal bases, data recipients, international transfers, retention and data-subject request/complaint process. Do not invent these values.
- [ ] Complete a data-flow and network/SDK audit, including the actual installed Android speech recognition provider, ML Kit telemetry, dependency manifest and any future billing SDK. Verify logs, crash reports, Android state restoration and backup/deletion behavior on devices. Do not claim all audio stays offline.
- [ ] Publish a complete, accessible public privacy-policy URL and in-app policy in applicable languages. Complete Play Console Data safety, foreground-service declarations (microphone and mediaProjection), testing, content rating, and target audience requirements. Verify disclosure and denial/withdrawal flows and visible notification/stop controls on Android 10+ and recent OS versions.
- [ ] Review lawful personal use, copyright/accessibility exceptions, source platform terms, local recording laws, consumer rights and children's requirements for each intended market. Do not market as recording calls, downloading protected videos, or bypassing capture restrictions. Accessibility purpose is not a blanket commercial copyright exemption.
- [ ] Review and preserve license/NOTICE and redistribution requirements for every packaged dependency and model, including training/model provenance where relevant. The license of the runtime is not automatically the license of its weights. Pin exact revisions/checksums and retain evidence. Replace any component without adequate commercial and redistribution permission.
- [ ] Review name/logo trademark availability in target markets and rights to any artwork, fonts and icons. Do not imply endorsement by source platforms.
- [ ] Complete official Google Translate attribution badge placement, required disclaimer and help/store-description links per ML Kit translation guidelines. Current build contains interim text credit only.
- [ ] Implement verified Google Play Billing before charging: genuine eligible 7-day trial, local price and 6-month recurring period, auto-renewal, cancellation and refund information, purchase verification/restore, no charging without affirmative purchase. Review applicable tax, consumer and e-commerce obligations with Thai professionals.
- [ ] Have Thai counsel review the final terms/privacy policy and intended commercial use; assess other countries before making app available there (including GDPR where applicable). Terms cannot waive mandatory rights or all developer liability.

## Current third-party inventory to verify
- Sherpa-ONNX runtime v2.0.4: https://github.com/k2-fsa/sherpa-onnx
- Whisper Small and Base ONNX conversions: https://huggingface.co/csukuangfj/sherpa-onnx-whisper-small and https://huggingface.co/csukuangfj/sherpa-onnx-whisper-base ; upstream https://github.com/openai/whisper
- Thai Zipformer 2024-06-20: https://huggingface.co/yfyeung/icefall-asr-gigaspeech2-th-zipformer-2024-06-20 (publisher checkpoint card indicates Apache-2.0; verify exact distributed archive and notices)
- GTCRN simple speech enhancement: https://github.com/k2-fsa/sherpa-onnx/releases/tag/speech-enhancement-models
- Silero VAD: https://github.com/snakers4/silero-vad and exact ONNX distributed by Sherpa
- Audio tagging: sherpa-onnx-zipformer-small-audio-tagging-2024-04-15, https://github.com/k2-fsa/sherpa-onnx/releases/tag/audio-tagging-models
- ML Kit Translate 17.0.3: https://developers.google.com/ml-kit/terms ; https://developers.google.com/ml-kit/android-data-disclosure ; https://developers.google.com/ml-kit/language/translation/translation-terms ; https://docs.cloud.google.com/translate/attribution

## Acceptance smoke tests
1. Upgrade from Step 119: show new terms, separate privacy notice, and decline/exit path.
2. Accept terms: neither microphone nor playback permission is granted automatically. First use of each shows the respective disclosure before requesting system permission. Decline does not start capture.
3. Settings: reopen terms/privacy; withdraw while capture is active; verify capture and overlays stop, subsequent start asks again. OS permissions can be revoked separately.
4. Playback: approved MediaProjection; only media/game usage, no images captured by VoxSila and no bypass. Verify protected apps and voice-call usage are not targeted.
5. Verify screen state restoration, app data clearing, notifications, and no unexpected collection using actual devices. Verify audio performance separately; Step 120 does not tune recognition latency.
6. Billing preview: disabled purchase button and no charge or real trial.

Official references:
https://support.google.com/googleplay/android-developer/answer/10144311
https://support.google.com/googleplay/android-developer/answer/10787469
https://support.google.com/googleplay/android-developer/answer/9900533
https://support.google.com/googleplay/android-developer/answer/13392821
https://developer.android.com/media/platform/av-capture
