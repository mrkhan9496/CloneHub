# CloneHub — Universal Android App Cloner

CloneHub creates a **real second instance** of supported Android apps so you
can use two accounts on one phone. It is completely ad-free.

## Roman Urdu summary (Muavia ke liye)

CloneHub har supported app ki **doosri asal copy (Clone 1)** banata hai,
shortcut nahi. Ye Android ke **work profile** se hota hai — clone ka data,
login aur storage original se bilkul alag hota hai, aur clone ke icon par
chhota sa badge aata hai.

Sach ye hai: work profile se **ek app ka sirf ek clone** banta hai
(Original + Clone 1), unlimited clones nahi. Jo app work profile mein
nahi chalti, CloneHub pehle hi bata deta hai — jhooti umeed nahi deta.

**APK kaise milega:** is project ko GitHub par push karo, phir GitHub repo
mein **Actions** tab kholo → latest "Build CloneHub Debug APK" run →
neeche **clonehub-debug-apk** artifact download karo → us ke andar
`app-debug.apk` hai. Phone mein install karte waqt "unknown apps" ki
ijazat deni padegi. Pehli dafa app kholo ge to "Create work profile"
dabana hai, Android khud confirm karega, phir Apps mein ja kar app chuno
aur "Create clone" dabao. Agar Android poochhe konsa CloneHub use karna
hai, to **badge wala CloneHub** chunna hai.

---

## How cloning works (architecture)

CloneHub does **not** virtualise apps, modify APKs, or bypass Android
security. It uses the mechanism Android itself provides for isolation:
a **managed (work) profile** (`DevicePolicyManager`).

1. The personal-profile copy of CloneHub starts managed-profile
   provisioning (`ACTION_PROVISION_MANAGED_PROFILE`). Android creates a
   separate profile with its own storage, accounts and encryption, installs
   this same APK into it, and makes that copy the **profile owner**.
2. Only the profile-owner copy may install/enable apps inside the work
   profile (`installExistingPackage` / `enableSystemApp`). The personal
   copy asks it to via a **cross-profile intent**; the profile owner
   registers a cross-profile intent filter so Android resolves the request
   to the badged work-profile copy.
3. Clones are launched for real with `LauncherApps.startMainActivity`
   against the work profile's `UserHandle`. No fake preview screens.
4. Removing a clone hides the work-profile copy
   (`setApplicationHidden`) and deletes CloneHub's record. The original
   app is never touched.

### Honest limits

- **One clone per app** (Original + Clone 1). Work profiles do not provide
  unlimited instances. Unlimited virtualised clones would need a separate
  app-virtualisation engine, which breaks Play Integrity, notifications
  and many apps' security checks — CloneHub deliberately does not ship one.
- Some apps refuse to run in a managed profile (many banking apps, some
  games with Play Integrity checks). CloneHub shows compatibility status
  and reasons **before** you try, and reports Android's refusal honestly.
- Notifications come from the cloned app itself and depend on battery
  settings and manufacturer restrictions. They are not guaranteed.
- If an employer already manages a work profile on the phone, Android
  will not let CloneHub create a second one.

See `COMPATIBILITY.md` for the category matrix and `TESTING.md` for what
was verified and what needs a real device.

## Features

- Premium dark UI (charcoal, emerald, gold), Material 3, Jetpack Compose
- Dashboard with real counts from `PackageManager` (installed apps, clones,
  clones ready, work-profile state), search, recently used clones
- Installed-apps list with real icons (cached), search, compatibility
  screen with plain-language reasons
- Clone creation workflow with provisioning, pending/active/missing status
  reconciled against what Android actually shows
- My Clones: launch, rename, remove, storage info, repair/re-add
- PIN lock (salted SHA-256 hash in DataStore) + optional fingerprint unlock
- Notifications, privacy, storage, performance, general settings, about
- Room database for clone records, DataStore for preferences
- No ads, no advertising SDKs, no credential collection, no uploads

## Project structure

```
app/src/main/java/com/clonehub/app/
  MainActivity.kt                  Navigation, bottom bar, PIN/onboarding gates
  CloneHubApp.kt                   Manual dependency wiring
  admin/CloneHubDeviceAdminReceiver.kt   Profile-owner setup on provisioning
  data/                            Room entity/DAO, DataStore prefs, PIN hashing
  engine/                          WorkProfileManager (clone engine),
                                   CompatibilityChecker, InstalledAppsScanner,
                                   EnablePackageActivity (cross-profile landing)
  ui/screens/                      Dashboard, Apps, My Clones, Settings, …
  ui/theme/                        Charcoal/emerald/gold Material 3 theme
  viewmodel/MainViewModel.kt       State, clone actions, settings
app/src/test/                      JVM unit tests (compatibility, PIN hashing)
.github/workflows/build.yml        CI: unit tests + debug APK artifact
```

Stack: Kotlin, Jetpack Compose, Material 3, MVVM, Room, DataStore,
Coroutines/Flow. minSdk 26, targetSdk/compileSdk 34, JDK 17.

## Build

Verified build: GitHub Actions run 50613608423 succeeded on 2026-12-20 (unit tests + debug APK, 17,755,670 bytes): https://github.com/mrkhan9496/CloneHub/actions/runs/50613608423

### Option A — GitHub Actions (no computer setup needed)

1. Push this folder to a GitHub repository.
2. Open the repo's **Actions** tab and wait for
   "Build CloneHub Debug APK" to finish (or run it manually with
   **Run workflow**).
3. Download the **clonehub-debug-apk** artifact; inside is
   `app-debug.apk`.
4. Copy it to the phone and install it (allow "install unknown apps"
   for your file manager/browser when Android asks).

The workflow generates the Gradle wrapper in CI (the wrapper JAR is a
binary produced by Gradle, so the repo ships `gradle-wrapper.properties`
and the workflow runs `gradle wrapper` before `./gradlew`).

### Option B — Android Studio

1. Open this folder in Android Studio (Hedgehog or newer).
2. Let Gradle sync (it will download Gradle 8.7 and dependencies).
3. Run on a real device (work profiles do not work well on emulators
   without a managed-profile-capable image), or
   **Build → Build App Bundle(s) / APK(s) → Build APK(s)**.

### Option C — Command line

Requires JDK 17 and Android SDK platform 34:

```bash
gradle wrapper --gradle-version 8.7   # once, if ./gradlew is missing
./gradlew testDebugUnitTest
./gradlew assembleDebug
# APK: app/build/outputs/apk/debug/app-debug.apk
```

## First-use setup on the phone

1. Open CloneHub, finish onboarding.
2. On the dashboard tap **Create work profile** and follow Android's
   screens. A badged CloneHub icon appears — that is the profile-owner
   copy, do not delete it.
3. Go to **Apps**, pick an app (for example WhatsApp), read its
   compatibility status, tap **Create clone**.
4. If Android shows a chooser, pick the **badged CloneHub**.
5. Open **My Clones**, tap the clone, and sign in with the second account.

To remove everything: Android **Settings → Accounts → Work profile →
Remove work profile** deletes every clone and its data. Originals stay.

## Permissions

| Permission | Why |
|---|---|
| `QUERY_ALL_PACKAGES` | List installed apps so you can pick one to clone. The list never leaves the phone. Note: Google Play restricts this permission; a Play release needs a declaration. |
| `POST_NOTIFICATIONS` | CloneHub's own notifications, only if you allow it. |
| `USE_BIOMETRIC` | Optional fingerprint unlock for CloneHub itself. |
| Profile owner (device admin) | Install/enable apps inside CloneHub's own work profile only. No password policies, no wipe, no monitoring. |
