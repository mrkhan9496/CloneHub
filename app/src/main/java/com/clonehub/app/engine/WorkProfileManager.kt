package com.clonehub.app.engine

import android.app.admin.DevicePolicyManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.content.pm.LauncherApps
import android.os.Build
import android.os.Process
import android.os.UserHandle
import android.os.UserManager
import com.clonehub.app.admin.CloneHubDeviceAdminReceiver

/**
 * The CloneHub engine: real isolation through an Android managed
 * (work) profile.
 *
 * How it works
 * ------------
 * 1. The personal-profile copy of CloneHub starts managed-profile
 *    provisioning ([provisioningIntent]). Android creates a separate
 *    profile with its own storage, accounts and app data, installs this
 *    same APK into it, and makes that copy the profile owner.
 * 2. Only the profile-owner copy may install/enable apps inside the work
 *    profile ([enablePackageHere]). The personal copy asks it to do so
 *    with a cross-profile intent ([requestEnableClone]); Android resolves
 *    that intent to the badged work-profile copy because the profile owner
 *    registered a cross-profile intent filter.
 * 3. Clones are launched for real with
 *    [LauncherApps.startMainActivity] against the work profile's
 *    [UserHandle]. There is no fake preview screen.
 *
 * Honest limits
 * -------------
 * A work profile gives ONE extra instance per app (Original + Clone 1),
 * not unlimited clones. Unlimited virtualised instances would need a
 * separate app-virtualisation engine, which CloneHub deliberately does
 * not ship: such engines break Play Integrity, notifications and many
 * apps' security checks. See COMPATIBILITY.md and TESTING.md.
 */
class WorkProfileManager(private val context: Context) {

    private val dpm: DevicePolicyManager =
        context.getSystemService(DevicePolicyManager::class.java)
    private val userManager: UserManager =
        context.getSystemService(UserManager::class.java)
    private val launcherApps: LauncherApps =
        context.getSystemService(LauncherApps::class.java)

    val adminComponent: ComponentName =
        ComponentName(context, CloneHubDeviceAdminReceiver::class.java)

    fun isProfileOwnerHere(): Boolean =
        dpm.isProfileOwnerApp(context.packageName)

    /** The managed profile visible from here, if any. */
    fun managedProfileHandle(): UserHandle? {
        val mine = Process.myUserHandle()
        val candidates = try {
            launcherApps.profiles.filter { it != mine }
        } catch (e: Exception) {
            userManager.userProfiles.filter { it != mine }
        }
        // There is no public UserManager.isManagedProfile(userId) in the
        // SDK 34 stub (only the no-arg current-user check), and
        // UserHandle.getIdentifier() is hidden. A second profile visible
        // to a normal app through LauncherApps is the managed profile.
        return candidates.firstOrNull()
    }

