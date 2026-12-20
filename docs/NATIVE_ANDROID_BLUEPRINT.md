# Birthday Autopilot — Complete Product & Technical Blueprint (Native Android)

**Single Source of Truth (SSOT)** for the native Android **Kotlin + Jetpack Compose** application (`com.aistudio.birthdayautopilot.krmxqv`).  
**Last Verified:** 2026-12-20

---

## 1. Product Vision, Strategy & Objectives (PRD / BRD)

- **Vision:** Help people remember meaningful birthdays calmly, draft authentic personalized greetings effortlessly, and keep full human control over every message sent.
- **Problem:** Generic reminders fire too late with nothing drafted, while fully automated bulk-wish tools feel robotic and violate user trust and platform SMS policies.
- **Positioning:** Play-safe, cloud-synced personal birthday & relationship assistant built with Google Sign-In, Cloud Firestore, Gemini via Firebase AI Logic, and explicit user-confirmed delivery handoff.
- **Target Personas:**
  1. **Busy Connector (Primary):** Tracks 25–150 friends/family across WhatsApp/SMS/social; wants 7d/2d/1d nudges and fast AI-assisted drafts tailored to known facts.
  2. **Thoughtful Family Organizer:** Tracks relatives across timezones and leap-day birthdays; prioritizes accuracy, privacy, and easy CSV/JSON backups.
  3. **Privacy-Conscious Professional:** Wants owner-isolated cloud sync, no third-party ad tracking, zero background SMS, and one-tap data export/deletion.
- **Business Goals & KPIs:**
  - Zero missed tracked birthdays when reminders are enabled.
  - Draft-to-confirmed-send completion rate without accidental/unconfirmed sends.
  - Safe Play Store compliance: zero restricted SMS permissions, complete in-app account deletion, App Check-attested AI access.

---

## 2. Software Requirements Specification (SRS) & Feature Catalogue

| ID | Module | Feature / Sub-Feature | Status | Key Code / Verification |
|---|---|---|---|---|
| F-01 | Auth | Google Sign-In via Jetpack Credential Manager (`GetSignInWithGoogleOption`), silent startup `GetGoogleIdOption`, no anonymous/email fallback | Implemented | `AuthManager.kt`, `AuthScreen.kt` |
| F-02 | Onboarding | 3-page walkthrough (Welcome, Add People, Reminder Cadence) with skip/next/replay | Implemented | `OnboardingScreen.kt`, `ComposeUiSmokeTest.kt` |
| F-03 | Today (Dashboard) | Status hero, leap-day repair banner, Action Needed (≤7d), Today completed, Upcoming (next 30d), Quick actions, FAB | Implemented | `DashboardScreen.kt`, `ComposeUiSmokeTest.kt` |
| F-04 | People | Search (name/relationship/fact), relationship & month filters, detail sheet, soft-delete + Undo snackbar | Implemented | `PeopleScreen.kt`, `ComposeUiSmokeTest.kt` |
| F-05 | Person Form | Create/edit with inline validation, Feb 29 non-leap year guard + Feb 28/Mar 1 resolution, facts chips, notes, tone/channel/language/timezone, discard guard | Implemented | `PersonFormScreen.kt`, `PersonInputValidatorTest.kt` |
| F-06 | Contacts Import | Runtime `READ_CONTACTS` flow, birthday parsing, phone/email lookup, duplicate detection, review sheet | Implemented | `DeviceContactsReader.kt`, `PeopleScreen.kt` |
| F-07 | CSV Import/Export | RFC-4180 parser, formula-injection guard (incl. malformed phone cells), 1MB/1000-row limits, duplicate detection, Feb 29 repair flag, FileProvider share | Implemented | `ContactCsvService.kt`, `ContactCsvServiceTest.kt` |
| F-08 | Calendar | Monday-start month grid, dot markers, timezone-aware day sheet, direct Message Studio launch | Implemented | `CalendarScreen.kt`, `BirthdayEngineTest.kt` |
| F-09 | Activity (History) | Drafts paired with latest delivery handoff outcome, timestamp, provider badge, clipboard copy, Studio deep link | Implemented | `HistoryScreen.kt` |
| F-10 | Message Studio | Debounced autosave, tone/length chips, custom instructions, Gemini streaming (`gemini-4-hydrogen` → `gemini-3.5-flash-lite` failover), Stop/cancel button, Shorten/Expand/Translate/3-tone variations | Implemented | `MessageStudioScreen.kt`, `FirebaseAiService.kt`, `AiPromptBuilderAndHandoffTest.kt` |
| F-11 | Delivery Handoff | WhatsApp (`wa.me`), SMS (`smsto:`), Share Sheet, Clipboard, Instagram/Snapchat/LinkedIn copy+launch, explicit *"Did you send it?"* confirmation bound to `draftId`, `draftRevision`, and SHA-256 `bodyHash` | Implemented | `MessageStudioScreen.kt`, `WhatsAppHandoffBuilder.kt`, `firestore.rules` |
| F-12 | Reminders | `POST_NOTIFICATIONS` runtime prompt, 7d/2d/1d/0d toggles, daily time picker (`TimePickerDialog`), quiet hours window + defer vs suppress toggle, exact alarm status refreshed on resume, test notification | Implemented | `ReminderAlarmScheduler.kt`, `SettingsScreen.kt`, `ReminderAlarmSchedulerTest.kt` |
| F-13 | Boot Reschedule | Persisted reminder cache (`MODE_PRIVATE` prefs) + `BOOT_COMPLETED` / `TIMEZONE_CHANGED` / `TIME_SET` automatic rescheduling + clean `cancelAll()` on sign-out/disable | Implemented | `BootRescheduleReceiver.kt`, `ReminderAlarmSchedulerTest.kt` |
| F-14 | Settings & Theme | System/Light/Dark DataStore theme preference, JSON v1 export, onboarding replay, sign-out | Implemented | `SettingsScreen.kt`, `PreferencesStore.kt`, `DataExportBuilderTest.kt` |
| F-15 | Account Deletion | Play-compliant type-`DELETE` confirmation dialog, chunked batch purge (≤400 ops/batch) of all user subcollections + root doc, DataStore clear, alarm cache clear, Firebase Auth deletion w/ recent-login handling | Implemented | `BirthdayRepository.kt`, `AuthManager.kt`, `SettingsScreen.kt` |
| F-16 | Subscription / Billing | Google Play Billing library receipt verification (`BillingPlaceholder.kt`) | Deferred (`TODO`) | Preview access banner shown honestly; no dead purchase button |
| F-17 | Auto-SMS (`SEND_SMS`) | Background automatic SMS sending | Intentionally Excluded | Play-safe build rule; manual handoff only |

