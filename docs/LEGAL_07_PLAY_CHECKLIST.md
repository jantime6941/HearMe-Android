# Legal 07 — Play submission and acceptance checklist
Development only; no production submission, purchase or published personal data. Inherits Legal 06 catalog-only billing. The first compile job (52287208289) failed at sdkmanager command not found, before Java compilation. Added android-actions/setup-android@v4 in commit 78a9cd4b7357a0aa7b9b8a2f4e7c515df368b7e4; check rerun result before claiming compile success.

## Owner actions, not performed
- [ ] Complete personal developer registration and identity/device verification as required by Console. Confirm legal identity, contact, merchant/payment profile privately.
- [ ] Review what developer identity/address/contact Google displays for monetized accounts. No publication of owner data via this branch.
- [ ] Create app with package com.voxsila.app and intended default language; proposed category Tools.
- [ ] Choose initial markets and intended age group after rights/privacy review; do not select children-directed or worldwide availability without assessment.
- [ ] Agree upload key custody and Play App Signing; no keystore/password in repo. Generate signed release AAB only after source gates pass. Current debug versionCode 3/versionName 1.0.2-beta, minSdk 29 targetSdk 36; check Console's latest API requirements and increment versionCode above all uploaded versions.
- [ ] Verify all native libraries support 16 KB pages; inspect actual AAB/APKs and test on 16 KB device. Do not assume compatibility based on targetSdk or Sherpa release name.
- [ ] Complete all Legal 04/05 model rights and PDPA gates, publish approved privacy policy, link in app, verify SDK/data flows and Data Safety declarations.
- [ ] Configure and test real subscription/entitlement/restore/cancel flow according to LEGAL_06_BILLING.md; no live sales until verified.
- [ ] Finalize store text in PLAY_STORE_LISTING.md; upload actual final screenshots, 512x512 icon and 1024x500 feature graphic; ensure artwork rights and accurate descriptions.
- [ ] Fill ads, app access, content rating, target audience, Data Safety, permissions and any other Console-required declarations from actual release evidence.
- [ ] For microphone and mediaProjection foreground services: reviewer demonstration of deliberate start, system authorization where applicable, persistent status and stop. Use self-created or permitted audio, no private content. Explain overlay permission and controls. No call capture or unauthorized source capture claims.
- [ ] Internal test: clean install, upgrade, permission denied, rotation, Stop/Start, caption accuracy, translation, low memory/storage, model hashes, offline behavior, external provider requests, payment lifecycle and restore.
- [ ] For applicable new personal accounts created after 2023-11-13, at least 12 opted-in closed testers for 14 continuous days, record genuine feedback and fixes, apply for production access. Testers need not buy a live subscription; use license testing with test instruments for billing.
- [ ] Production application and release review, rollout only after approval and final owner consent.

Official references:
https://support.google.com/googleplay/android-developer/answer/14151465
https://support.google.com/googleplay/android-developer/answer/9859152
https://support.google.com/googleplay/android-developer/answer/9866151
https://developer.android.com/guide/practices/page-sizes
https://developer.android.com/studio/publish/app-signing
https://support.google.com/googleplay/android-developer/answer/13392821
https://developer.android.com/google/play/billing/test

## Current release hold
No model clearance, no final privacy URL, no real billing, no completed device/closed tests and no signed production AAB. Store preparation is a draft, not approval or readiness for paid public distribution.
