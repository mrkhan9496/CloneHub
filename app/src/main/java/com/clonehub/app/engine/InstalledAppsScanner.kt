package com.clonehub.app.engine

import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.graphics.drawable.Drawable
import android.util.LruCache
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Scans real installed apps with PackageManager.
 *
 * Results are cached in the ViewModel and only rescanned on an explicit
 * refresh, so the dashboard never rescans on every recomposition.
 * Icons are kept in a small LruCache keyed by package name.
 */
class InstalledAppsScanner(private val context: Context) {

    private val iconCache = LruCache<String, Drawable>(128)

    suspend fun scan(includeSystemApps: Boolean): List<InstalledApp> = withContext(Dispatchers.IO) {
        val pm = context.packageManager

        // Packages that can be launched from a home screen.
        val launcherIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val launcherByPackage: Map<String, String> = pm
            .queryIntentActivities(launcherIntent, PackageManager.MATCH_ALL)
            .groupBy { it.activityInfo.packageName }
            .mapValues { (_, list) -> list.first().activityInfo.name }

        val packages = try {
            pm.getInstalledPackages(PackageManager.GET_META_DATA)
        } catch (e: Exception) {
            emptyList()
        }

        packages.mapNotNull { pkg ->
            val info: ApplicationInfo = pkg.applicationInfo ?: return@mapNotNull null
            val isSystem = (info.flags and ApplicationInfo.FLAG_SYSTEM) != 0
            if (isSystem && !includeSystemApps && pkg.packageName !in launcherByPackage) {
                return@mapNotNull null
            }
            InstalledApp(
                packageName = pkg.packageName,
                label = pm.getApplicationLabel(info).toString(),
                isSystemApp = isSystem,
                hasLauncherActivity = pkg.packageName in launcherByPackage,
                launcherClassName = launcherByPackage[pkg.packageName],
                versionName = pkg.versionName,
                targetSdk = info.targetSdkVersion,
                category = info.category,
                firstInstallTime = pkg.firstInstallTime,
                lastUpdateTime = pkg.lastUpdateTime
            )
        }.sortedBy { it.label.lowercase() }
    }

    /** Icon for [packageName], cached. Returns null if the app is gone. */
    fun icon(packageName: String): Drawable? {
        iconCache.get(packageName)?.let { return it }
        return try {
            val drawable = context.packageManager.getApplicationIcon(packageName)
            iconCache.put(packageName, drawable)
            drawable
        } catch (e: PackageManager.NameNotFoundException) {
            null
        }
    }
}