---

## 3. Non-Functional Requirements (NFRs)

- **Security:** Zero-trust owner-scoped Firestore rules (`isOwner(uid)` + schema/type/range/regex checks + terminal lock on confirmed handoffs), App Check (`DebugAppCheckProviderFactory` / `RecaptchaAppCheckProviderFactory`), prompt delimiter escaping, CSV formula injection protection, zero hardcoded API keys.
- **Reliability:** Atomic Firestore transactions on `saveSettings`, `upsertBirthday`, and `saveDraft`; monotonic draft revision protection; coroutine cancellation preservation (`CancellationException`); AI streaming split timeouts (25s primary / 35s fallback) with failover.
- **Performance:** `key(uid)` ViewModel scoping, `WhileSubscribed(5000L)` flow lifecycle, pure Flow transformation (reminder side effects decoupled into `LaunchedEffect`), chunked batch deletions, soonest-40 alarm prioritization.
- **Accessibility & Adaptivity:** `enableEdgeToEdge()`, `safeDrawing` / `imePadding()`, `NavigationBar` (<840dp) ↔ `NavigationRail` (≥840dp), `widthIn(max = 640..720.dp)` content framing, `sp` typography scaling, `contentDescription` on interactive icons, `48.dp+` touch targets, `testTag` identifiers.

---

## 4. End-to-End User Journeys

