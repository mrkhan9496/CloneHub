# CloneHub Compatibility Report

CloneHub clones apps into an Android **managed (work) profile**. That
gives **Original + Clone 1** per app with separate storage and logins.
It does **not** give unlimited clones, and CloneHub never claims an app
is cloned until Android actually shows it in the work profile
(pending → active reconciliation in the app).

Statuses below are category-level expectations based on how work
profiles behave. The app itself checks each installed app at runtime
(launcher entry, system app, category, profile state) and shows
**Supported / Partial / Unsupported** with reasons before you try.

## Matrix

| Category | Expected status | Notes |
|---|---|---|
| WhatsApp, WhatsApp Business | Supported | The classic work-profile use case. Each copy registers its own number. Media/backup storage is separate. Notifications are badged; delivery depends on battery settings. |
| Telegram | Supported | Separate login per profile. Large media caches are duplicated. |
| Facebook, Messenger, Instagram | Supported / Partial | Usually install and run in a work profile with separate logins. Some features (contacts sync, account switching prompts, Play Services checks) may behave differently. |
| TikTok, Snapchat | Partial | Usually install, but these apps run integrity/attestation checks and may restrict accounts, uploads or logins in managed profiles. CloneHub does not bypass those checks. |
| Gmail, Google apps | Partial | System/Google apps often enable in the profile, but they need a Google account **inside the work profile** and Play Services there. Account availability depends on device and region. |
| Shopping / business apps | Supported / Partial | Most run normally with a second account. Payment features may require re-verification in the clone. |
| Games | Partial | Usually install, but game data downloads again inside the clone (storage + time). Games using Play Games sign-in or Play Integrity may refuse a second account or the profile entirely. |
| Banking / finance / secure apps | Partial → often Unsupported in practice | Many detect managed profiles, root-like environments or Play Integrity failures and refuse to run. CloneHub flags this honestly and never bypasses banking protections or secure flags. Do not rely on cloning a banking app. |
| System apps (Settings, Dialer, etc.) | Partial | Can often be enabled in the profile, but some share one system service across profiles, so data/accounts may not be fully separate. Some have no launcher icon to tap. |
| Apps with no launcher icon | Partial | May enable in the profile but there is nothing to open from CloneHub. |
| CloneHub itself | Unsupported | The badged CloneHub is the profile-owner copy Android installed; it is not a user clone. |

## Platform factors

- **One clone per app.** Android allows one managed profile per user in
  normal consumer setups. Clone 2/3 would require a virtualisation
  engine (see roadmap in `TESTING.md`).
- **Existing employer profile:** if a work profile is already managed by
  an employer, Android will not let CloneHub create another one.
  Provisioning then reports as not allowed, and CloneHub says so.
- **Paused (quiet) profile:** when the work profile is paused, clones
  cannot open and do not receive notifications until unpaused.
- **Google Play Services:** available in work profiles on most certified
  devices, but the clone may need its own Google account sign-in inside
  the profile. Apps that hard-depend on Play Services fail without it.
- **Notifications:** sent by the cloned app, badged by Android.
  Delivery depends on the app, Android battery optimisation, and
  manufacturer background limits (Xiaomi/Oppo/Vivo/Samsung are stricter).
  CloneHub links to the relevant settings but cannot guarantee delivery.
- **Storage:** clone data is real, separate storage. Large apps/games
  roughly double their footprint.
- **Manufacturer differences:** provisioning screens, badge style,
  battery rules and even whether `installExistingPackage` succeeds vary
  by OEM and Android version. The app surfaces Android's actual error
  instead of a generic failure.
- **Android versions:** minSdk 26. `installExistingPackage` needs
  Android 9+ (API 28); on Android 8 the engine falls back to
  `enableSystemApp`, which only works for system apps, so third-party
  cloning on Android 8 is limited and reported as such.

## What CloneHub will never do

- Modify, re-sign or sideload altered APKs
- Bypass Play Integrity, banking checks, secure-screen flags or
  app security checks
- Collect account credentials or upload APKs/app data
- Claim a clone exists before Android shows it in the profile
- Promise notifications, unlimited clones, or unsupported apps
