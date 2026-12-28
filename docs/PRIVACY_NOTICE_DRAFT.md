# VoxSila privacy notice — unpublished draft

DO NOT PUBLISH until the release gates in section 9 are resolved. Do not put personal identity/contact placeholders on the public store. No personal details have been inferred.

## ภาษาไทย

สถานะเอกสาร
ร่างนโยบายความเป็นส่วนตัวสำหรับ VoxSila ฉบับทดสอบ — 28 ธันวาคม 2569 ยังไม่ใช่นโยบายพร้อมเปิดขาย ผู้ควบคุมข้อมูลและช่องทางติดต่ออย่างเป็นทางการยังอยู่ระหว่างกำหนด

1. ข้อมูลและวัตถุประสงค์
เสียงไมโครโฟนหรือเสียงสื่อที่ผู้ใช้เลือก ข้อความที่ถอดหรือพิมพ์ คำแปล ภาษาและการตั้งค่า ใช้เพื่อให้บริการซับ การแปลและการสื่อสาร เก็บเวอร์ชันและเวลายอมรับข้อตกลง รวมถึงตัวเลือกอนุญาตรับเสียงบนเครื่องเพื่อจัดการการใช้งาน

2. เสียงและข้อความ
เสียงภายในที่ Android และแอปต้นทางอนุญาต และไมค์สำรอง ประมวลผลถอดเสียงบนเครื่อง ไม่ได้ออกแบบให้ส่งไฟล์เสียงหรือซับไปเซิร์ฟเวอร์ VoxSila ไมโครโฟนปกติใช้บริการรู้จำเสียง Android ซึ่งอาจส่งเสียงไปประมวลผลที่ผู้ให้บริการตามอุปกรณ์และการตั้งค่า ไม่รับเสียงโดยไม่มีการเริ่มจากผู้ใช้ และอาจรับเสียงต่อเมื่อสลับแอปในขณะที่เปิดรับเสียง ไม่ได้ใช้ภาพหน้าจอเพื่อสร้างซับ

3. การแปลและผู้ให้บริการภายนอก
Google ML Kit Translation ประมวลผลข้อความบนเครื่อง ตามข้อมูลของ Google SDK อาจส่งข้อมูลรุ่นเครื่อง ระบบปฏิบัติการ เวอร์ชันแอป ตัวระบุการติดตั้ง การตั้งค่าภาษาต้นทางและปลายทาง ขนาดอินพุต/เอาต์พุต เหตุการณ์และข้อผิดพลาด ระยะเวลาประมวลผล และข้อมูลวินิจฉัย รวมถึง Firebase Remote Config และ Installations ต้องตรวจการทำงานของ SDK เวอร์ชันที่ใช้จริงก่อนเผยแพร่ การดาวน์โหลดโมเดลเสียงผ่าน HTTPS ไปยังผู้ให้บริการ เช่น Hugging Face และเครือข่ายส่งไฟล์ อาจเปิดเผย IP และข้อมูลการเชื่อมต่อตามปกติแก่ผู้ให้บริการ ไม่ได้แนบเสียงหรือข้อความไปกับคำขอดาวน์โหลด

4. การจัดเก็บและการลบ
เสียงและผลถอดเสียงอยู่ในหน่วยความจำระหว่างการประมวลผล ข้อความอาจยังแสดงหลังหยุดรับเสียง และอยู่ในสถานะหน้าจอชั่วคราวที่ Android ใช้กู้คืนหน้าจอ แอปไม่ได้ออกแบบฐานข้อมูลประวัติสนทนาถาวร การตั้งค่า สิทธิ์ และโมเดลอยู่บนเครื่องจนกว่าจะเปลี่ยน ลบ หรือล้างข้อมูลแอปตามประเภทข้อมูล ไม่รับประกันว่าการหยุดรับเสียงจะลบทุกข้อความทันที การล้างข้อมูลแอปผ่านการตั้งค่า Android จะลบข้อมูลแอปในเครื่องและอาจต้องดาวน์โหลดโมเดลใหม่ แต่ไม่ลบข้อมูลที่ผู้ให้บริการภายนอกได้รับไปแล้ว