1. **J-01 First Launch & Auth:** Launch → Silent `GetGoogleIdOption` check → `AuthScreen` → "Sign in with Google" → `OnboardingScreen` (3 pages or Skip) → `DashboardScreen` (empty CTA).
2. **J-02 Add / Import Person:** FAB or People icon → Manual form (inline validation + Feb 29 repair if needed) OR Android Contacts (`READ_CONTACTS`) OR CSV picker → Duplicate & leap-day review → Save → Firestore sync → Reminder cache updated.
3. **J-03 Prepare & Send Message:** Dashboard/People/Calendar/Activity → `MessageStudioScreen` → Select tone/length/instructions → Stream Gemini draft (or Stop/edit manually) → Debounced autosave → Optional Shorten/Expand/Translate/3-Variations → Handoff (WhatsApp/SMS/Share/Copy) → *"Did you send it?"* → Confirmed (`outcome = confirmed`, terminal lock in Firestore) or Not Yet (`MESSAGE_REVIEWED`).
4. **J-04 Reminder Lifecycle:** Settings → Enable reminders (`POST_NOTIFICATIONS`) → Configure cadences, daily time, quiet hours + defer/suppress → `ReminderAlarmScheduler` plans soonest 40 contacts → Survives reboot/timezone/time change via `BootRescheduleReceiver`.
5. **J-05 Data Portability & Account Deletion:** Settings → Export JSON v1 / People → Export CSV → OR Settings → Delete account & all cloud data → Type `DELETE` → Chunked Firestore purge → Alarm & DataStore wipe → Firebase Auth delete & sign-out → `AuthScreen`.
6. **J-06 Error Recovery:** Network/permission failure on Firestore load → `MainUiState.Error` with working **Retry** and **Sign out** buttons; AI timeout/error → explicit error banner with Dismiss and retry (no mock responses).

---

## 5. Architecture & ADRs

```mermaid
flowchart TD
    UI[Compose UI Screens<br/>Dashboard · People · Calendar · Activity · Studio · Settings] --> VM[BirthdayViewModel<br/>StateFlow · AI Job · Error Retry]
    VM --> DOM[Pure Domain Layer<br/>BirthdayEngine · Validator · CsvService · PromptBuilder · HandoffBuilder · ExportBuilder]
    VM --> REPO[BirthdayRepository<br/>Atomic Transactions · Snapshot Flows]
    VM --> AI[FirebaseAiService<br/>gemini-4-hydrogen -> gemini-3.5-flash-lite]
    UI --> REM[ReminderAlarmScheduler<br/>AlarmManager · Cache · BootRescheduleReceiver]
    UI --> PREF[PreferencesStore<br/>DataStore]
    UI --> AUTH[AuthManager<br/>Credential Manager + Firebase Auth]
    REPO --> FS[(Named Firestore DB<br/>zero-trust rules)]
    AI --> AC[Firebase App Check]
```

### Architecture Decision Records (ADRs)
- **ADR-001 (Native Kotlin/Compose Rewrite):** Replaced Flutter/Drift client with native Kotlin/Compose/M3 for smaller footprint, native Credential Manager/AlarmManager/Contacts integration, and streamlined build tooling.
- **ADR-002 (Cloud-First Firestore over Room):** Uses provisioned named Firestore DB (`R.string.firestore_database_id`) with zero-trust rules and Google Sign-In so user-authored birthday data survives device loss and reinstall.
- **ADR-003 (Firebase AI Logic + App Check over Client API Keys):** Eliminates hardcoded `GEMINI_API_KEY`; routes inference through `Firebase.ai` with split-timeout failover (`gemini-4-hydrogen` LOW → `gemini-3.5-flash-lite` MINIMAL).
- **ADR-004 (Play-Safe Manual Delivery Handoff):** Omits `SEND_SMS` permission and product flavors; enforces explicit user handoff and SHA-256 `bodyHash` confirmation locked in Firestore rules.
- **ADR-005 (Pure Flow + Transaction Writes):** Decouples reminder scheduling into `LaunchedEffect` and wraps upsert/settings/draft mutations in Firestore transactions to prevent races and preserve `createdAt`.
- **ADR-006 (Reboot-Safe Cached Alarms):** Stores minimal reminder metadata in `MODE_PRIVATE` prefs so `BootRescheduleReceiver` restores alarms immediately after reboot/timezone/time events without waiting for user sign-in or network.

---

## 6. Database Schema & API Map

