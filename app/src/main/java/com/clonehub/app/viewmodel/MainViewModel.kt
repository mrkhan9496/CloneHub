package com.clonehub.app.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.clonehub.app.CloneHubApp
import com.clonehub.app.data.CloneHubSettings
import com.clonehub.app.data.CloneRecord
import com.clonehub.app.engine.CompatibilityChecker
import com.clonehub.app.engine.CompatibilityResult
import com.clonehub.app.engine.InstalledApp
import com.clonehub.app.engine.WorkProfileState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class UiState(
    val loading: Boolean = true,
    val apps: List<InstalledApp> = emptyList(),
    val workState: WorkProfileState? = null,
    val workPackages: Set<String> = emptySet(),
    val message: String? = null
)

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as CloneHubApp
    private val dao = app.database.cloneDao()

    private val _state = MutableStateFlow(UiState())
    val state: StateFlow<UiState> = _state.asStateFlow()

    val clones: StateFlow<List<CloneRecord>> = dao.observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val settings: StateFlow<CloneHubSettings> = app.preferences.settings
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), CloneHubSettings())

    init {
        refresh()
    }

    /** Rescan installed apps and re-check the work profile. Called on
     *  start, on explicit refresh, and when returning to the app — never
     *  on every recomposition. */
    fun refresh() {
        viewModelScope.launch {
            _state.update { it.copy(loading = true) }
            val showSystem = settings.value.showSystemApps
            val apps = app.scanner.scan(includeSystemApps = showSystem)
            val workState = withContext(Dispatchers.IO) { app.workProfile.state() }
            val workPackages = withContext(Dispatchers.IO) { app.workProfile.workProfilePackages() }
            _state.update {
                it.copy(
                    loading = false,
                    apps = apps,
                    workState = workState,
                    workPackages = workPackages
                )
            }
            reconcileCloneStatuses(workPackages, workState)
        }
    }

    /** Keep Room records honest against what Android actually shows. */
    private fun reconcileCloneStatuses(workPackages: Set<String>, workState: WorkProfileState) {
        viewModelScope.launch(Dispatchers.IO) {
            clones.value.forEach { record ->
                val actual = when {
                    record.packageName in workPackages -> CloneRecord.STATUS_ACTIVE
                    workState.profileExists -> CloneRecord.STATUS_MISSING
                    else -> CloneRecord.STATUS_PENDING
                }
                if (actual != record.status) {
                    dao.update(record.copy(status = actual))
                }
            }
        }
    }

    fun compatibilityFor(installed: InstalledApp): CompatibilityResult {
        val workState = state.value.workState
            ?: WorkProfileState(false, -1, false, false, false)
        return CompatibilityChecker.check(installed, workState, app.packageName)
    }

    fun iconFor(packageName: String) = app.scanner.icon(packageName)

    /**
     * Create a clone: record the intent, then ask Android (via the
     * profile-owner copy) to install the app into the work profile.
     * The record stays PENDING until a refresh actually sees the app in
     * the profile — CloneHub never claims a clone exists before then.
     */
    fun createClone(installed: InstalledApp) {
        viewModelScope.launch {
            val existing = withContext(Dispatchers.IO) { dao.find(installed.packageName) }
            val record = CloneRecord(
                packageName = installed.packageName,
                appLabel = installed.label,
                instanceName = existing?.instanceName ?: "${installed.label} — Clone 1",
                status = if (installed.packageName in state.value.workPackages) {
                    CloneRecord.STATUS_ACTIVE
                } else {
                    CloneRecord.STATUS_PENDING
                },
                createdAtMillis = existing?.createdAtMillis ?: System.currentTimeMillis(),
                lastLaunchedAtMillis = existing?.lastLaunchedAtMillis ?: 0L
            )
            withContext(Dispatchers.IO) { dao.upsert(record) }

            if (record.status == CloneRecord.STATUS_ACTIVE) {
                showMessage("${installed.label} is already in the work profile. Tap it in My Clones to open the clone.")
                return@launch
            }
            val result = withContext(Dispatchers.IO) {
                app.workProfile.requestEnableClone(installed.packageName)
            }
            result.fold(
                onSuccess = {
                    showMessage(
                        "Enable request sent for ${installed.label}. If Android asks which CloneHub to use, " +
                            "pick the badged one. Then pull to refresh My Clones."
                    )
                },
                onFailure = { showMessage(it.message ?: "Could not start clone creation.") }
            )
        }
    }

    fun launchClone(record: CloneRecord) {
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                app.workProfile.launchClone(record.packageName)
            }
            result.fold(
                onSuccess = {
                    withContext(Dispatchers.IO) {
                        dao.update(record.copy(lastLaunchedAtMillis = System.currentTimeMillis()))
                    }
                },
                onFailure = { showMessage(it.message ?: "Could not open the clone.") }
            )
        }
    }

    fun launchOriginal(packageName: String) {
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) { app.workProfile.launchOriginal(packageName) }
            result.onFailure { showMessage(it.message ?: "Could not open the original app.") }
        }
    }

    fun renameClone(record: CloneRecord, newName: String) {
        if (newName.isBlank()) return
        viewModelScope.launch(Dispatchers.IO) {
            dao.update(record.copy(instanceName = newName.trim()))
        }
    }

    /** Remove = hide in work profile + delete our record. Original stays. */
    fun removeClone(record: CloneRecord) {
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                app.workProfile.requestRemoveClone(record.packageName)
            }
            withContext(Dispatchers.IO) { dao.delete(record.packageName) }
            result.fold(
                onSuccess = {
                    showMessage("Clone removed. The original ${record.appLabel} was not touched. If Android asks which CloneHub to use, pick the badged one.")
                },
                onFailure = {
                    showMessage("Clone record deleted, but Android did not hide the work-profile copy: ${it.message}")
                }
            )
            refresh()
        }
    }

    fun unpauseProfile() {
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) { app.workProfile.requestUnpauseProfile() }
            result.fold(
                onSuccess = { showMessage("Work profile unpaused."); refresh() },
                onFailure = { showMessage(it.message ?: "Could not unpause the work profile.") }
            )
        }
    }

    suspend fun storageBytes(packageName: String, inWorkProfile: Boolean): Long? =
        withContext(Dispatchers.IO) { app.workProfile.storageBytes(packageName, inWorkProfile) }

    fun provisioningIntent() = app.workProfile.provisioningIntent()

    /** Fresh (not cached) work-profile state for the provisioning gate. */
    fun freshWorkState() = app.workProfile.state()

    // --- settings passthroughs ---
    fun setOnboardingDone() = viewModelScope.launch { app.preferences.setOnboardingDone(true) }
    fun setDarkTheme(dark: Boolean) = viewModelScope.launch { app.preferences.setDarkTheme(dark) }
    fun setShowSystemApps(show: Boolean) = viewModelScope.launch {
        app.preferences.setShowSystemApps(show)
        refresh()
    }
    fun setConfirmBeforeRemove(confirm: Boolean) =
        viewModelScope.launch { app.preferences.setConfirmBeforeRemove(confirm) }
    fun setBiometricEnabled(enabled: Boolean) =
        viewModelScope.launch { app.preferences.setBiometricEnabled(enabled) }
    fun setNotificationsHintShown() =
        viewModelScope.launch { app.preferences.setNotificationsHintShown(true) }

    suspend fun setPin(pin: String) = app.preferences.setPin(pin)
    suspend fun clearPin() = app.preferences.clearPin()
    suspend fun verifyPin(pin: String): Boolean = app.preferences.verifyPin(pin)

    fun showMessage(text: String) = _state.update { it.copy(message = text) }
    fun clearMessage() = _state.update { it.copy(message = null) }
}
