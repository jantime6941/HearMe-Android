package com.hearme.app;

import android.content.Context;
import android.content.SharedPreferences;

final class LegalNotice {
    static final int VERSION = 4;
    static final String PREF = "voxsila_terms";
    static final String MIC = "mic_disclosure_v3", PLAYBACK = "playback_disclosure_v3";
    static final String GOOGLE_TRANSLATION_URL = "https://cloud.google.com/translate";
    private LegalNotice() {}
    static SharedPreferences prefs(Context c) { return c.getSharedPreferences(PREF, Context.MODE_PRIVATE); }
    static boolean accepted(Context c) { return prefs(c).getInt("accepted_version", 0) == VERSION; }
    static boolean audioAllowed(Context c, boolean playback) {
        return accepted(c) && prefs(c).getBoolean(playback ? PLAYBACK : MIC, false);
    }
    static boolean allowAudio(Context c, boolean playback) {
        return accepted(c) && prefs(c).edit().putBoolean(playback ? PLAYBACK : MIC, true).commit();
    }
    static void revokeAudio(Context c) {
        prefs(c).edit().remove(MIC).remove(PLAYBACK).remove("mic_disclosure_v2").remove("playback_disclosure_v2").apply();
    }
    static String terms(boolean th) {
        return (th ? "1. วัตถุประสงค์และข้อจำกัด\nVoxSila เป็นเครื่องมือช่วยอ่านเสียงและสื่อสาร ผลถอดเสียงและคำแปลอาจผิด ตกหล่น หรือล่าช้า โปรดตรวจสอบจากต้นฉบับ ไม่ใช้เป็นแหล่งข้อมูลเดียวในเหตุฉุกเฉิน การแพทย์ กฎหมาย การเงิน หรือเรื่องสำคัญ\n\n"
            + "2. การใช้โดยชอบ\nใช้กับเสียงที่คุณมีสิทธิ์เข้าถึงและประมวลผลตามกฎหมายเท่านั้น แจ้งผู้เกี่ยวข้องและขออนุญาตเมื่อจำเป็น ห้ามใช้เพื่อเฝ้าติดตาม แอบฟังโดยมิชอบ คุกคาม ละเมิดความเป็นส่วนตัว หรือนำข้อความส่วนบุคคลไปเผยแพร่โดยไม่มีสิทธิ์\n\n"
            + "3. ลิขสิทธิ์\nการมีสิทธิ์รับชมไม่ได้หมายถึงมีสิทธิ์คัดลอก แปล เผยแพร่ หรือขายเนื้อหานั้นทุกกรณี ใช้เพื่ออ่านหรือสื่อสารโดยชอบตามกฎหมายและเงื่อนไขของแหล่งเนื้อหา ห้ามหลบเลี่ยงมาตรการป้องกันหรือเผยแพร่ซับที่ไม่มีสิทธิ์ VoxSila ไม่ใช่ผู้ให้บริการ YouTube หรือแพลตฟอร์มสื่ออื่น\n\n"
            + "4. การรับเสียง\nคุณเลือกแหล่งเสียงและกดเริ่มเอง แอปขอสิทธิ์แยกต่างหาก สามารถหยุดและถอนความยินยอมรับเสียงผ่านปุ่ม i (ข้อมูล) ได้ การยอมรับเงื่อนไขไม่ใช่ความยินยอมแทนบุคคลอื่น\n\n"
            + "5. สมาชิก\nฉบับทดสอบนี้ไม่มีการเรียกเก็บเงิน แผนที่เสนอสำหรับตลาดทั่วโลกคือทดลองฟรี 7 วันสำหรับผู้มีสิทธิ์ แล้วต่ออายุอัตโนมัติทุก 6 เดือนเมื่อเปิดระบบจริงและผู้ใช้ยืนยันซื้อ ราคาฐานประเทศไทย 199 บาท ราคาจริง สกุลเงิน ภาษี และความพร้อมให้บริการขึ้นอยู่กับประเทศหรือภูมิภาคของบัญชี Google Play ราคา เงื่อนไขการทดลอง และวิธียกเลิกต้องแสดงก่อนซื้อ ไม่ตัดสิทธิ์คืนเงินหรือสิทธิตามกฎหมาย\n\n"
            + "6. สิทธิผู้ใช้\nไม่มีข้อความใดในข้อตกลงนี้ตัดสิทธิ์หรือความรับผิดที่กฎหมายไม่อนุญาตให้ยกเว้น หากไม่ยอมรับให้ออกจากแอป เมื่อแก้เงื่อนไขสาระสำคัญจะขอให้ยอมรับใหม่"
            : "1. Purpose and limitations\nVoxSila assists with reading speech and communication. Recognition and translation may be inaccurate, incomplete or delayed. Verify against the source; do not rely on it alone for emergencies, medical, legal, financial or other important decisions.\n\n"
            + "2. Lawful use\nUse only audio you are legally entitled to access and process. Inform others and obtain permission where required. Do not use for unlawful surveillance, covert listening, harassment, privacy violations or unauthorized disclosure of personal information.\n\n"
            + "3. Copyright\nPermission to view content does not always include permission to copy, translate, distribute or sell it. Use for lawful reading and communication in accordance with applicable law and source terms. Do not circumvent protections or distribute unauthorized captions. VoxSila is not affiliated with YouTube or other media platforms.\n\n"
            + "4. Audio controls\nYou choose the source and initiate capture. Separate permissions are required. You may stop and withdraw audio consent from the i (Information) menu. Accepting terms is not consent on behalf of other people.\n\n"
            + "5. Membership\nThis test build does not charge money. Proposed global plan: eligible users receive 7 days free, then automatic renewal every six months after billing is launched and the purchase is confirmed. Thailand reference price: THB 199. Actual price, currency, taxes and availability depend on the Google Play account country or region. Price, trial eligibility and cancellation terms must be shown before purchase. Statutory refund and consumer rights remain unaffected.\n\n"
            + "6. User rights\nNothing excludes rights or liability that cannot lawfully be excluded. Exit if you disagree. Material changes will require renewed acceptance.") + "\n\n" + translationNotice(th);
    }
    static String thirdPartyCredits(boolean th) {
        return th ? "VoxSila ใช้เทคโนโลยีจากผู้พัฒนาภายนอก สิทธิ์ในผลงานเดิมเป็นของเจ้าของสิทธิ์แต่ละราย\n\n"
            + "ฉบับทดสอบ: รายการนี้ยังไม่ครบทุกส่วน และไม่ใช่การรับรองสิทธิ์เชิงพาณิชย์\n\n"
            + "1. OpenAI Whisper — ถอดเสียงอังกฤษและหลายภาษา\nโค้ดและน้ำหนักโมเดลต้นฉบับ: MIT License, Copyright (c) 2022 OpenAI\nไฟล์แปลง ONNX และ tokenizer ยังอยู่ระหว่างตรวจสอบ\nhttps://github.com/openai/whisper\n\n"
            + "2. Sherpa-ONNX 2.0.4 — ระบบประมวลผล AI บนเครื่อง\nใบอนุญาตซอร์สโค้ด Apache 2.0; ยังต้องตรวจประกาศสิทธิ์ของไลบรารีเนทีฟและส่วนประกอบใน AAR\nhttps://github.com/k2-fsa/sherpa-onnx\n\n"
            + "3. Thai Zipformer (2024-06-20) — ถอดเสียงไทย\nผู้เผยแพร่ yfyeung / Icefall; หน้าโมเดลระบุ Apache 2.0 แต่ยังต้องตรวจสิทธิ์ชุดข้อมูล GigaSpeech2 และไฟล์ที่ใช้จริงก่อนจำหน่าย\nhttps://huggingface.co/yfyeung/icefall-asr-gigaspeech2-th-zipformer-2024-06-20\n\n"
            + "4. Silero VAD / GTCRN / Zipformer Audio Tagging — ตรวจเสียงพูด กรองเสียง และตรวจเพลง\nสิทธิ์ไฟล์โมเดลที่นำมาใช้จริงยังอยู่ระหว่างตรวจสอบ\nhttps://github.com/snakers4/silero-vad\nhttps://github.com/Xiaobin-Rong/gtcrn\nhttps://github.com/k2-fsa/sherpa-onnx\n\n"
            + "5. Google ML Kit Translation 17.0.3 — แปลภาษา\nใช้ตามข้อกำหนดของ Google; ไม่ใช่ใบอนุญาตโอเพนซอร์สของโมเดล\nhttps://developers.google.com/ml-kit/language/translation/translation-terms\n\n"
            + "6. Apache Commons Compress 1.27.1 — จัดการไฟล์โมเดล\nApache License 2.0; Copyright 2002-2024 The Apache Software Foundation\nhttps://commons.apache.org/proper/commons-compress/\n\n"
            + "7. Android Speech Recognition — บริการถอดเสียงไมโครโฟนของเครื่อง\nผู้ให้บริการขึ้นกับอุปกรณ์และการตั้งค่า\n\n"
            + "กดใบอนุญาตฉบับเต็มเพื่ออ่านข้อความต้นฉบับที่รวบรวมไว้แล้ว (บางส่วน) โดยไม่ต้องต่ออินเทอร์เน็ต\n\n" + translationNotice(true)
            : "VoxSila uses third-party technology. Rights in original works remain with their respective owners.\n\n"
            + "Test build: this inventory is incomplete and does not constitute commercial-use clearance.\n\n"
            + "1. OpenAI Whisper — English and multilingual ASR\nOriginal code and weights: MIT License, Copyright (c) 2022 OpenAI. Converted ONNX assets and tokenizer remain under review.\nhttps://github.com/openai/whisper\n\n"
            + "2. Sherpa-ONNX 2.0.4 — on-device inference\nSource license: Apache 2.0. Native libraries and AAR component notices still require review.\nhttps://github.com/k2-fsa/sherpa-onnx\n\n"
            + "3. Thai Zipformer (2024-06-20) — Thai ASR\nPublisher yfyeung / Icefall; model card declares Apache 2.0. GigaSpeech2 training-data rights and exact files require review before sale.\nhttps://huggingface.co/yfyeung/icefall-asr-gigaspeech2-th-zipformer-2024-06-20\n\n"
            + "4. Silero VAD / GTCRN / Zipformer Audio Tagging — speech detection, enhancement and music detection\nExact model file rights remain under review.\nhttps://github.com/snakers4/silero-vad\nhttps://github.com/Xiaobin-Rong/gtcrn\nhttps://github.com/k2-fsa/sherpa-onnx\n\n"
            + "5. Google ML Kit Translation 17.0.3 — translation\nSubject to Google terms; not an open-source model license.\nhttps://developers.google.com/ml-kit/language/translation/translation-terms\n\n"
            + "6. Apache Commons Compress 1.27.1 — model file handling\nApache License 2.0; Copyright 2002-2024 The Apache Software Foundation\nhttps://commons.apache.org/proper/commons-compress/\n\n"
            + "7. Android Speech Recognition — device microphone recognition service\nProvider depends on device and settings.\n\n"
            + "Open Full license texts to read the collected original licenses (partial inventory) offline.\n\n" + translationNotice(false);
    }
    static String translationNotice(boolean th) {
        return (th ? "7. การแปลอัตโนมัติจาก Google\nVoxSila ใช้ Google ML Kit สำหรับแปลภาษา ไม่ใช่สำหรับถอดเสียงภายในทุกภาษา คำแปลอัตโนมัติอาจผิดพลาด Google ไม่รับประกันผลการแปลตามคำชี้แจงต้นฉบับด้านล่าง VoxSila ไม่ใช่ผลิตภัณฑ์ของ Google และคำชี้แจงนี้ไม่ตัดสิทธิ์ตามกฎหมายของผู้ใช้" : "7. Google-powered automatic translation\nVoxSila uses Google ML Kit for translation, not for all speech recognition. VoxSila is not affiliated with Google. This notice does not waive statutory consumer rights.") + "\n\n" + "THIS SERVICE MAY CONTAIN TRANSLATIONS POWERED BY GOOGLE. GOOGLE DISCLAIMS ALL WARRANTIES RELATED TO THE TRANSLATIONS, EXPRESS OR IMPLIED, INCLUDING ANY WARRANTIES OF ACCURACY, RELIABILITY, AND ANY IMPLIED WARRANTIES OF MERCHANTABILITY, FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT." + "\n\n" + GOOGLE_TRANSLATION_URL;
    }
    static String privacy(boolean th) {
        return th ? "นโยบายความเป็นส่วนตัวฉบับทดสอบ (23 ธันวาคม 2569) — ยังไม่ใช่ฉบับพร้อมเผยแพร่\n\n"
            + "ข้อมูลและวัตถุประสงค์: รับเสียงที่ผู้ใช้เลือก ข้อความที่ถอดหรือพิมพ์ ภาษาและการตั้งค่า เพื่อแสดงซับและแปลภาษา เก็บเวอร์ชันและเวลายอมรับเงื่อนไขกับการอนุญาตรับเสียงบนเครื่อง\n\n"
            + "การประมวลผล: เสียงภายในและไมค์สำรองถอดเสียงบนเครื่อง ไมโครโฟนปกติใช้บริการรู้จำเสียง Android ซึ่งอาจส่งเสียงไปยังผู้ให้บริการตามการตั้งค่าและนโยบายของบริการ การแปล Google ML Kit ทำบนเครื่อง แต่ Google อาจรับข้อมูลอุปกรณ์ แอป ประสิทธิภาพ และการวินิจฉัย รวมถึงการเชื่อมต่อเพื่อดาวน์โหลดโมเดล\n\n"
            + "การเก็บและเปิดเผย: โค้ดฉบับนี้ไม่ได้ตั้งใจบันทึกไฟล์เสียงหรือส่งซับไปเซิร์ฟเวอร์ VoxSila ไม่มีระบบบัญชีหรือเรียกเก็บเงินจริง ข้อความอยู่ในหน่วยความจำและอาจอยู่ในสถานะหน้าจอชั่วคราวของ Android การตั้งค่าและโมเดลอยู่บนเครื่อง ผู้ให้บริการภายนอกอาจมีระยะเวลาเก็บและที่ตั้งประมวลผลต่างกัน\n\n"
            + "การควบคุม: กดหยุดหรือสิ้นสุดจากการแจ้งเตือน ถอนการอนุญาตรับเสียงผ่านปุ่ม i (ข้อมูล) หรือเพิกถอนสิทธิ์ Android ได้ ล้างข้อมูลแอปผ่านการตั้งค่า Android เพื่อลบข้อมูลที่แอปเก็บบนเครื่อง การล้างเครื่องไม่ลบข้อมูลที่ผู้ให้บริการอื่นเก็บไว้\n\n"
            + "สิทธิและทางเลือก: ไม่จำเป็นต้องอนุญาตรับเสียงเพื่ออ่านคู่มือหรือเงื่อนไข แต่จะใช้ซับจากเสียงไม่ได้หากไม่อนุญาต การถอนสิทธิ์ไม่กระทบการประมวลผลที่ชอบด้วยกฎหมายก่อนถอน ตามกฎหมายที่ใช้บังคับ เจ้าของข้อมูลอาจมีสิทธิขอเข้าถึง แก้ไข ลบ จำกัด คัดค้าน โอนย้ายข้อมูล และร้องเรียนต่อหน่วยงานกำกับดูแล\n\nการแจ้งปัญหา: แอปสร้างรายงานจากข้อความที่ผู้ใช้กรอก เวอร์ชันแอปและ Android เพื่อแชร์ผ่านแอปที่ผู้ใช้เลือก ไม่แนบเสียง ซับ หรือบันทึกวินิจฉัยโดยอัตโนมัติ ไม่ควรใส่ข้อมูลส่วนบุคคลของผู้อื่น\n\nก่อนเผยแพร่ต้องระบุผู้ควบคุมข้อมูล ช่องทางติดต่อ ฐานกฎหมาย ระยะเวลาเก็บข้อมูล ผู้รับข้อมูล การโอนต่างประเทศ และวิธีใช้สิทธิ์ตามกฎหมาย พร้อมตรวจ SDK และเผยแพร่นโยบายผ่าน URL สาธารณะ\n\nGoogle Privacy: https://policies.google.com/privacy\nML Kit: https://developers.google.com/ml-kit/terms"
            : "Test privacy notice (23 December 2026) — not ready for public release.\n\n"
            + "Data and purpose: Selected audio, speech and typed text, languages and preferences are used to provide captions and translation. Terms acceptance version/time and audio permission choices are stored locally.\n\n"
            + "Processing: Playback audio and direct-mic fallback are recognized locally. Standard Android speech recognition may send audio to its provider according to service settings and policies. Google ML Kit translation runs on-device; Google may receive device, app, performance and diagnostic data, and connections are used for model downloads.\n\n"
            + "Storage and disclosure: This build is not designed to save audio files or upload transcripts to a VoxSila server. No account or actual billing is implemented. Text is in memory and may appear in temporary Android UI state. Preferences and models are stored locally. Third-party providers may have different retention periods and processing locations.\n\n"
            + "Controls: Stop capture in the app or from its notification. Withdraw audio permission from the i (Information) menu or revoke Android permissions. Clear app data in Android settings to remove local app data; this does not delete third-party records.\n\n"
            + "Rights and choices: Audio access is optional for reading help or terms but necessary for speech captions. Withdrawal does not affect prior lawful processing. Subject to applicable law, data subjects may request access, correction, deletion, restriction, objection, portability and complain to a supervisory authority.\n\nIssue reports: The app prepares the text you enter, app version and Android version for sharing through an app you select. It does not automatically attach audio, transcripts or diagnostic logs. Avoid including other people's personal data.\n\nBefore release, complete controller identity/contact, legal bases, retention, recipients, international transfers and rights request procedures, audit SDKs and publish a public policy URL.\n\nGoogle Privacy: https://policies.google.com/privacy\nML Kit: https://developers.google.com/ml-kit/terms";
    }
    static String audioDisclosure(boolean th, boolean playback) {
        if (playback) return th ? "VoxSila จะรับเสียงสื่อจากแอปที่ Android และแอปต้นทางอนุญาตเพื่อสร้างซับบนเครื่อง แม้สลับไปแอปอื่นขณะกำลังรับเสียง ไม่จับภาพหน้าจอเพื่อสร้างซับ ไม่หลบเลี่ยงข้อจำกัดของแอปต้นทาง กรุณาใช้เฉพาะเสียงที่คุณมีสิทธิ์ กดหยุดหรือสิ้นสุดจากการแจ้งเตือน และถอนการอนุญาตได้ผ่านปุ่ม i (ข้อมูล)"
            : "VoxSila captures permitted media playback audio for on-device captions, including while you switch apps during capture. It does not capture screen images to make captions or bypass source app restrictions. Only use audio you are entitled to process. Stop in the app or notification; withdraw permission from the i (Information) menu.";
        return th ? "VoxSila จะเข้าถึงไมโครโฟนเพื่อสร้างซับ รวมถึงขณะสลับแอปหากยังเปิดรับเสียง บริการรู้จำเสียง Android อาจส่งเสียงไปยังผู้ให้บริการเพื่อถอดเสียง ส่วนไมค์สำรองประมวลผลบนเครื่อง แจ้งผู้พูดและขออนุญาตเมื่อจำเป็น กดหยุดได้จากแอปหรือการแจ้งเตือน และถอนการอนุญาตได้ผ่านปุ่ม i (ข้อมูล)"
            : "VoxSila accesses the microphone for captions, including while you switch apps if capture remains active. Android speech recognition may send audio to its provider; the fallback microphone engine processes locally. Inform speakers and obtain permission where required. Stop in the app or notification; withdraw permission from the i (Information) menu.";
    }
}
