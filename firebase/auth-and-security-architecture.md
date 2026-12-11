# Firebase Authentication & Security Architecture

## 1. Local-First & Guest Mode Guarantee

Authentication in MOTIONIX is **strictly non-blocking and optional**:
- Users launch directly into the Studio Dashboard in **Guest Mode** without a mandatory login wall.
- Signing in enables optional features only: cross-device profile preferences, saved LUT/color preset sync, and community template attribution.
- Full editing, 4K export, and downloaded offline AI packs work identically with zero network access or expired sessions.

---

## 2. Authentication Methods & Credential Flow

```mermaid
sequenceDiagram
    participant UI as Settings / Profile Sheet
    participant AuthGW as :core:auth AuthGateway
    participant CredMgr as Android Credential Manager
    participant FB as Firebase Authentication

    UI->>AuthGW: signInWithGoogle() / signInWithEmail()
    AuthGW->>CredMgr: Request Google ID Token (One-Tap / Sign-In)
    CredMgr-->>AuthGW: Verified GoogleIdTokenCredential
    AuthGW->>FB: signInWithCredential(GoogleAuthProvider)
    FB-->>AuthGW: Authenticated FirebaseUser (UID, displayName, photoUrl)
    AuthGW-->>UI: StateFlow<AuthState.Authenticated>
```

### Supported Auth Modes
1. **Guest / Local-Only (Default):** Zero network calls; local UUID for project ownership.
2. **Google Sign-In:** Implemented via modern `androidx.credentials` Credential Manager + Firebase Auth (`GoogleAuthProvider`).
3. **Email & Password:** Standard Firebase Auth with email verification, password reset, and rate-limit handling.
4. **Account Deletion & Data Export:** In-app `Delete Account` flow re-authenticates the user, purges cloud-synced metadata/presets, and explicitly preserves or lets the user keep local on-device video projects.

---

## 3. Optional Firestore Metadata Schema & Security Rules

Only lightweight JSON metadata (profile preferences, saved color/text presets, project backup index) is ever stored in Firestore — **raw video clips never upload automatically**.

```javascript
// Planned Firestore Security Rules Specification
rules_version = '2';
service cloud.firestore {
  match /databases/{database}/documents {
    match /users/{userId}/{document=**} {
      allow read, write: if request.auth != null && request.auth.uid == userId;
    }
    match /public_templates/{templateId} {
      allow read: if true;
      allow write: if false; // Admin/verified pipeline only
    }
  }
}
```

---

## 4. Strict Secrets & Build-Flavor Isolation

- **Never Commit `google-services.json`:** Excluded globally in [`.gitignore`](../.gitignore) and scanned in CI.
- **FOSS / Clean Build Compatibility:** `:core:auth` exposes a clean `AuthGateway` interface; debug/FOSS builds without `google-services.json` bind `OfflineNoOpAuthGateway` automatically via Gradle source sets so contributors can compile and test MOTIONIX immediately without needing private Firebase project credentials.
- **Firebase App Check:** Release builds integrate Play Integrity attestation via App Check to protect optional backend endpoints against abuse.
