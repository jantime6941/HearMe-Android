# VoxSila — consolidated launch preparation / ชุดเตรียมเปิดขาย
28 December 2026 | Draft, not legal approval. Base: Step 145 (1.0.2-beta).
No store submission, public website deployment, real billing, model replacement, or external correspondence is authorized by this document.

## 1. One-time owner information (keep actual personal information out of public source control)
- Legal controller / seller name: [owner to confirm; individual or registered business]
- Valid correspondence address: [owner to confirm]
- Dedicated support/privacy email: [owner to create and confirm]
- Google Play developer display name: [owner to confirm; distinguish from legal identity]
- Initial markets and target age group: [owner to confirm]. Proposed global launch is not legal clearance for every country; consider a staged rollout after local review.
- Public privacy URL: [not yet deployed; insert only verified working URL].
No fabricated names, addresses, emails or registration numbers. No identity documents, bank details or passwords in GitHub.

## 2. Existing app work
- Step 143: Thai base price THB 199 / six months, seven-day trial proposal for eligible purchasers, billing button disabled.
- Step 144: AI credits and partial original upstream licenses bundled in app.
- Step 145: bilingual draft privacy notice, existing separate audio disclosure and withdrawal controls.
- Existing playback audio permissions respect source-app capture restrictions. No Accessibility service, call capture, account system or live purchase flow established.
- See PRIVACY_NOTICE_DRAFT.md and THIRD_PARTY_LICENSE_REVIEW.md. The app is a test build; no claims of 100% accuracy or zero external data transfers.

## 3. Privacy / PDPA — pre-launch gates
Complete actual controller identity/address/contact, recipients, data categories and purposes, legal bases (including sensitive data and third-party speech), retention, rights handling, international transfer safeguards and age-related rules. Evaluate whether DPO or representative duties apply. PDPA section 23 requires notice before or at collection; permission dialogs are not substitutes for lawful processing of other people's data. Keep processing inventory; restrict access to support data; use unique support case IDs, collect minimum information, verify rights requests proportionately, document response deadlines and deletion, and prepare incident assessment/notification process. Confirm deadlines and exceptions with Thai counsel. No invented retention period: set and implement one per record category with legal review.
Sources: https://mdes.go.th/law/detail/3577-Personal-Data-Protection-Act-B-E2562-2019- ; https://support.google.com/googleplay/android-developer/answer/10144311
Draft website file is a local review preview only. Publish final policy as active, public, non-editable HTTPS HTML accessible without login; link in app and Play listing. Never publish draft placeholders.

## 4. Data safety worksheet — provisional, do not submit until verified
Google Play generally defines collection as transmission off-device, including qualifying SDK transmissions. Local-only processing is not automatically reportable collection. Distinguish collection, sharing, user-initiated transfers, service-provider exceptions, and ephemeral processing using the form definitions. Verify each SDK and actual release variant, not only the source manifest.
| Data category | Current evidence | Draft review decision |
|---|---|---|
| Audio / voice recordings | Playback and fallback local; Android SpeechRecognizer may use remote provider | Determine provider, actual transmission and applicable exception; do not answer No solely because playback is offline |
| Other user-generated content / messages | Local captions, typed text, Android temporary UI state; voluntary issue-report sharing | Review remote speech outputs and user-initiated sharing exception; no app-owned transcript server evidenced |
| Device or other IDs | ML Kit/Firebase installation identifiers may be transmitted | Verify SDK 17.0.3 and dependencies, collection/sharing/purposes |
| App activity / app interactions | ML Kit feature events and language configuration may be transmitted | Verify telemetry and purposes |
| App info and performance | Error codes, performance/diagnostic metrics possible | Verify crash logs/diagnostics classification |
| Location / network metadata | Model downloads may expose IP; no explicit location permission in source manifest | Review provider handling; IP does not by itself prove collection of location category |
| Personal info | No account; report text voluntarily provided | Assess actual support workflow after setup; avoid asking for unnecessary identifiers |
| Financial info / purchase history | No billing yet | Reassess actual Play Billing data and receipt processing before activation |
| Contacts, photos/video, SMS/call logs | Not requested in inspected source manifest | Check merged manifest/SDK behavior before declaring absence |
| Security/deletion | HTTPS model downloads, local data clearing; third-party deletion not controlled by app | Confirm all off-device flows use encryption in transit; do not claim universal deletion or encryption at rest |
ML Kit latest-version guidance is not proof about 17.0.3. Obtain release dependency graph, merged manifest, network observations and provider terms. Review form after billing, analytics or account changes. Sources: https://support.google.com/googleplay/android-developer/answer/10787469 ; https://developers.google.com/ml-kit/android-data-disclosure ; https://developers.google.com/ml-kit/terms