    fun state(): WorkProfileState {
        val handle = managedProfileHandle()
        val provisioningAllowed = try {
            dpm.isProvisioningAllowed(DevicePolicyManager.ACTION_PROVISION_MANAGED_PROFILE)
        } catch (e: Exception) {
            false
        }
        val quiet = handle?.let {
            try {
                userManager.isQuietModeEnabled(it)
            } catch (e: Exception) {
                false
            }
        } ?: false
        val ownerHere = isProfileOwnerHere()
        // Is CloneHub itself inside the other profile? If yes that profile
        // is ours (created by CloneHub provisioning). If a profile exists
        // but CloneHub is not in it, it belongs to someone else and
        // Android will refuse a second managed profile.
        val cloneHubInProfile = handle?.let {
            try {
                launcherApps.getActivityList(context.packageName, it).isNotEmpty()
            } catch (e: Exception) { false }
        } ?: false
        val foreign = handle != null && !ownerHere && !cloneHubInProfile
        val restricted = try {
            userManager.hasUserRestriction(UserManager.DISALLOW_ADD_MANAGED_PROFILE) ||
                userManager.hasUserRestriction(UserManager.DISALLOW_ADD_USER)
        } catch (e: Exception) { false }
        val supportsManagedUsers = try {
            context.packageManager.hasSystemFeature(PackageManager.FEATURE_MANAGED_USERS)
        } catch (e: Exception) { false }
        val diagnostic = when {
            ownerHere || cloneHubInProfile ->
                "Work profile tayyar hai. Badge wala CloneHub maujood hai, ab Create clone dabao."
            !supportsManagedUsers ->
                "Ye phone Android Work Profile support nahi karta (FEATURE_MANAGED_USERS = false). " +
                "Is phone par CloneHub work-profile clone nahi bana sakta. Manufacturer ke Dual Apps / App Twin feature check karo."
            foreign ->
                "Phone mein pehle se ek Work profile hai jo CloneHub ka nahi hai. " +
                "Android sirf EK work profile banane deta hai, is liye naya setup " +
                "\u201CCan't set up device / Contact your IT admin\u201D keh kar ruk jata hai. " +
                "Settings > Accounts (ya Passwords & accounts) mein Work wala hissa check karo. " +
                "Purana work profile remove karne se us profile ki apps aur data delete ho jayega, " +
                "is liye baghair confirm kiye remove mat karo."
            restricted ->
                "Android par naya work profile banane par pabandi (restriction) lagi hai. " +
                "Ye aksar pehle se maujood work profile / device management ki wajah se hota hai. " +
                "Settings > Accounts mein Work profile check karo, aur phone ka model + Android version bhejo."
            !provisioningAllowed ->
                "Android is waqt naya work profile banane ki ijazat nahi de raha " +
                "(isProvisioningAllowed = false). Aam wajah: pehle se work profile maujood hai, " +
                "device kisi management mein hai, ya manufacturer ne provisioning band ki hai. " +
                "Settings > Accounts (ya Passwords & accounts) mein Work wala hissa check karo. " +
                "Agar wahan Work profile hai to uska screenshot bhejo; remove karne se uska data " +
                "delete ho jayega, baghair confirm kiye remove mat karo."
            else ->
                "Work profile ban sakta hai. Create work profile dabao aur Android ki screens follow karo."
        }
        val handlerFound = try {
            provisioningIntent().resolveActivity(context.packageManager) != null
        } catch (e: Exception) { false }
        val profiles = try { launcherApps.profiles } catch (e: Exception) { userManager.userProfiles }
        val restrictions = try {
            userManager.userRestrictions.keySet().sorted().joinToString(",").ifBlank { "none" }
        } catch (e: Exception) { "unknown" }
        val adminActive = try { dpm.isAdminActive(adminComponent) } catch (e: Exception) { false }
        val report = buildString {
            appendLine("CloneHub Diagnostic v1.0.3")
            appendLine("Phone: ${Build.MANUFACTURER} ${Build.MODEL}")
            appendLine("Android: ${Build.VERSION.RELEASE} (SDK ${Build.VERSION.SDK_INT})")
            appendLine("Managed users feature: $supportsManagedUsers")
            appendLine("Provisioning allowed: $provisioningAllowed")
            appendLine("Provisioning handler found: $handlerFound")
            appendLine("Profiles count: ${profiles.size}")
            appendLine("Other profile present: ${handle != null}")
            appendLine("CloneHub in other profile: $cloneHubInProfile")
            appendLine("Foreign profile: $foreign")
            appendLine("CloneHub profile owner here: $ownerHere")
            appendLine("CloneHub admin active here: $adminActive")
            appendLine("Add-profile restricted: $restricted")
            appendLine("Restrictions: $restrictions")
            appendLine("Profile paused: $quiet")
        }.trim()
        return WorkProfileState(
            profileExists = handle != null || isProfileOwnerHere(),
            // Serial number is the public stable id for a profile handle;
            // UserHandle.getIdentifier() is a hidden API.
            profileUserId = handle?.let {
                try { userManager.getSerialNumberForUser(it).toInt() } catch (e: Exception) { -1 }
            } ?: -1,
            isProfileOwnerHere = ownerHere,
            provisioningAllowed = provisioningAllowed,
            profileQuiet = quiet,
            cloneHubInWorkProfile = cloneHubInProfile,
            foreignProfile = foreign,
            addProfileRestricted = restricted,
            diagnostic = diagnostic,
            diagnosticReport = report,
            supportsManagedUsers = supportsManagedUsers,
            provisioningHandlerFound = handlerFound
        )
    }

