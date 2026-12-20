package com.clonehub.app.admin

import android.app.admin.DeviceAdminReceiver
import android.app.admin.DevicePolicyManager
import android.content.Context
import android.content.Intent
import com.clonehub.app.engine.WorkProfileManager

/**
 * Profile-owner receiver.
 *
 * Android runs this in the managed profile right after provisioning.
 * We enable the profile, name it, and register the cross-profile intent
 * filters that let the personal-profile CloneHub ask this copy to
 * install/enable clone apps.
 */
class CloneHubDeviceAdminReceiver : DeviceAdminReceiver() {

    override fun onProfileProvisioningComplete(context: Context, intent: Intent) {
        super.onProfileProvisioningComplete(context, intent)
        finishSetup(context)
    }

    override fun onEnabled(context: Context, intent: Intent) {
        super.onEnabled(context, intent)
        finishSetup(context)
    }

    private fun finishSetup(context: Context) {
        val manager = WorkProfileManager(context)
        if (!manager.isProfileOwnerHere()) return
        val dpm = context.getSystemService(DevicePolicyManager::class.java)
        try {
            dpm.setProfileName(manager.adminComponent, "CloneHub")
        } catch (e: Exception) {
            // Name is cosmetic; enabling the profile below matters.
        }
        try {
            dpm.setProfileEnabled(manager.adminComponent)
        } catch (e: Exception) {
            // Already enabled on some manufacturers' builds.
        }
        manager.registerCrossProfileFilters()
    }
}
