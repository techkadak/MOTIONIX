# Feature Specification: Firebase Authentication & Optional Sync

## 1. Feature Name
Firebase Authentication & Optional Account Sync

## 2. Purpose
Provide frictionless, secure optional user sign-in (Google Sign-In & Email/Password) via Firebase Authentication for creators who want cross-device profile preferences or saved preset backups — while maintaining complete Guest Mode parity without requiring login.

## 3. Complete Functionality
- **Guest Mode by Default:** Immediate access to full MOTIONIX editing studio without creating an account.
- **Sign-In Methods:**
  - *Google Sign-In:* Powered by Android Credential Manager (`GetGoogleIdOption`) + Firebase Auth.
  - *Email & Password:* Registration, sign-in, email verification prompt, and password reset flow.
- **Optional Sync Scope:** Sync user profile display name/avatar, theme preferences, and lightweight saved LUT/text/color preset JSON metadata (never uploading heavy raw user videos silently!).
- **Session & Account Lifecycle:** Secure Sign-Out (retaining all local projects safely on device), Re-authentication, and one-tap **Delete Account** complying with app-store privacy mandates.
- **FOSS / Credential-Free Build Support:** Clean `AuthGateway` interface allows compiling FOSS or local developer builds without `google-services.json` via automatic `OfflineNoOpAuthGateway` binding.

## 4. User Interaction
- Tap Profile icon on Dashboard or navigate to `Settings -> Account`.
- Choose `Continue as Guest` (already active), `Sign in with Google`, or `Sign in with Email`.
- Toggle optional `Sync Custom Presets` switch independently of sign-in.

## 5. UI Requirements
- Clean non-intrusive Account Card in Settings (no forced onboarding login gates or nagging popups).
- Clear privacy explanation showing exactly what syncs (lightweight presets/settings) vs stays local only (video/audio/photo files).

## 6. Technical Implementation
- Encapsulated completely inside `:core:auth` ([`firebase/auth-and-security-architecture.md`](../firebase/auth-and-security-architecture.md)).
- `AuthGateway` exposes `val authState: StateFlow<AuthState>` consumed by `:feature:settings` and `:feature:dashboard`.
- `google-services.json` and API secrets are strictly excluded from version control via `.gitignore` and verified by CI.

## 7. Dependencies
- `:core:auth`
- Firebase Authentication SDK (`com.google.firebase:firebase-auth`)
- AndroidX Credential Manager (`androidx.credentials`)
- Optional Firestore SDK (`firebase-firestore`) behind strict user-ID Security Rules

## 8. Performance Considerations
- Firebase initialization happens lazily or asynchronously off the critical startup path so cold launch speed to the Dashboard remains unaffected.

## 9. Testing Requirements
- **Unit Tests:** Mock `AuthGateway` tests verifying Guest fallback on offline network failures, Sign-Out local project preservation, and email format validation.
- **Build Tests:** Verify debug/FOSS variant compiles cleanly without `google-services.json`.

## 10. Completion Criteria
- [ ] Signing in/out never causes loss of local projects, proxies, or custom LUTs.
- [ ] Guest mode offers identical editing and export quality without login barriers.
- [ ] Zero Firebase secrets or `google-services.json` committed in repository.
