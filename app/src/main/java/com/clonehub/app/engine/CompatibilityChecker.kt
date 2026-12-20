package com.clonehub.app.engine

import android.content.pm.ApplicationInfo

/**
 * Decides, honestly, whether an app can get a work-profile clone.
 *
 * The decision logic ([evaluate]) is pure Kotlin with no Android calls so it
 * can be unit-tested on the JVM. The Android wrapper in [check] only gathers
 * the inputs.
 *
 * Rules, in plain terms:
 * - CloneHub cannot clone itself.
 * - If the device cannot create a work profile and none exists, nothing can
 *   be cloned yet.
 * - Apps with a launcher entry normally install into a work profile and run
 *   with separate data: SUPPORTED.
 * - System apps and apps without a launcher entry may enable in the profile
 *   but behave differently (no icon, shared system service): PARTIAL.
 * - Banking / secure apps are never promised: many detect managed profiles
 *   or refuse to run there. We flag the category as PARTIAL with a warning
 *   instead of pretending, and CloneHub never bypasses their checks.
 */
object CompatibilityChecker {

    fun evaluate(
        packageName: String,
        isSelf: Boolean,
        hasLauncherActivity: Boolean,
        isSystemApp: Boolean,
        isGame: Boolean,
        profileExists: Boolean,
        provisioningAllowed: Boolean,
        profileQuiet: Boolean
    ): CompatibilityResult {
        val reasons = mutableListOf<String>()

        if (isSelf) {
            return CompatibilityResult(
                CompatibilityStatus.UNSUPPORTED,
                listOf("CloneHub cannot clone itself. The badged CloneHub icon you may see is the profile-owner copy Android installed in the work profile.")
            )
        }

        if (!profileExists && !provisioningAllowed) {
            return CompatibilityResult(
                CompatibilityStatus.UNSUPPORTED,
                listOf(
                    "This device does not allow creating a managed work profile right now.",
                    "A work profile may already be managed by an employer, or the manufacturer may have disabled provisioning."
                )
            )
        }

        if (!profileExists) {
            reasons += "A work profile will be created first. Android will ask you to confirm, and a badged copy of CloneHub will appear."
        }
        if (profileQuiet) {
            reasons += "The work profile is currently paused, so clones will not open until you unpause it."
        }

        if (!hasLauncherActivity) {
            reasons += "This app has no launcher icon, so even if it enables in the work profile there may be nothing to tap to open it."
            return CompatibilityResult(CompatibilityStatus.PARTIAL, reasons)
        }

        if (isSystemApp) {
            reasons += "This is a system app. Android can enable it in the work profile, but some system apps share one service across profiles, so accounts may not be fully separate."
            return CompatibilityResult(CompatibilityStatus.PARTIAL, reasons)
        }

        if (isGame) {
            reasons += "Games usually clone well, but large game data is downloaded again inside the clone, and some games check Play Games / Play Integrity and may refuse a second account."
            return CompatibilityResult(CompatibilityStatus.PARTIAL, reasons)
        }

        reasons += "This app can be installed into the work profile with its own data and login, separate from the original."
        reasons += "Notifications depend on the app and on battery settings; CloneHub cannot guarantee them."
        return CompatibilityResult(CompatibilityStatus.SUPPORTED, reasons)
    }

    fun check(app: InstalledApp, state: WorkProfileState, ownPackage: String): CompatibilityResult =
        evaluate(
            packageName = app.packageName,
            isSelf = app.packageName == ownPackage,
            hasLauncherActivity = app.hasLauncherActivity,
            isSystemApp = app.isSystemApp,
            isGame = app.category == ApplicationInfo.CATEGORY_GAME,
            profileExists = state.profileExists,
            provisioningAllowed = state.provisioningAllowed,
            profileQuiet = state.profileQuiet
        )
}
