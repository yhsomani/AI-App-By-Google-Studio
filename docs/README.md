# Documentation Index — Single Source of Truth (SSOT)

This directory is the centralized documentation hub for **Birthday Autopilot**.

## Authoritative Docs (Active Native Android App — `app/`)
| Document | Purpose | Status |
|---|---|---|
| [`NATIVE_ANDROID_BLUEPRINT.md`](NATIVE_ANDROID_BLUEPRINT.md) | Complete Product Blueprint: PRD, BRD, SRS, feature catalogue, user journeys, architecture, ADRs, Firestore schema, API map, design system, mind maps, QA strategy, governance, risk/tech-debt register, roadmap, and user/admin guide | **Authoritative** |
| [`AUDIT_AND_READINESS_REPORT.md`](AUDIT_AND_READINESS_REPORT.md) | Latest verified engineering, security, testing, and production-readiness audit report | **Authoritative** |
| [`../firestore.rules`](../firestore.rules) & [`../firebase-blueprint.json`](../firebase-blueprint.json) | Deployed zero-trust Cloud Firestore rules and schema IR | **Authoritative** |
| [`../firestore.test.js`](../firestore.test.js) | Automated Firestore security rules test suite | **Authoritative** |
| [`../README.md`](../README.md) | Concise repository entry point | **Authoritative** |

## Archived / Legacy Reference Material (`yhsomani/AI-Birthday` Flutter Era)
The files below are retained for historical reference from the original Flutter/Drift import and **do not** represent the active runtime under `app/`:
- `PRODUCT.md`, `ARCHITECTURE.md`, `IMPLEMENTATION.md`, `OPERATIONS.md`, `SECURITY.md`, `PROJECT_MINDMAP.md`, `graph/`, `operations/`, `screenshots/`
- Root `../COMPANY.md`, `../PROJECT_MINDMAP.md`, `../backend/` (legacy Cloud Functions reference)

## Documentation Governance Rule
1. Whenever code under `app/src/` or `firestore.rules` changes schema, permissions, routes, or core behavior, update [`NATIVE_ANDROID_BLUEPRINT.md`](NATIVE_ANDROID_BLUEPRINT.md) and [`AUDIT_AND_READINESS_REPORT.md`](AUDIT_AND_READINESS_REPORT.md) in the same turn.
2. Never duplicate conflicting authoritative requirements across multiple files — link back to [`NATIVE_ANDROID_BLUEPRINT.md`](NATIVE_ANDROID_BLUEPRINT.md) or the source file directly.
3. No claim may be marked **Verified** unless backed by a passing automated check (`compile_applet`, `testDebugUnitTest`, `firestore.test.js`, or static audit).
