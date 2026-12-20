package com.clonehub.app.engine

/** A real installed app discovered from PackageManager at runtime.
 *  CloneHub never hardcodes demo apps. */
data class InstalledApp(
    val packageName: String,
    val label: String,
    val isSystemApp: Boolean,
    val hasLauncherActivity: Boolean,
    val launcherClassName: String?,
    val versionName: String?,
    val targetSdk: Int,
    val category: Int,
    val firstInstallTime: Long,
    val lastUpdateTime: Long
)

enum class CompatibilityStatus { SUPPORTED, PARTIAL, UNSUPPORTED }

data class CompatibilityResult(
    val status: CompatibilityStatus,
    /** Plain-language reasons shown to the user, never a bare verdict. */
    val reasons: List<String>
)

/** What Android currently allows on this device. */
data class WorkProfileState(
    /** A managed (work) profile exists and is visible to CloneHub. */
    val profileExists: Boolean,
    /** The managed profile's user id, or -1 when there is none. */
    val profileUserId: Int,
    /** CloneHub itself is running inside the managed profile as profile owner. */
    val isProfileOwnerHere: Boolean,
    /** Android says managed-profile provisioning may be started. */
    val provisioningAllowed: Boolean,
    /** The work profile is paused ("quiet mode") and its apps cannot run. */
    val profileQuiet: Boolean,
    /** CloneHub itself is present inside the other profile (so it is ours). */
    val cloneHubInWorkProfile: Boolean = false,
    /** A profile exists but CloneHub is not in it: owned by someone else
     *  (employer / another cloner). Android allows only ONE managed
     *  profile, so provisioning a second one fails with the generic
     *  "Can't set up device / Contact your IT admin" dialog. */
    val foreignProfile: Boolean = false,
    /** DISALLOW_ADD_MANAGED_PROFILE / DISALLOW_ADD_USER restriction set. */
    val addProfileRestricted: Boolean = false,
    /** Plain Roman Urdu/English explanation + next step for the user. */
    val diagnostic: String = "",
    val diagnosticReport: String = "",
    val supportsManagedUsers: Boolean = true,
    val provisioningHandlerFound: Boolean = true
)