### Firestore Schema (Named DB: `ai-studio-android-aibirthd-098ace6e-779b-49fe-8339-9ff82f2fbd6c`)
All documents live under `/users/{userId}` with strict `isOwner(userId)` + schema validation + `@Keep @IgnoreExtraProperties`:
- `/users/{userId}`: Reminder toggles, time (`reminderHour` 0–23, `reminderMinute` 0–59), quiet hours (`0–1439`), `deferToQuietEnd`, `userTimezone`, server timestamps. `list` denied globally.
- `/users/{userId}/people/{personId}`: Contact profile, birthday (`month`, `day`, optional `birthYear` 1900–2199, `leapDayResolution`), relationship, closeness, tone, channel, language, `importantFacts` (≤20), `notes` (≤2000), `version`, soft-delete `deletedAtMillis`, immutable `userId` & `createdAt`.
- `/users/{userId}/birthdays/{personId}_{cycleYear}`: Cycle status machine (`created`, `upcoming`, `reminderDue`, `messageNotPrepared`, `messageDrafted`, `messageReviewed`, `readyForDelivery`, `handedOff`, `completed`, `failed`), optional `draftId`, immutable `personId` & `createdAt`.
- `/users/{userId}/drafts/{birthdayId}`: Message `body` (≤5000), `tone`, `length`, `status`, `providerType` (`manual` | `firebase_ai_logic`), `variationIndex`, monotonic `revision`.
- `/users/{userId}/delivery_handoffs/{handoffId}`: Audit log with `draftId`, `draftRevision`, 64-char hex SHA-256 `bodyHash`, `channel`, `outcome`, `atMillis`. **Terminal lock:** once `outcome == 'confirmed'`, updates are denied in rules.

### External & Platform Integrations
- **Identity:** Jetpack Credential Manager (`GetGoogleIdOption`, `GetSignInWithGoogleOption`) + Firebase Auth (`GoogleAuthProvider`).
- **AI Inference:** Firebase AI Logic (`generateContentStream` / `generateContent`) + App Check.
- **Device APIs:** `ContactsContract` (`READ_CONTACTS`), `AlarmManager`, `NotificationManagerCompat`, `FileProvider`, Storage Access Framework (`OpenDocument`), `ACTION_SEND` / `ACTION_SENDTO` / `ACTION_VIEW` (`https://wa.me/...`).

---

## 7. Complete Ecosystem Mind Map

```mermaid
mindmap
  root((Birthday Autopilot))
    Identity & Governance
      Google Sign-In Credential Manager
      App Check Debug & reCAPTCHA
      Account & Cloud Data Deletion
    Core Workflows
      Today Dashboard
        Action Needed 7d
        Leap-Day Repair Banner
        Completed Today
        Next 30 Days
      People Directory
        Search & Filter Chips
        Add / Edit Form + Validator
        Contacts Import
        CSV Import / Export
        Soft Delete + Undo
      Calendar View
        Monday-Start Grid
        Timezone-Aware Day Sheet
      Activity History
        Draft + Handoff Audit
        Clipboard Copy
    Message Studio
      Manual Editor + Autosave
      Gemini Streaming + Stop
      Shorten / Expand / Translate
      3-Tone Variations
      Handoff Channels
        WhatsApp
        SMS Intent
        Share Sheet
        Clipboard / Social
      Explicit Send Confirmation
    Reminders & Settings
      7d / 2d / 1d / Day-Of Cadences
      Time Picker
      Quiet Hours Defer or Suppress
      Boot & Timezone Reschedule
      System / Light / Dark Theme
      JSON v1 Backup Export
      Play Billing Preview Stub
```

---

## 8. UI/UX Design System & Tokens

- **Typography:** Local bundled static fonts (`res/font/bricolage_grotesque.ttf` for Display/Headline/TitleLarge; `res/font/outfit.ttf` for TitleMedium/Body/Labels). Scales with system `sp`.
- **Colors (`AppPalette.kt`):**
  - *Light:* Background `#F8FAFA`, Surface `#FFFFFF`, Primary `#004349`, Primary Container `#D7EDEF`, Accent `#477A7F`, Success `#166534`, Warning `#8A4B08`, Danger `#B3261E`, WhatsApp `#075E54`.
  - *Dark:* Background `#101819`, Surface `#182224`, Primary `#80C5CA`, Primary Container `#164C51`, Accent `#9CCED1`, Success `#86D6A0`, Warning `#F5C36D`, Danger `#FFB4AB`.
- **Shapes (`Theme.kt`):** `extraSmall` 8dp, `small` 10dp, `medium` 14dp, `large` 18dp, `extraLarge` 24dp.
- **State Patterns:** Explicit `Loading` spinner, friendly `EmptyStateView` with icon + CTA, `Error` state with Retry + Sign out, `Snackbar` feedback with Undo on delete.

---

## 9. Testing & Quality Assurance Strategy