    /**
     * Intent that asks Android to create the work profile. The user sees
     * Android's own consent screens; CloneHub cannot skip them.
     */
    fun provisioningIntent(): Intent =
        Intent(DevicePolicyManager.ACTION_PROVISION_MANAGED_PROFILE).apply {
            // Official Android DPC guide: component extra is the flattened
            // String form. Passing a ComponentName parcelable plus the
            // deprecated package-name extra worked on some AOSP builds but
            // OEM ManagedProvisioning parsers (Samsung/Xiaomi etc.) can
            // reject it with the generic "Can't set up device" dialog.
            putExtra(
                DevicePolicyManager.EXTRA_PROVISIONING_DEVICE_ADMIN_COMPONENT_NAME,
                adminComponent.flattenToString()
            )
            putExtra(
                DevicePolicyManager.EXTRA_PROVISIONING_LEAVE_ALL_SYSTEM_APPS_ENABLED,
                true
            )
            // Deliberately NO deprecated
            // EXTRA_PROVISIONING_DEVICE_ADMIN_PACKAGE_NAME (only for use
            // when component extra is absent) and NO SKIP_ENCRYPTION:
            // minimal official intent, fewest OEM parser surprises.
        }

    /** Package names that have a launcher entry inside the work profile. */
    fun workProfilePackages(): Set<String> {
        val handle = managedProfileHandle() ?: return emptySet()
        return try {
            launcherApps.getActivityList(null, handle)
                .map { it.componentName.packageName }
                .toSet()
        } catch (e: Exception) {
            emptySet()
        }
    }

    fun isInWorkProfile(packageName: String): Boolean {
        val handle = managedProfileHandle() ?: return false
        return try {
            launcherApps.getActivityList(packageName, handle).isNotEmpty()
        } catch (e: Exception) {
            false
        }
    }

    /**
     * Launch the real clone inside the work profile.
     * Returns a failure with a user-readable reason instead of pretending.
     */
    fun launchClone(packageName: String): Result<Unit> {
        val handle = managedProfileHandle()
            ?: return Result.failure(IllegalStateException("No work profile found yet. Create the profile first, then add the clone again."))
        if (userManager.isQuietModeEnabled(handle)) {
            return Result.failure(IllegalStateException("The work profile is paused. Unpause it (work apps toggle in quick settings) and try again."))
        }
        val activities = try {
            launcherApps.getActivityList(packageName, handle)
        } catch (e: Exception) {
            return Result.failure(IllegalStateException("Android would not list this app in the work profile: ${e.message}"))
        }
        val target = activities.firstOrNull()
            ?: return Result.failure(IllegalStateException("This app is not installed in the work profile yet. Open My Clones and tap Add clone again, choosing the badged CloneHub if Android asks."))
        return try {
            launcherApps.startMainActivity(target.componentName, handle, null, null)
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(IllegalStateException("Android blocked launching the clone: ${e.message}"))
        }
    }

    fun launchOriginal(packageName: String): Result<Unit> {
        val intent = context.packageManager.getLaunchIntentForPackage(packageName)
            ?: return Result.failure(IllegalStateException("The original app has no launcher entry to open."))
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return try {
            context.startActivity(intent)
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(IllegalStateException("Could not open the original app: ${e.message}"))
        }
    }

    /**
     * Ask the profile-owner copy to enable [packageName] in the work
     * profile. When CloneHub is already running inside the profile as
     * profile owner, this happens directly; from the personal profile it
     * goes through the cross-profile intent, and Android may show a
     * chooser — the user must pick the badged CloneHub.
     */
    fun requestEnableClone(packageName: String): Result<Unit> {
        if (isProfileOwnerHere()) return enablePackageHere(packageName)
        return sendCrossProfileRequest(EnablePackageActivity.ACTION_ENABLE, packageName)
    }

    fun requestRemoveClone(packageName: String): Result<Unit> {
        if (isProfileOwnerHere()) return hidePackageHere(packageName)
        return sendCrossProfileRequest(EnablePackageActivity.ACTION_HIDE, packageName)
    }

