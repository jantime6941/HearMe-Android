# Legal 05 — private Thai model lab and privacy verification

Status: private development only; no production model replacement, no approval, no billing changes, no publication of owner information. Branch does not trigger the existing Step 145 push build.

## Model trial
tools/lomasub_private_lab.py provides an explicit prepare step for a reviewed full Hugging Face commit SHA (not main), publisher hash/blob checks, a local hash manifest and an offline decode benchmark. It records model loading time, decode time, real-time factor and character error rate against optional matching UTF-8 .txt references. It does not output transcripts, filenames or upload audio. Download to a directory outside the repository; do not commit weights, recordings or reports. Install a reviewed compatible sherpa-onnx Python version and numpy in an isolated environment. Run self-test before prepare. No automatic download, no cloud job, and no test result claimed. Exact revision, ONNX metadata and Android AAR 2.0.4 compatibility remain unverified. Desktop results are preliminary.

Sources: https://huggingface.co/lomasub/lomasub-open-onnx ; https://huggingface.co/lomasub/lomasub-open ; https://github.com/k2-fsa/sherpa-onnx/blob/master/sherpa-onnx/python/sherpa_onnx/offline_recognizer.py

Device gate: use consented or self-created short Thai clips (quiet, news-like speech, music background, names/numbers and silence). Compare identical inputs and settings against Zipformer; check missed phrases, hallucination, delay, memory, thermal impact and switching language. Test Android 11 before changing default. Do not assert English or CJK support for Lomasub custom Thai tokenizer. Keep English and multilingual Whisper independent. A commercial release still requires the rights gates in AI_RIGHTS_ACTIONS.md.

## Privacy review — before publication
Google Play requires a public accessible non-editable privacy policy URL, in-app link, named app/developer and privacy contact. Sources:
https://support.google.com/googleplay/android-developer/answer/10144311
https://support.google.com/googleplay/android-developer/answer/10787469
https://developers.google.com/ml-kit/android-data-disclosure
https://developers.google.com/ml-kit/terms

Google's current SDK disclosure describes the latest SDK, not proof for the installed 17.0.3. Existing PRIVACY_NOTICE_DRAFT.md remains unpublished. Do not insert private owner identity or address in repository. Final controller contact and required disclosures must be agreed before public deployment.

Verification checklist (all pending unless separately evidenced):
- Playback capture and offline microphone: verify no audio/text network requests after model provisioning, using a controlled test device. Airplane-mode success alone does not prove no telemetry when online.
- Standard Android SpeechRecognizer: document actual provider on supported devices and possible remote processing. Do not describe all speech as offline.
- ML Kit: resolve release runtime dependency graph, inspect current and version-specific SDK notices, identify collection/sharing, purpose, retention and transfer; verify with test traffic where possible.
- Model download: verify destinations, HTTPS and hashes, metadata handling and retention from providers. Do not claim the host receives no IP addresses.
- App storage: test stop, restart, rotation, app data clearing, notification termination and backup settings. Record persistence accurately.
- Support: verify user-initiated shares, recipient and actual retention process; agree data rights contact and deletion workflow without publishing residential address without authorization.
- Subscription: update disclosures only when real billing and entitlement architecture exist; include purchase identifiers, verification, retention and third-party handling as applicable.
- Finalize legal bases, children/sensitive data, international transfer safeguards and controller details with appropriate legal review. Align privacy page, in-app policy and Data Safety form with final tested release.

## Release hold
No final PDPA certification. No public policy URL published. No production APK or AAB created here. No paid services activated. Do not submit to Play until rights, privacy, billing and device gates pass.
