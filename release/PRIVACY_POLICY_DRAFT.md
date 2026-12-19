# VoxSila — ร่างนโยบายความเป็นส่วนตัว / Privacy policy draft
**ยังไม่ใช่นโยบายฉบับเผยแพร่ / Not approved for publication.** ผู้พัฒนาต้องระบุชื่อผู้รับผิดชอบ ช่องทางติดต่อ และวันที่มีผล ตรวจสอบ SDK และพฤติกรรมจริงก่อนเผยแพร่

## ภาษาไทย
VoxSila เป็นแอปช่วยแสดงข้อความจากเสียงพูดและคำแปล ผู้ใช้เลือกเริ่มหรือหยุดการจับเสียงด้วยตนเอง แอปขอสิทธิ์ไมโครโฟนเพื่อถอดเสียงและสิทธิ์ MediaProjection เพื่อรับเสียงภายในที่ Android และแอปต้นทางอนุญาต ไม่ได้มีวัตถุประสงค์เพื่อบันทึกหน้าจอหรือหลีกเลี่ยงการป้องกันเนื้อหา สิทธิ์แสดงทับแอปอื่นใช้สำหรับซับลอย และการแจ้งเตือนใช้แจ้งสถานะบริการ

เสียงภายในถอดเสียงด้วยโมเดลบนเครื่อง ส่วนโหมดไมโครโฟนใช้บริการ SpeechRecognizer ของ Android ซึ่งอาจประมวลผลผ่านเครือข่ายตามผู้ให้บริการและการตั้งค่าเครื่อง ไม่ควรรับรองว่าไมโครโฟนทำงานออฟไลน์ทุกเครื่อง การแปลด้วย Google ML Kit ประมวลผลข้อความบนเครื่อง แต่อาจใช้อินเทอร์เน็ตเพื่อดาวน์โหลดโมเดล และ SDK อาจส่งข้อมูลการใช้งาน/การวินิจฉัยตามเอกสาร Google

โปรเจกต์ปัจจุบันไม่มีเซิร์ฟเวอร์ของ VoxSila สำหรับรับเสียงหรือข้อความ ไม่มีบัญชีผู้ใช้หรือ SDK โฆษณาที่ระบุในโปรเจกต์ ข้อความซับเก็บในหน่วยความจำของเซสชันและอาจอยู่ในสถานะหน้าจอที่ Android บันทึกชั่วคราว การตั้งค่าและโมเดลภาษาเก็บบนเครื่อง สามารถล้างข้อมูลแอปใน Settings ได้ ผู้ใช้ควรได้รับอนุญาตจากผู้เกี่ยวข้องก่อนถอดเสียงสนทนาส่วนตัว

ผู้ควบคุมข้อมูลและช่องทางติดต่อ: [ผู้พัฒนาระบุ] | วันที่มีผล: [ระบุ]
ต้องตรวจสอบการเก็บ/ส่งข้อมูลของ SDK จริง ระยะเก็บข้อมูล และสิทธิผู้ใช้ตามกฎหมายของตลาดเป้าหมายก่อนเผยแพร่

## English
VoxSila provides speech captions and translation. Capture is initiated and stopped by the user. Microphone permission enables speech recognition; MediaProjection enables permitted playback audio capture. Overlay permission enables floating captions; notifications indicate service activity. VoxSila does not intentionally record screen video or bypass content protection.

Internal audio recognition uses local models. Microphone recognition uses the Android SpeechRecognizer provider, which may process audio online depending on the device and provider. ML Kit translation processes input on-device, but language model downloads and SDK usage/diagnostic metrics may require network access.

The current project has no VoxSila server for audio or transcript uploads, account system, or identified advertising SDK. Captions are held in session memory and may appear in temporary Android saved UI state. Preferences and downloaded models remain on the device; users can clear app data in Android Settings. Obtain permission where required before transcribing other people's conversations.

Responsible developer/contact: [complete before publication]. Effective date: [complete]. Verify SDK data handling, retention and legal rights before release.

Google SDK privacy: https://developers.google.com/ml-kit/terms
Google SDK disclosure: https://developers.google.com/ml-kit/android-data-disclosure
