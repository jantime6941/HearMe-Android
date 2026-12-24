# VoxSila — pre-release safety checklist (Step 120)
Updated 2026-12-23. Private development/testing only; not legal clearance or approval to publish. This branch preserves the test billing preview; it does not enable paid subscriptions.

## Release blockers (owner must resolve before public/commercial distribution)
- [ ] Identify the legal developer/data controller, public support contact, applicable address/contact requirements, effective date, purposes, legal bases, data recipients, international transfers, retention and data-subject request/complaint process. Do not invent these values.
- [ ] Complete a data-flow and network/SDK audit, including the actual installed Android speech recognition provider, ML Kit telemetry, dependency manifest and any future billing SDK. Verify logs, crash reports, Android state restoration and backup/deletion behavior on devices. Do not claim all audio stays offline.
- [ ] Publish a complete, accessible public privacy-policy URL and in-app policy in applicable languages. Complete Play Console Data safety, foreground-service declarations (microphone and mediaProjection), testing, content rating, and target audience requirements. Verify disclosure and denial/withdrawal flows and visible notification/stop controls on Android 10+ and recent OS versions.
- [ ] Review lawful personal use, copyright/accessibility exceptions, source platform terms, local recording laws, consumer rights and children's requirements for each intended market. Do not market as recording calls, downloading protected videos, or bypassing capture restrictions. Accessibility purpose is not a blanket commercial copyright exemption.
- [ ] Review and preserve license/NOTICE and redistribution requirements for every packaged dependency and model, including training/model provenance where relevant. The license of the runtime is not automatically the license of its weights. Pin exact revisions/checksums and retain evidence. Replace any component without adequate commercial and redistribution permission.
- [ ] Review name/logo trademark availability in target markets and rights to any artwork, fonts and icons. Do not imply endorsement by source platforms.
- [ ] Complete official Google Translate attribution badge placement, required disclaimer and help/store-description links per ML Kit translation guidelines. Step 125 adds the disclaimer and help link. Step 125.3 integrates the original full-color Google result badge in both interfaces; verify on-device visibility and action labeling before release. The store listing must also state that Google Translate powers translation and link to https://cloud.google.com/translate.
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
3. Information (i): reopen terms/privacy; withdraw while capture is active; verify capture and overlays stop, subsequent start asks again. OS permissions can be revoked separately.
4. Playback: approved MediaProjection; only media/game usage, no images captured by VoxSila and no bypass. Verify protected apps and voice-call usage are not targeted.
5. Verify screen state restoration, app data clearing, notifications, and no unexpected collection using actual devices. Verify audio performance separately; Step 120 does not tune recognition latency.
6. Billing preview: disabled purchase button and no charge or real trial.

Official references:
https://support.google.com/googleplay/android-developer/answer/10144311
https://support.google.com/googleplay/android-developer/answer/10787469
https://support.google.com/googleplay/android-developer/answer/9900533
https://support.google.com/googleplay/android-developer/answer/13392821
https://developer.android.com/media/platform/av-capture

## Step 125 — Thai/English pilot release gate
- Terms v4 includes Google translation disclaimer; separate audio disclosures require renewed consent after upgrade. Verify on a device.
- In-app privacy notice now explains optional audio access, rights and user-initiated report sharing. It is still a draft until controller identity, contact, lawful bases, retention and third-party handling are verified.
- Current speech/caption choices: Thai and English; other speech languages are disabled. No actual billing. Keep the public store listing limited to verified features.
- Step 125.3: official badge received from the developer's downloaded archive. Source file png/color-regular.png, SHA-256 1ce4cf9db4cd6c8ae6f6d49542264f5334f40ac79139d51c145a4e039d26323d. Integrated without editing the image in both main and floating UI. Verify visibility, contrast at all opacity settings, narrow-screen layout, language switching and retained translated results; verify translation-trigger labeling and final store description. Do not mark complete until verified.
- Play Console Data safety: determine collection/sharing based on actual SDK and device tests; do not declare no collection merely because on-device ASR is used. Inspect platform speech provider behavior and ML Kit metrics. No form has been submitted.
- PDPA: confirm applicable data-controller status, lawful bases, required notices, rights response process, overseas transfers, and security/breach procedures. See https://mdes.go.th/law/detail/3577-Personal-Data-Protection-Act-B-E2562-2019- and obtain qualified review.
- Keep initial distribution limited to jurisdictions for which legal and consumer compliance has been reviewed. Thai/English language support does not itself require worldwide availability.

- Step 125.4: floating overlay uses the original Google-provided `png/white-short@2x.png` (244 × 32; SHA-256 `82c2b7ad57de43de1d37cddf80bb74d8518a40b5609636839693f465c6570e5b`) in a separate compact bottom-left footer on black backing. Main-screen attribution unchanged. Verify legibility, caption layout, drag, translation switching and 0–100% opacity on device.

- Step 125.5: moved the same unmodified compact white badge from the footer back into the top-left drag strip at the user's request. No added footer row. Main-screen attribution unchanged; verify readability, drag, and visibility on device.
