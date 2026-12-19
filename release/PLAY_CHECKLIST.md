# Step 97 — Google Play preparation (not a release)
## Implemented in this branch
- API 36 target and compile; minimum API 29 retained; version code 3, beta 1.0.2.
- Debug APK plus unsigned release AAB; no signing keys in GitHub.
- Archive/native ELF alignment diagnostics.
- Privacy draft, English/Thai listing draft below.
## Before closed test or publishing
- Build and test API 36 behavior, especially edge-to-edge layout, rotation, foreground capture, overlay permissions and stop/resume. Confirm Android 10+ compatibility.
- Measure compressed per-device download using bundletool/Play Console. If too large, redesign model delivery with Play Asset Delivery or verified on-demand downloads. Archive size alone does not determine compliance.
- Validate 16 KiB native ELF and ZIP alignment and actual device execution. Update or rebuild incompatible Sherpa libraries. See https://developer.android.com/guide/practices/page-sizes
- Check redistribution licenses and notices for exact Sherpa runtime, Whisper, Thai Zipformer, GTCRN, Silero and audio-tagging model weights, training data restrictions if applicable. No commercial clearance assumed. Pin versions/checksums and preserve notices.
- Review ML Kit attribution requirements and add required branding/credit in appropriate UI: https://developers.google.com/ml-kit/language/translation/translation-terms
- Finalize privacy policy with developer identity, public URL, contact and in-app access. Verify Android recognition provider and exact SDK data handling; complete Data safety accurately. Do not declare no collection without verification.
- Foreground service declarations for mediaProjection and microphone, descriptions and demo video. Confirm user-visible permission explanation and consent before capture. No restricted audio bypass.
- Create developer account; verify identity. Generate/upload signing key securely outside repo, enable Play App Signing. Never publish debug key/passwords.
- New personal accounts created after 2023-11-13: closed test with at least 12 opted-in testers for 14 continuous days, then apply for production access. https://support.google.com/googleplay/android-developer/answer/14151465
- Complete content rating, audience, store assets, support contact, accessibility testing.
- Resolve deferred auto language accuracy/latency and UI review before production.
- No actual Play upload in this branch.

## Draft store listing (Thai)
Name: VoxSila
Short: ซับจากเสียงพูด แปลภาษา และแสดงข้อความลอยบนหน้าจอ
Description: VoxSila ช่วยให้คุณอ่านเสียงพูดเป็นข้อความ เลือกภาษาซับและแหล่งเสียงได้ แสดงซับลอยบนแอปอื่นที่อนุญาตการจับเสียง ปรับขนาดตัวอักษรเพื่อการอ่านที่สะดวกขึ้น เหมาะสำหรับการสนทนา ข่าว และวิดีโอ ระบบตรวจภาษาอัตโนมัติยังอยู่ระหว่างทดสอบ ความแม่นยำขึ้นกับคุณภาพเสียงและอุปกรณ์ บางภาษาอาจต้องดาวน์โหลดโมเดลก่อนใช้ ไม่รองรับเสียงจากทุกแอปหรือการโทรทุกประเภท.

## Draft store listing (English)
Name: VoxSila
Short: Speech captions, translation and floating subtitles.
Description: Read spoken words as captions, select subtitle languages and audio sources, and display floating captions over apps that permit playback capture. Adjust text size for comfortable reading. Automatic language detection is experimental; accuracy varies with audio quality and device. Some translation models require an initial download. Not all apps or calls support capture.