5. ฐานกฎหมายและข้อมูลของผู้อื่น
การรับเสียงต้องได้รับอนุญาตแยกจากข้อตกลง การอนุญาตใช้ไมโครโฟนหรือเสียงภายในไม่ใช่ความยินยอมแทนบุคคลอื่น ผู้ใช้ควรแจ้งผู้พูดและมีสิทธิ์ประมวลผลเสียงก่อนใช้งาน เนื้อหาสนทนาอาจมีข้อมูลอ่อนไหว เช่น สุขภาพหรือความพิการ ต้องมีฐานกฎหมายและเงื่อนไขที่เหมาะสม ไม่ใช้เพื่อเฝ้าติดตามหรือเปิดเผยข้อมูลโดยมิชอบ ฐานสัญญาสำหรับบริการที่ร้องขอ ความยินยอมเมื่อกฎหมายกำหนด และประโยชน์โดยชอบสำหรับความปลอดภัยเป็นแนวทางที่ต้องประเมินตามกิจกรรมจริงก่อนเปิดขาย ไม่ใช่การอ้างฐานกฎหมายที่ยืนยันแล้ว

6. ความปลอดภัยและการส่งข้อมูลต่างประเทศ
แอปใช้สิทธิ์ Android และพื้นที่ไฟล์ส่วนตัว ปิดการสำรองข้อมูลแอปทั่วไปตาม manifest และดาวน์โหลดโมเดลผ่าน HTTPS พร้อมตรวจความถูกต้องของไฟล์ มาตรการเหล่านี้ไม่รับประกันความปลอดภัยสมบูรณ์ ผู้ให้บริการภายนอกอาจประมวลผลข้อมูลนอกประเทศ ระยะเวลาจัดเก็บ ประเทศปลายทาง บทบาทผู้ให้บริการและมาตรการโอนข้อมูลยังต้องตรวจสอบก่อนจำหน่าย

7. รายงานปัญหาและการชำระเงิน
เมื่อผู้ใช้กดแชร์รายงาน แอปจัดเตรียมข้อความที่กรอกเอง เวอร์ชันแอปและ Android ให้แชร์ผ่านแอปที่เลือก ไม่แนบเสียง ซับ หรือล็อกโดยอัตโนมัติ ผู้ใช้ควรหลีกเลี่ยงข้อมูลส่วนบุคคลที่ไม่จำเป็น ฉบับนี้ไม่มีระบบบัญชี VoxSila หรือเรียกเก็บเงิน สมาชิก 199 บาทต่อ 6 เดือนเป็นแผนทดสอบเท่านั้น ต้องปรับนโยบายเมื่อเปิดระบบชำระเงินจริง

8. การควบคุมและสิทธิ์ของเจ้าของข้อมูล
ไม่อนุญาตรับเสียงก็อ่านคู่มือและข้อตกลงได้ แต่ใช้ฟังก์ชันรับเสียงไม่ได้ กดหยุดหรือสิ้นสุดจากแอป/การแจ้งเตือน ถอนการอนุญาตผ่านเมนู i หรือสิทธิ์ Android ได้ ผู้ใช้สามารถขอเข้าถึง แก้ไข ลบ จำกัด คัดค้าน โอนย้าย ถอนความยินยอม และร้องเรียนต่อหน่วยงานกำกับดูแลตามเงื่อนไขกฎหมายที่ใช้บังคับ การถอนความยินยอมไม่กระทบการประมวลผลที่ชอบด้วยกฎหมายก่อนถอน

9. ก่อนเปิดขาย
ต้องระบุชื่อและที่อยู่ผู้ควบคุมข้อมูล ช่องทางติดต่อเพื่อใช้สิทธิ์ ระยะเวลาเก็บข้อมูลของผู้พัฒนาและผู้รับข้อมูล ฐานกฎหมาย การโอนข้อมูลต่างประเทศ เงื่อนไขสำหรับผู้เยาว์และข้อมูลอ่อนไหว และเผยแพร่นโยบายผ่าน URL สาธารณะ ตรวจ SDK และกรอก Data Safety ให้ตรงกับแอปจริงก่อนส่งตรวจ Google Play

ข้อมูลผู้ให้บริการ
Google Privacy: https://policies.google.com/privacy
ML Kit: https://developers.google.com/ml-kit/terms
ML Kit Data Disclosure: https://developers.google.com/ml-kit/android-data-disclosure
Hugging Face Privacy: https://huggingface.co/privacy
Android SpeechRecognizer: https://developer.android.com/reference/android/speech/SpeechRecognizer

## English

Document status
Draft privacy notice for the VoxSila test build — 28 December 2026. Not approved for commercial release. The controller identity and official privacy contact are not yet finalized.