    private fun sendCrossProfileRequest(action: String, packageName: String): Result<Unit> {
        val intent = Intent(action).apply {
            putExtra(EnablePackageActivity.EXTRA_PACKAGE, packageName)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return try {
            context.startActivity(intent)
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(
                IllegalStateException(
                    "Could not reach the work-profile copy of CloneHub. " +
                        "Make sure the work profile exists and is not paused, then try again. (${e.message})"
                )
            )
        }
    }

    /**
     * Profile-owner only: install/enable an already-downloaded package
     * into this profile. No APK is modified, copied or uploaded; Android
     * installs the same signed package into the profile's own storage.
     */
    fun enablePackageHere(packageName: String): Result<Unit> {
        if (!isProfileOwnerHere()) {
            return Result.failure(IllegalStateException("This copy of CloneHub is not the profile owner, so Android will not let it install apps into the work profile. Open the badged CloneHub instead."))
        }
        // Unhide first in case a previous "remove clone" hid it.
        try {
            dpm.setApplicationHidden(adminComponent, packageName, false)
        } catch (e: Exception) {
            // Not hidden / not present yet — install below is the real test.
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val installed = try {
                dpm.installExistingPackage(adminComponent, packageName)
            } catch (e: Exception) {
                false
            }
            if (installed) return Result.success(Unit)
        }
        // Fallback for system apps (and older Android): enableSystemApp.
        return try {
            dpm.enableSystemApp(adminComponent, packageName)
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(
                IllegalStateException(
                    "Android could not install this app into the work profile. " +
                        "It may not be available for managed profiles, or it may need to be installed from Play Store inside the work profile. (${e.message})"
                )
            )
        }
    }

    /** Profile-owner only: hide the clone. The original app is untouched. */
    fun hidePackageHere(packageName: String): Result<Unit> {
        if (!isProfileOwnerHere()) {
            return Result.failure(IllegalStateException("This copy of CloneHub is not the profile owner, so it cannot remove clones. Open the badged CloneHub instead."))
        }
        return try {
            val hidden = dpm.setApplicationHidden(adminComponent, packageName, true)
            if (hidden) Result.success(Unit)
            else Result.failure(IllegalStateException("Android did not hide the clone. It may be a required system app in the profile."))
        } catch (e: Exception) {
            Result.failure(IllegalStateException("Could not remove the clone: ${e.message}"))
        }
    }

    /**
     * Profile-owner only: allow the personal profile to send CloneHub's
     * enable/hide intents into this profile, and vice versa.
     */
    fun registerCrossProfileFilters() {
        if (!isProfileOwnerHere()) return
        val filter = IntentFilter().apply {
            addAction(EnablePackageActivity.ACTION_ENABLE)
            addAction(EnablePackageActivity.ACTION_HIDE)
            addCategory(Intent.CATEGORY_DEFAULT)
        }
        try {
            dpm.addCrossProfileIntentFilter(
                adminComponent, filter,
                DevicePolicyManager.FLAG_PARENT_CAN_ACCESS_MANAGED
            )
            dpm.addCrossProfileIntentFilter(
                adminComponent, filter,
                DevicePolicyManager.FLAG_MANAGED_CAN_ACCESS_PARENT
            )
        } catch (e: Exception) {
            // Non-fatal: user can still open badged CloneHub and enable
            // apps from inside the profile.
        }
    }

    /** Ask Android to unpause the work profile. May show a system dialog. */
    fun requestUnpauseProfile(): Result<Unit> {
        val handle = managedProfileHandle()
            ?: return Result.failure(IllegalStateException("No work profile found."))
        return try {
            val ok = userManager.requestQuietModeEnabled(false, handle)
            if (ok) Result.success(Unit)
            else Result.failure(IllegalStateException("Android needs you to confirm unpausing the work profile."))
        } catch (e: Exception) {
            Result.failure(IllegalStateException("Could not unpause the work profile: ${e.message}"))
        }
    }

    /**
     * Real storage used by [packageName] in the personal profile, or in
     * the work profile when [inWorkProfile] is true and Android allows
     * reading it. Returns null when Android refuses (common cross-profile).
     */
    fun storageBytes(packageName: String, inWorkProfile: Boolean): Long? {
        return try {
            val statsManager = context.getSystemService(android.app.usage.StorageStatsManager::class.java)
            val storageManager = context.getSystemService(android.os.storage.StorageManager::class.java)
            val handle = if (inWorkProfile) {
                managedProfileHandle() ?: return null
            } else {
                Process.myUserHandle()
            }
            val stats = statsManager.queryStatsForPackage(
                storageManager.getUuidForPath(context.filesDir),
                packageName,
                handle
            )
            stats.appBytes + stats.dataBytes + stats.cacheBytes
        } catch (e: Exception) {
            null
        }
    }
}
