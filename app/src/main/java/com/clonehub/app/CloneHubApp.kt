package com.clonehub.app

import android.app.Application
import androidx.room.Room
import com.clonehub.app.data.CloneHubDatabase
import com.clonehub.app.data.PreferencesRepository
import com.clonehub.app.engine.InstalledAppsScanner
import com.clonehub.app.engine.WorkProfileManager

/**
 * Manual dependency wiring. The app is small enough that a DI framework
 * would add build time and complexity without benefit.
 */
class CloneHubApp : Application() {

    val database: CloneHubDatabase by lazy {
        Room.databaseBuilder(this, CloneHubDatabase::class.java, "clonehub.db")
            .fallbackToDestructiveMigration()
            .build()
    }
    val preferences: PreferencesRepository by lazy { PreferencesRepository(this) }
    val scanner: InstalledAppsScanner by lazy { InstalledAppsScanner(this) }
    val workProfile: WorkProfileManager by lazy { WorkProfileManager(this) }
}