1. Data and purposes
Selected microphone or media audio, recognized and typed text, translations, language choices and settings support captions, translation and communication. Terms acceptance version/time and audio permission choices are stored locally to manage use.

2. Audio and text
Permitted media playback audio and fallback microphone recognition are processed locally. The app is not designed to upload audio files or captions to a VoxSila server. Standard Android speech recognition may transmit audio to its provider depending on the device and settings. Capture is initiated by the user and may continue while switching apps during an active session. Screen images are not used to generate captions.

3. Translation and third parties
Google ML Kit Translation processes text on the device. Google documentation describes potential transmission of device/OS and app versions, installation identifiers, configured source and target languages, input/output sizes, events, error codes, performance and diagnostics, including Firebase Remote Config and Installations. The exact installed SDK version requires verification before release. HTTPS speech model downloads from providers such as Hugging Face and their delivery networks may expose IP addresses and ordinary connection metadata to those providers. Audio and transcripts are not attached to model download requests.

4. Storage and deletion
Audio and recognition results reside in memory during processing. Captions may remain visible after stopping, and text may be included in Android's temporary UI restoration state. No persistent conversation database is intended. Preferences, permissions and model files remain on the device until changed, removed or app data is cleared, as applicable. Stopping capture does not guarantee immediate deletion of all text. Clearing app data through Android settings removes local app data and may require downloading models again; it does not delete data already received by external providers.

5. Legal bases and other people
Audio permission is separate from accepting terms and does not constitute consent on behalf of others. Inform speakers and ensure lawful authority to process their audio. Conversations may contain sensitive information, such as health or disability data; applicable legal conditions must be satisfied. Do not use for unlawful surveillance or disclosure. Contract necessity for requested services, consent where required and legitimate interests for security are proposed bases that require assessment against actual activities before launch, not finalized legal determinations.

6. Security and international transfers
The app uses Android permissions and private app storage, disables ordinary app backup in its manifest and verifies HTTPS model downloads. These measures do not guarantee complete security. External providers may process data outside the user's country. Retention, destination countries, provider roles and transfer safeguards must be verified before release.

7. Issue reports and billing
When the user chooses to share a report, the app prepares user-entered text and app/Android versions for sharing through the selected app. It does not automatically attach audio, captions or logs. Avoid unnecessary personal data. This build has no VoxSila account or real billing. THB 199 per six months is a proposed test plan; update this notice before enabling payment.

8. Controls and rights
Without granting audio access, users can read help and terms but cannot use speech capture. Stop or end capture in the app or notification, withdraw audio permission in the i menu, or revoke Android permission. Subject to applicable law, users may request access, correction, deletion, restriction, objection, portability, withdrawal of consent and complain to a supervisory authority. Withdrawal does not affect prior lawful processing.

9. Before commercial release
Finalize controller identity/address and privacy rights contact, developer and recipient retention periods, legal bases, international transfer safeguards, rules for minors and sensitive data, and publish an accessible public policy URL. Audit SDKs and complete accurate Google Play Data safety disclosures before submission.

Provider references
Google Privacy: https://policies.google.com/privacy
ML Kit: https://developers.google.com/ml-kit/terms
ML Kit Data Disclosure: https://developers.google.com/ml-kit/android-data-disclosure
Hugging Face Privacy: https://huggingface.co/privacy
Android SpeechRecognizer: https://developer.android.com/reference/android/speech/SpeechRecognizer

## Internal release review (not part of the public notice)

- Confirm legal controller identity, business correspondence address and privacy contact.
- Verify exact installed ML Kit 17.0.3 and transitive Firebase/Google SDKs, merged manifest, on-device network behavior, speech recognition provider, issue-report channel, third-party retention and transfer terms. Current public SDK disclosure describes latest versions only.
- Map PDPA sections 19, 23, 24, 26, 28/29, 30–37; confirm jurisdiction-specific rules, minors, sensitive speech, security, deletion and incident handling. Do not equate Android permissions with all required legal consent.
- Use an active public HTTPS non-editable web page, not a PDF; link it from app and store. Draft not published; no URL claimed.
- Google Play: https://support.google.com/googleplay/android-developer/answer/10144311 and https://support.google.com/googleplay/android-developer/answer/10787469
- No account or paid billing yet. Reassess after billing integration. Preserve original test terms version; this revision clarifies current behavior without changing data collection.
