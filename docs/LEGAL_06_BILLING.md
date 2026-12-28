# Legal 06 — Play Billing catalog test
Status: development only. No checkout, real trial, payment, purchase-token processing, access gating or external account activation.

BillingPreviewActivity.java adds a user-initiated read-only query to Google Play, matching proposed product voxsila_premium and base plan six-month-auto. The UI displays the localized pricing phases returned by Play, not assumed trial eligibility. The normal app and original membership preview remain usable. Entry: MainActivity.showInfoMenu (around line 967). The dependency is com.android.billingclient:billing:8.3.0; Play's published support deadline for v8 new apps and updates is 2027-08-31; recheck before release. No purchases are launched or acknowledged in this stage. Do not interpret an empty result as proof that a user is ineligible.

## Owner-side configuration (not performed)
- Complete Play Console registration when ready. Create app com.voxsila.app, payments profile if required, signed AAB and test track.
- Create subscription voxsila_premium and auto-renewing base plan six-month-auto, six-month period, proposed THB 199 for Thailand; other market prices and taxes as configured.
- Configure eligible seven-day introductory trial. Do not promise universal eligibility.
- Add license tester account, install authorized test build and verify product query. Test only with Play test instruments; ordinary test-track purchases may charge real money.
- Choose verified entitlement architecture; secure backend preferred. Never include Play API credentials in APK or repo. Verify package, product, purchase token, subscription state and expiry; handle renewals, pending, cancellations, grace, hold, revocations and restore. Acknowledge verified purchases only after fulfillment, within Google deadline. Design offline entitlement behavior before limiting access.
- Only after backend, privacy, product and tests are ready implement checkout, manage/cancel link, and entitlement enforcement.

## Privacy delta for this branch
The explicit catalog query contacts Google Play, which processes account/region and offer eligibility in its service. This activity does not store purchase tokens, send captions or audio, or create a VoxSila account. Billing SDK manifest/dependencies, actual network behavior and updated policy/Data Safety must be reviewed before release. No new owner personal data stored here.

Official guidance:
https://developer.android.com/google/play/billing/integrate
https://developer.android.com/google/play/billing/test
https://developer.android.com/google/play/billing/security
https://developer.android.com/google/play/billing/deprecation-faq
https://developer.android.com/google/play/billing/lifecycle/subscriptions

Do not merge into a commercial release until all Legal 04/05 rights and privacy gates pass.
