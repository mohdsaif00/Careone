# HealthConnect (Android)

Multi-tenant Healthcare SaaS, Doctor Discovery, and Atomic Appointment Booking application built with **Kotlin, Jetpack Compose, Material 3, Firebase Auth (Google Sign-In), and Cloud Firestore**.

## Architecture Adaptation
The original specification outlines a full-stack Next.js/NestJS/PostgreSQL/Redis platform. In this Android runtime, those capabilities are implemented natively:
- **UI**: Jetpack Compose + Material 3 with adaptive `NavigationBar` (compact) and `NavigationRail` (expanded screens) and bundled Google Fonts (`Plus Jakarta Sans`, `Inter`, `JetBrains Mono`).
- **Database & Multi-Tenancy**: Named Cloud Firestore Enterprise database with zero-trust `firestore.rules`, integer minor-unit currency (`feeMinor`, `priceMonthlyMinor` in paise), and strict per-user/per-tenant access enforcement.
- **Concurrency-Safe Booking Engine**: Deterministic `/slot_locks/{doctorId}_{branchId}_{dateIso}_{HHmm}` records updated strictly inside Firestore transactions (`runTransaction`), preventing double booking across concurrent patients, enforcing 5-minute temporary holds, and releasing slots atomically on cancel/reschedule.
- **Authentication**: Jetpack Credential Manager with Google Sign-In (`GetSignInWithGoogleOption`).

## Workspaces
1. **Patient Discovery & Booking**: Informational disease categories, transparent doctor sorting (Earliest / Fee / Experience / Verified), multi-branch selector, live slot calendar, 5-minute holds, atomic booking confirmation, cancel/reschedule, private prescriptions/notes, and non-sensitive alerts.
2. **Clinic / Hospital Admin**: Tenant switcher, KPI overview, plan-limit usage bars (`doctors` & `branches` enforced against active DB plan), staff RBAC roster, and subscription upgrade request adapter (Razorpay checkout marked pending until server-side webhook verification).
3. **Doctor Workspace**: Consultation queue, lifecycle transitions (`Arrived → In Consultation → Completed`), doctor-authored visit notes/prescriptions, working hours editor, and manual slot blocking.
4. **Super Admin Console** (verified server-side): Platform metrics, tenant suspend/reactivate/verify actions, doctor verification queue, editable database subscription plans, and immutable append-only audit logs.

## Demo Data & Safety Notice
- All seeded clinics, branches, doctors, and credentials are **clearly labelled sample/demo data**.
- The platform is strictly for doctor discovery and appointment management — **not medical diagnosis, emergency triage, or AI medical advice**.
