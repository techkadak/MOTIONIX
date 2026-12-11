# Firebase Integration & Credential Handoff Guide

This document defines MOTIONIX's staged Firebase Authentication integration (Phase 11).

## Core Guarantee
- **Offline / Guest Parity:** MOTIONIX launches directly into the editing workspace with zero mandatory sign-in.
- **No Secrets in Git:** `app/google-services.json` is strictly excluded via [`.gitignore`](../.gitignore). When `app/google-services.json` is absent, Gradle automatically skips the Google Services plugin and binds `LocalGuestAuthRepository` cleanly so all debug/FOSS/CI builds succeed out of the box.

## Owner Handoff Checklist (At Phase 11 Activation)
1. Register Android app in Firebase Console with exact package name: **`com.motionix.studio`**.
2. Add your debug and release signing keystore **SHA-1** and **SHA-256** fingerprints (required for Google Sign-In via Credential Manager).
3. Enable **Email/Password** and/or **Google** providers in Firebase Authentication → Sign-in method.
4. Download `google-services.json` and place it locally at `app/google-services.json` (never commit it to Git; for CI release builds, provide base64 via encrypted GitHub Secret if enabling Firebase in releases).

See [`../firebase/auth-and-security-architecture.md`](../firebase/auth-and-security-architecture.md) for security rules and account deletion architecture.
