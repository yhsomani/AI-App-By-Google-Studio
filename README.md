# Birthday Autopilot (Android — Kotlin & Jetpack Compose)

Native Android rewrite of `yhsomani/AI-Birthday` built with **Kotlin**, **Jetpack Compose**, **Material Design 3**, **Firebase Auth (Google Sign-In via Credential Manager)**, **Cloud Firestore**, and **Firebase AI Logic (Gemini)**.

## Authoritative Documentation
- **Documentation Index (SSOT):** [`docs/README.md`](docs/README.md)
- **Complete Product & Technical Blueprint:** [`docs/NATIVE_ANDROID_BLUEPRINT.md`](docs/NATIVE_ANDROID_BLUEPRINT.md)
- **Latest Audit & Readiness Report:** [`docs/AUDIT_AND_READINESS_REPORT.md`](docs/AUDIT_AND_READINESS_REPORT.md)

## Features
- **Onboarding & Auth Gate**: Google Sign-In via Jetpack Credential Manager (`GetSignInWithGoogleOption`) followed by a 3-page walkthrough (with replay from Settings).
- **Today (Dashboard)**: Status hero, Action Needed queue, today's completed birthdays, upcoming 30-day list, leap-day repair banner, and quick actions.
- **People**: Search, relationship & month filters, detail bottom sheet, soft-delete with Undo, Add/Edit form with inline & leap-year validation, Android Contacts birthday import (`READ_CONTACTS`), RFC-4180 CSV import review with duplicate detection & formula-injection guards, and CSV export.
- **Calendar**: Monday-start month grid with timezone-aware day detail bottom sheet.
- **Activity (History)**: Drafts and delivery handoffs paired with explicit send status, clipboard copy, and Message Studio deep links.
- **Message Studio**: Manual editor with debounced autosave, tone/length chips, custom instructions, Gemini streaming generation (`gemini-4-hydrogen` with `gemini-3.5-flash-lite` failover via Firebase AI Logic + App Check) with Stop/cancel support, shorten/expand/translate/3-tone variations, WhatsApp/SMS/social/Share Sheet/Copy handoffs, and explicit *"Did you send it?"* confirmation bound to draft revision and SHA-256 body hash.
- **Settings & Account Controls**: Account & sign-out, Play-compliant type-`DELETE` account & cloud data purge, System/Light/Dark theme, reminders (`POST_NOTIFICATIONS`, 7d/2d/1d/0d cadences, daily time picker, quiet hours + defer/suppress toggle, exact alarm status refreshed on resume, reboot/timezone rescheduling, test notification), JSON v1 export, and onboarding replay.

## Automated Verification
- **Android Unit, Robolectric & Compose UI Tests:** `./gradlew :app:testDebugUnitTest`
- **Firestore Security Rules Tests:** `FIRESTORE_EMULATOR_HOST="127.0.0.1:8085" node --test firestore.test.js`

## Notes & Deferred Items
- **Play Billing**: Subscription verification is deferred in `BillingPlaceholder.kt` (`TODO: Integrate Play Billing Library`).
- **Auto-SMS**: Excluded from this Play-safe build (no `SEND_SMS` permission or product flavors); delivery always uses explicit user handoff and confirmation.
- **Firebase Config**: Uses the provisioned named Firestore database (`R.string.firestore_database_id`), zero-trust rules in `firestore.rules`, and App Check (`configureAppCheck`).