## 5. Google Play submission worksheet
Package com.voxsila.app; current source minSdk 29 / targetSdk 36; beta versionCode 3. Verify current Play target API, Android 16 KB native page-size support and signing/AAB requirements at submission; current APK is a debug test, not release AAB. Use secure release signing/Play App Signing; never commit keys. Verify developer account and payments profile. Declare ads status only after SDK audit, target audience, app access, content rating, privacy policy, Data safety and FGS.
- Microphone FGS: user starts live captions, service shows ongoing status, Stop ends capture; demonstrate actual UI and permission/withdrawal.
- Media projection FGS: user requests permitted media audio, OS capture approval and ongoing notification, Stop/end available; no claim to capture calls or bypass restrictions. Provide reviewer demonstration video with original or licensed sample audio and no personal speech.
- Overlay permission: explain floating captions over other apps; user explicitly enables. Check that no misleading overlay or interference occurs.
- Test clean install, upgrade without re-download of unchanged model packs, permission denial/revocation, offline, rotation, stop/restart, memory, translation attribution, low storage, and real device data flow.
- Personal accounts created after 13 November 2023: minimum 12 opted-in closed testers continuously for 14 days before production access application, where applicable; confirm actual account.
- Draft store description TH: “VoxSila ช่วยแสดงข้อความจากเสียงพูดและแปลภาษา มีซับลอยสำหรับเสียงสื่อที่อุปกรณ์และแอปต้นทางอนุญาต ผล AI อาจคลาดเคลื่อนและบางฟังก์ชันต้องดาวน์โหลดโมเดลก่อนใช้งาน การแปลใช้ Google ML Kit.” EN: “VoxSila assists with speech captions and translation, including floating captions for permitted media audio. AI results may be inaccurate; some features require model downloads. Translation uses Google ML Kit.” Verify all claims against final build.
Sources: https://support.google.com/googleplay/android-developer/answer/9859455 ; https://support.google.com/googleplay/android-developer/answer/16559646 ; https://support.google.com/googleplay/android-developer/answer/14151465

## 6. Subscription and consumer protection
Proposed product ID voxsila_premium; proposed base-plan ID six-month-auto; price THB 199 / 6 months; offer eligible 7-day trial, automatic renewal. These IDs are suggestions, not created products. Verify supported Play billing library/API version before coding. Display actual localized price and billing period returned by Play, eligibility, first charge, renewal, cancellation and refund rights before purchase; do not hardcode the Thai price for other regions. Add manage/cancel link in settings when real billing is available. Verify purchases and acknowledge, restore entitlement on reinstall/device change, handle pending, grace, hold, expiry, revocation and refunds; choose secure verification architecture and revise privacy notice for its data flows. Test license testers / sandbox before charging. No real billing activated. Avoid claims that a trial is universal or cancellation necessarily refunds current period. Preserve statutory rights.
Sources: https://support.google.com/googleplay/android-developer/answer/9900533 ; https://support.google.com/googleplay/android-developer/answer/140504

## 7. Copyright and trademark
Copyright protection of qualifying original human-created work in Thailand arises without registration. DIP notification is evidence, not ownership determination. Prepare legal owner confirmation, source history/commit hashes, dated screenshots, description of human contributions, original artwork proof and third-party attribution inventory; identify AI-assisted content and do not claim third-party code/models or unsupported authorship. Applicant reviews and signs; submit only relevant material securely, not secrets or full third-party weights. Filing not performed.
Trademark: search exact and similar VoxSila / Vox Sila / phonetic Thai variants and similar logo for relevant goods/services, including candidate Nice class 9 (downloadable software), and consider class 42 only if actual services justify it; verify classification with DIP. Search official Thai database and WIPO Global Brand Database for intended markets. Search results are not clearance; examiner decides, no guarantee of registration. No trademark application submitted. Use no registered mark symbol until valid registration.
Official portals: https://www.ipthailand.go.th/ ; https://tm-imagesearch.ipthailand.go.th/ ; https://branddb.wipo.int/

## 8. AI rights — unresolved stop gate
See THIRD_PARTY_LICENSE_REVIEW.md. Thai Zipformer training corpus issue remains unresolved; model card license alone does not establish all third-party rights. Obtain qualified legal assessment or replace with verified model. Lomasub candidate is not installed or cleared. Verify converted Whisper artifacts, tokenizer, all bundled ONNX/filter/tagger assets and exact native libraries and dependency notices. Do not ship unresolved model via optional download as workaround. Keep license text, source provenance, exact revision, SHA256, applicable notices and evidence. Draft permission inquiry (not sent):
Subject: Commercial-use and distribution clarification for Thai speech recognition model
Hello, I am developing VoxSila, an Android accessibility captioning app. We are considering a paid subscription with on-device recognition and optional model downloads. Could you confirm whether the exact published checkpoint and tokenizer may be commercially used and redistributed worldwide, including via user downloads, and identify any training-data or third-party restrictions, required attribution/NOTICE, and permitted converted artifacts? Please indicate the applicable license/version and any rights you cannot grant. Thank you.
Ask separately for each precise candidate with its model URL and intended use; do not represent a reply as a blanket license for underlying rights.

## 9. Tax and accounting (Thailand)
Keep transaction exports by date/country/currency, gross purchase, taxes collected by platform, fees, refunds, net payout, exchange rates and actual expenses, with bank reconciliation. Thai individual/business income tax obligations depend on seller structure and income classification; platform payout is not necessarily taxable profit. General VAT registration threshold for taxable supplies is THB 1.8m annual turnover, subject to applicable rules/exemptions and cross-border supply treatment. Ask Thai accountant about platform's merchant role, withholding, VAT base/timing, foreign tax credits, disability-related allowances if eligible, business registration and required filings; never assume zero tax or compute from net payout alone. No tax return filed. Source: https://www.rd.go.th/7060.html
Suggested spreadsheet headers: Date, order reference, country, currency, gross, platform tax, platform fee, refunds, net payout, exchange rate, THB equivalent, expense category, receipt reference.

## 10. Final release gate
STOP commercial release until controller/contact and public policy, SDK and data-flow audit, exact model rights, complete license notices, final market/age review, working validated billing, Play declarations, release signing/AAB and device/closed tests are complete. Copyright notification and trademark registration are separate choices, not in themselves prerequisites to all sales. No legal clearance or approval has been obtained. One combined app update can be prepared once the owner information and external dependencies are resolved; do not force repeated APK installation just for document preparation.
