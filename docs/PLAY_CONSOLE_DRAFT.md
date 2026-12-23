# VoxSila — draft Play Console preparation (not submitted)

## Owner inputs required
- Actual legal developer/data controller name and public privacy/support email.
- Applicable contact address and rights request procedure.
- Public privacy policy URL (not a private repo, not a PDF; accessible without sign-in).
- Intended release countries, target audience, final price and billing configuration.
- Verified third-party data flows, recipients, retention and applicable legal bases.

## Draft store description (Thai)
VoxSila ช่วยแสดงข้อความจากเสียงพูดและแปลระหว่างภาษาไทยกับภาษาอังกฤษ รองรับไมโครโฟนและเสียงสื่อภายในเครื่องที่ Android และแอปต้นทางอนุญาต พร้อมซับหน้าต่างลอยและช่องพิมพ์เพื่อช่วยสื่อสาร ผลถอดเสียงและคำแปลอาจคลาดเคลื่อน ไม่รองรับเนื้อหาที่ป้องกันการรับเสียงทุกประเภท และไม่ควรใช้เป็นแหล่งข้อมูลเดียวในเรื่องสำคัญ การแปลข้ามภาษาใช้ Google Translate ผ่าน ML Kit: https://cloud.google.com/translate

## Draft store description (English)
VoxSila helps you read speech captions and translate between Thai and English. Use the microphone or supported media playback audio, floating captions and typed messages. Recognition and translation may be inaccurate or delayed. Protected media may not support capture. Cross-language translation is powered by Google Translate via ML Kit: https://cloud.google.com/translate

## Data safety evidence to gather (not final answers)
| Area | Evidence needed |
|---|---|
| Audio and text | Playback and direct-mic local processing; verify Android recognition provider and transmission/retention. |
| ML Kit | Verify actual dependency version, device/app information, diagnostics, usage metrics and download behavior against SDK documentation and observed traffic. |
| Local state | Verify preference, temporary UI state, backup and app-data removal behavior. |
| Support | User-initiated sharing of typed report, app and Android version; verify no automatic logging/upload. |
| Security | Inspect merged manifest, dependency inventory and actual transport/security practices. |
| Billing | No real billing in current build; reassess data and subscription disclosure when implemented. |

## Before submitting
- Complete privacy notice and host public URL; review Google Play Data safety form and foreground service declarations.
- Complete official translation result badge and applicable trigger attribution, content rating, testing, audience and permissions review.
- Confirm licenses and notices for bundled runtime, model weights, assets and dependencies.
- Do not publish this draft as a final privacy policy. Do not assert that the app is fully compliant without evidence.

Official references: https://support.google.com/googleplay/android-developer/answer/10144311 ; https://support.google.com/googleplay/android-developer/answer/10787469 ; https://developers.google.com/ml-kit/android-data-disclosure ; https://developers.google.com/ml-kit/language/translation/translation-terms ; https://docs.cloud.google.com/translate/attribution
