# Security Summary — «نبض الليزر» v4.0.1 (Build 9)

## Overview of Security Hardening Applied

1. **Firestore Rules & Backend Schema Protection (`firestore.rules` & `CloudRepository.kt`)**
   - Strictly isolated `users/{uid}` and `users/{uid}/friends/{friendUid}` to authenticated `request.auth.uid == uid` only.
   - Locked `friend_codes/{code}` creation/updates with regex validation (`^[A-Z0-9]{6}$`), UID ownership binding (`request.resource.data.uid == request.auth.uid`), length bounds on `displayName` (`1..16`), and restricted queries.
   - Hardened `public_leaderboard/{uid}` so users can only write their own UID (`request.auth.uid == uid`), validated integer bounds (`level`, `xp`, `wins`, `eliminations`) and `displayName` type/length, and enforced `request.query.limit <= 100` on public reads.
   - Preserved `CloudRepository.kt` safe profile fields (omitting raw email/token exposure in `friend_codes` / `public_leaderboard`).

2. **Local Storage & AutoBackup Hardening (`backup_rules.xml`, `data_extraction_rules.xml`, `GamePreferences.kt`)**
   - Excluded `light_wars_exact_prefs.xml` from Android cloud AutoBackup and device-to-device data extraction to prevent unauthorized export of local session identifiers and friend codes.
   - Sanitized `playerName` writes in `GamePreferences.kt` (Android) and `GameStore` (iOS) by stripping `<`, `>`, newlines, and control characters, clamping to 16 characters, and falling back cleanly when empty.

3. **LAN Socket & Host Authority Hardening (`LanNetworkManager.kt`, `GameViewModel.kt`, `LanManager.swift`)**
   - Replaced unbounded `BufferedReader.readLine()` with `readBoundedLine(..., maxLen = 4096)` on Android and enforced `maxLineBytes` / `maxBufferBytes` (64 KB) caps on iOS `NWConnection` loops to block memory-exhaustion payloads.
   - Enforced server/host-authoritative damage clamping (deriving max damage from the shooter's server-validated blaster catalog ID rather than trusting raw client damage values), rate-limiting shots (`>= 50 ms`) and power-ups (`>= 1000 ms`), and sanitizing player names and blaster IDs on both platforms.

4. **Authentication Honesty & Live Leaderboard Access (`AuthHomeViews.swift`, `FirebaseRestService.swift`)**
   - iOS `AuthView` / `SettingsView` never fabricates signed-in Apple/Google session state in unsigned IPA builds; instead it explains clearly that `Sign in with Apple` requires a paid Apple Developer `com.apple.developer.applesignin` entitlement and native Google OAuth requires a registered iOS client/signing profile.
   - Switched iOS `FirebaseRestService.swift` from REST `listDocuments` (which failed with `403 PERMISSION_DENIED` because `request.query.limit` is unset) to `POST .../documents:runQuery` with a structured query (`limit: 50`), verified returning `200 OK` against live Firestore.

---

## PoC Verification

- **Firestore Security Rules Emulator Tests (`firestore.test.js`):**
  - Executed `firebase emulators:exec --only firestore "node --test firestore.test.js"` -> **6/6 tests passed** covering unauthenticated write denial, cross-user read/write isolation, `public_leaderboard` query limit enforcement (`<= 100`), valid authenticated profile/leaderboard writes, invalid stat range rejection, and `friend_codes` format/ownership enforcement.
- **Rules Deployment:**
  - Deployed `/firestore.rules` to Firebase project.
- **Live Firestore REST Query (`runQuery`):**
  - Verified `POST .../documents:runQuery` on `public_leaderboard` returns `200 OK` and decodes live player entries cleanly without requiring an embedded API key.
- **Android Build & Robolectric Suite (`LightWarsFullFeatureTest.kt`):**
  - `compile_applet` succeeded.
  - `./gradlew :app:testDebugUnitTest :app:assembleDebug` completed (`BUILD SUCCESSFUL`), verifying:
    - `BuildConfig.VERSION_CODE == 9` and `BuildConfig.VERSION_NAME == "4.0.1"`
    - `GamePreferences.darkModeEnabled` defaults to `true`
    - `LanNetworkManager.sanitizePlayerName`, `sanitizeBlasterId`, and `readBoundedLine` rejection on oversized frames (`> maxLen`)
    - `GamePreferences.playerName` control/HTML character stripping
    - `FirstPersonBlasterView` armored tactical hands rendering in Compose (`testTag("first_person_blaster")`)
- **iOS Static Verification & Icon Parity:**
  - Verified all 12 `.swift` files have balanced braces, zero `[weak self]` captures on structs, no conflicting `.frame` constraints, valid references for all 33 `Assets.xcassets` imagesets, and `4.0.1` / `9` in `project.yml` and `Info.plist`.
  - Verified `/app/ios/LaserPulse/Assets.xcassets/AppIcon.appiconset/AppIcon.png` is `1024x1024 8-bit sRGB` opaque PNG (`698,852 B`) matching Android `ic_launcher.png`.