1. **Firestore Rules Tests (`firestore.test.js`):** `@firebase/rules-unit-testing` + `node:test` on port `8085` covering unauthenticated/cross-user denial, schema bounds, non-hex `bodyHash`, spoofed `userId`, invalid `providerType`, immutable fields, root `users` list denial, terminal lock on confirmed handoffs, and delete authorization.
2. **JVM Unit Tests (`app/src/test/`):** `BirthdayEngineTest`, `PersonInputValidatorTest`, `ContactCsvServiceTest`, `AiPromptBuilderAndHandoffTest`, `DataExportBuilderTest`.
3. **Robolectric & Compose UI Tests (`@Config(sdk = [36])`):** `ReminderAlarmSchedulerTest` (prioritization, quiet hours defer/suppress, channel creation, cache + boot reschedule, `cancelAll`) and `ComposeUiSmokeTest` (Dashboard empty CTA, People search filtering, PersonForm validation, Onboarding skip).
4. **Static Audit:** Zero matches in `app/src/main/` for `signInAnonymously`, `signInWithEmailAndPassword`, `.apps.googleusercontent.com`, `GEMINI_API_KEY`, or `SEND_SMS`.

---

## 10. Deployment, DevOps & Release Readiness

- **Build Tooling:** Gradle Kotlin DSL (`agp = 9.1.1`, `kotlin = 2.4.21`, `compileSdk = 36`, `targetSdk = 36`, `minSdk = 26`).
- **Release Checklist:**
  - Verify `app/google-services.json` contains production SHA-1/SHA-256 signing fingerprints.
  - Enable `isMinifyEnabled = true` and verify ProGuard keep rules (`@Keep` on Firestore models) before Play upload.
  - Register production reCAPTCHA Enterprise site key in `firebase_applet_config.xml` / release config.
  - Run `./gradlew :app:testDebugUnitTest`, `node --test firestore.test.js`, deploy rules, and verify Play Data Safety form matches collected data (name, email, contacts opted-in, birthdays, drafts).

---

## 11. Risk Register, Technical Debt & Roadmap

| ID | Category | Description | Status / Mitigation |
|---|---|---|---|
| R-01 | External Blocker | Google Play Billing receipt verification not connected (`BillingPlaceholder.kt`) | Open — required before charging for paid tiers |
| R-02 | External Blocker | Production release keystore & Play Store Data Safety listing | Open — required prior to Play submission |
| R-03 | Scale Limit | Android `AlarmManager` caps scheduled reminders at soonest 40 contacts | Mitigated — prioritized by nearest occurrence; consider daily `WorkManager` rollover if user lists exceed 200+ |
| R-04 | Security | `firestore.rules` CEL validates only `importantFacts[0]` element type/size (CEL lacks loops) | Accepted — client enforces all elements ≤200 chars |
| R-05 | Auth Edge Case | Account deletion may require recent Google login (`FirebaseAuthRecentLoginRequiredException`) | Mitigated — Firestore data/alarms/prefs purged immediately and user signed out cleanly |
| R-06 | Legacy Repo Clutter | Historical Flutter `docs/` and `backend/` files remain for reference | Documented clearly in `docs/README.md` |

**Roadmap:**
- **Phase 1 (Complete):** Native Kotlin/Compose port, Auth, Firestore, AI Logic, Reminders, CSV/JSON, Tests, Account Deletion, SSOT docs.
- **Phase 2 (Next):** Google Play Billing Library integration + server-side purchase token verification + R8 release build verification.
- **Phase 3 (Future):** Optional `WorkManager` daily alarm window refresh for >40 contacts, Home Screen Glance widget for upcoming birthdays.

---

## 12. User & Administrator Guide

- **Users:** Sign in with Google → complete walkthrough → add or import birthdays → review Today queue → draft/refine messages in Message Studio → launch WhatsApp/SMS/Share and confirm whether you pressed send → manage reminders, time, quiet hours, theme, exports, and account deletion in Settings.
- **Administrators / Maintainers:** Manage Firebase project `gen-lang-client-0637925400`, named DB `ai-studio-android-aibirthd-098ace6e-779b-49fe-8339-9ff82f2fbd6c`, App Check enforcement, and `firestore.rules` deployments (always test via `firestore.test.js` before deploying). Keep `metadata.json` `app_name` synced with `app/src/main/res/values/strings.xml`.
