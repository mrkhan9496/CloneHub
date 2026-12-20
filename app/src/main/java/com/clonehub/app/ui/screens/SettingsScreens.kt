package com.clonehub.app.ui.screens

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.core.app.ActivityCompat
import com.clonehub.app.viewmodel.MainViewModel
import kotlinx.coroutines.launch

enum class SettingsPage { HOME, NOTIFICATIONS, PRIVACY, STORAGE, PERFORMANCE, GENERAL, ABOUT }

/** Must stay < 65536: FragmentActivity only allows the lower 16 bits. */
private const val REQUEST_POST_NOTIFICATIONS = 1002

@Composable
fun SettingsScreen(
    vm: MainViewModel,
    page: SettingsPage,
    onOpenPage: (SettingsPage) -> Unit,
    onBack: () -> Unit
) {
    when (page) {
        SettingsPage.HOME -> SettingsHome(onOpenPage)
        SettingsPage.NOTIFICATIONS -> NotificationsSettings(vm, onBack)
        SettingsPage.PRIVACY -> PrivacySettings(vm, onBack)
        SettingsPage.STORAGE -> StorageManager(vm, onBack)
        SettingsPage.PERFORMANCE -> PerformanceSettings(vm, onBack)
        SettingsPage.GENERAL -> GeneralSettings(vm, onBack)
        SettingsPage.ABOUT -> AboutScreen(onBack)
    }
}

@Composable
private fun SettingsHome(onOpenPage: (SettingsPage) -> Unit) {
    val entries = listOf(
        SettingsPage.NOTIFICATIONS to ("Notifications" to "Clone alerts, permissions and battery restrictions"),
        SettingsPage.PRIVACY to ("Privacy and Security" to "PIN lock, fingerprint and permission transparency"),
        SettingsPage.STORAGE to ("Storage Manager" to "Real storage used by originals and clones"),
        SettingsPage.PERFORMANCE to ("Performance" to "Scanning, caching and smoothness"),
        SettingsPage.GENERAL to ("General Settings" to "Theme and app list options"),
        SettingsPage.ABOUT to ("About CloneHub" to "How cloning works and its limits")
    )
    LazyColumn(modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        item {
            Text(
                "Settings",
                style = MaterialTheme.typography.headlineMedium,
                modifier = Modifier.padding(top = 16.dp, bottom = 8.dp)
            )
        }
        items(entries) { (page, text) ->
            Card(
                modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp).clickable { onOpenPage(page) },
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(text.first, style = MaterialTheme.typography.titleMedium)
                    Text(text.second, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        item { Spacer(Modifier.height(96.dp)) }
    }
}

@Composable
private fun PageScaffold(title: String, onBack: () -> Unit, content: @Composable () -> Unit) {
    LazyColumn(modifier = Modifier.fillMaxSize().padding(16.dp)) {
        item {
            Text(title, style = MaterialTheme.typography.headlineMedium)
            Spacer(Modifier.height(12.dp))
            content()
            Spacer(Modifier.height(16.dp))
            TextButton(onClick = onBack, modifier = Modifier.fillMaxWidth()) { Text("Back") }
            Spacer(Modifier.height(96.dp))
        }
    }
}

@Composable
private fun ToggleRow(title: String, subtitle: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(subtitle, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
        }
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

@Composable
fun NotificationsSettings(vm: MainViewModel, onBack: () -> Unit) {
    val context = LocalContext.current
    val settings by vm.settings.collectAsState()
    // Explicit low requestCode (< 65536). Do NOT use
    // rememberLauncherForActivityResult: MainActivity is a FragmentActivity,
    // which rejects the ActivityResultRegistry-generated requestCode with
    // "Can only use lower 16 bits for requestCode" on real devices.
    val requestNotificationPermission: () -> Unit = {
        val activity = context as? Activity
        if (activity == null) {
            vm.showMessage("Could not request notification permission from this screen.")
        } else {
            ActivityCompat.requestPermissions(
                activity,
                arrayOf(Manifest.permission.POST_NOTIFICATIONS),
                REQUEST_POST_NOTIFICATIONS
            )
        }
    }

    PageScaffold("Notifications", onBack) {
        Text(
            "Each clone is a real app in the work profile, so its notifications come from that app " +
                "and are badged by Android. CloneHub cannot guarantee notifications: the cloned app, " +
                "Android battery rules and your manufacturer's battery saver can all delay or block them."
        )
        SectionTitle("CloneHub notifications")
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            Button(
                onClick = requestNotificationPermission,
                modifier = Modifier.fillMaxWidth()
            ) { Text("Allow CloneHub notifications") }
            Spacer(Modifier.height(8.dp))
        }
        OutlinedButton(
            onClick = {
                val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                    putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                }
                runCatching { context.startActivity(intent) }
                    .onFailure { vm.showMessage("Could not open notification settings: ${it.message}") }
            },
            modifier = Modifier.fillMaxWidth()
        ) { Text("Open CloneHub notification settings") }

        SectionTitle("Battery restrictions")
        Text(
            "If clone messages arrive late, check battery optimisation for the cloned app " +
                "and for CloneHub. Some manufacturers (Xiaomi, Oppo, Vivo, Samsung) add extra " +
                "background limits in their own settings apps."
        )
        Spacer(Modifier.height(8.dp))
        OutlinedButton(
            onClick = {
                val intent = Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
                runCatching { context.startActivity(intent) }
                    .onFailure { vm.showMessage("Could not open battery settings: ${it.message}") }
            },
            modifier = Modifier.fillMaxWidth()
        ) { Text("Open battery optimisation settings") }

        ToggleRow(
            title = "I understand notifications are not guaranteed",
            subtitle = "Saved so CloneHub does not keep warning you.",
            checked = settings.cloneNotificationsHintShown,
            onChange = { if (it) vm.setNotificationsHintShown() }
        )
    }
}

@Composable
fun PrivacySettings(vm: MainViewModel, onBack: () -> Unit) {
    val settings by vm.settings.collectAsState()
    val scope = rememberCoroutineScope()
    var pin by remember { mutableStateOf("") }
    var confirmPin by remember { mutableStateOf("") }

    PageScaffold("Privacy and Security", onBack) {
        Text(
            "CloneHub collects no account credentials, uploads no APKs or app data, " +
                "and has no ads or advertising SDKs. Cloned apps keep their data inside " +
                "Android's work profile, encrypted by Android."
        )

        SectionTitle("PIN lock")
        if (settings.pinEnabled) {
            Text("PIN lock is ON. You will be asked for it when CloneHub opens.")
            Spacer(Modifier.height(8.dp))
            ToggleRow(
                title = "Fingerprint unlock",
                subtitle = "Use fingerprint instead of typing the PIN, where the device supports it.",
                checked = settings.biometricEnabled,
                onChange = { vm.setBiometricEnabled(it) }
            )
            OutlinedButton(
                onClick = { scope.launch { vm.clearPin(); vm.showMessage("PIN lock removed.") } },
                modifier = Modifier.fillMaxWidth()
            ) { Text("Remove PIN") }
        } else {
            Text("Set a 4–8 digit PIN. Only a salted hash is stored, never the PIN itself.")
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = pin,
                onValueChange = { pin = it.filter { c -> c.isDigit() }.take(8) },
                label = { Text("New PIN") },
                visualTransformation = PasswordVisualTransformation(),
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = confirmPin,
                onValueChange = { confirmPin = it.filter { c -> c.isDigit() }.take(8) },
                label = { Text("Confirm PIN") },
                visualTransformation = PasswordVisualTransformation(),
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(8.dp))
            Button(
                onClick = {
                    when {
                        pin.length < 4 -> vm.showMessage("PIN must be at least 4 digits.")
                        pin != confirmPin -> vm.showMessage("PINs do not match.")
                        else -> scope.launch {
                            vm.setPin(pin)
                            pin = ""; confirmPin = ""
                            vm.showMessage("PIN lock is now ON.")
                        }
                    }
                },
                modifier = Modifier.fillMaxWidth()
            ) { Text("Set PIN") }
        }

        SectionTitle("Permissions CloneHub uses")
        Text(
            "• List installed apps — only so you can pick an app to clone. The list stays on your phone.\n" +
                "• Notifications — only for CloneHub's own messages, if you allow it.\n" +
                "• Fingerprint — only to unlock CloneHub, if you turn it on.\n" +
                "• Work profile (profile owner) — only to install/enable apps inside CloneHub's own work profile.\n\n" +
                "CloneHub does not bypass banking-app protections, secure-screen flags, or any app's security checks. " +
                "If an app refuses to run in a work profile, CloneHub reports that instead of forcing it."
        )
    }
}

@Composable
fun StorageManager(vm: MainViewModel, onBack: () -> Unit) {
    val context = LocalContext.current
    val clones by vm.clones.collectAsState()
    var sizes by remember { mutableStateOf<Map<String, Pair<Long?, Long?>>>(emptyMap()) }

    LaunchedEffect(clones) {
        sizes = clones.associate { clone ->
            clone.packageName to (
                vm.storageBytes(clone.packageName, inWorkProfile = false) to
                    vm.storageBytes(clone.packageName, inWorkProfile = true)
                )
        }
    }

    PageScaffold("Storage Manager", onBack) {
        Text(
            "Real sizes from Android's storage stats. Android often blocks reading " +
                "another profile's storage, so a clone size may show as not available — " +
                "that is Android protecting the profile, not missing data."
        )
        Spacer(Modifier.height(8.dp))
        OutlinedButton(
            onClick = {
                runCatching { context.startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)) }
                    .onFailure { vm.showMessage("Could not open Usage Access settings: ${it.message}") }
            },
            modifier = Modifier.fillMaxWidth()
        ) { Text("Allow Usage Access for real sizes") }
        if (clones.isEmpty()) {
            Text("No clones yet.", modifier = Modifier.padding(top = 16.dp))
        }
        clones.forEach { clone ->
            val (original, cloneSize) = sizes[clone.packageName] ?: (null to null)
            Card(
                modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(clone.instanceName, style = MaterialTheme.typography.titleMedium)
                    Text("Original: ${formatBytes(original)}")
                    Text("Clone: ${formatBytes(cloneSize)}")
                }
            }
        }
    }
}

@Composable
fun PerformanceSettings(vm: MainViewModel, onBack: () -> Unit) {
    val state by vm.state.collectAsState()
    PageScaffold("Performance", onBack) {
        Text(
            "CloneHub is built to stay light:\n" +
                "• Installed apps are scanned once and cached; use Refresh to rescan.\n" +
                "• App icons are kept in a small memory cache.\n" +
                "• No background service runs when CloneHub is closed.\n" +
                "• Clone apps run as real Android apps, so their speed is the app's own speed.\n\n" +
                "Currently cached: ${state.apps.size} installed apps."
        )
        Spacer(Modifier.height(12.dp))
        Button(onClick = { vm.refresh() }, modifier = Modifier.fillMaxWidth()) {
            Text("Rescan installed apps now")
        }
        SectionTitle("If clones feel slow")
        Text(
            "Check that the work profile is not paused, that battery saver is not restricting " +
                "the cloned app, and that the phone has free storage. Large games download their " +
                "data again inside the clone, which can take time and space."
        )
    }
}

@Composable
fun GeneralSettings(vm: MainViewModel, onBack: () -> Unit) {
    val settings by vm.settings.collectAsState()
    PageScaffold("General Settings", onBack) {
        ToggleRow(
            title = "Dark theme",
            subtitle = "Deep charcoal with emerald and gold. Turn off for light theme.",
            checked = settings.darkTheme,
            onChange = { vm.setDarkTheme(it) }
        )
        ToggleRow(
            title = "Show system apps",
            subtitle = "Include system apps without launcher icons in the Apps list.",
            checked = settings.showSystemApps,
            onChange = { vm.setShowSystemApps(it) }
        )
        ToggleRow(
            title = "Confirm before removing a clone",
            subtitle = "Ask before hiding a clone in the work profile.",
            checked = settings.confirmBeforeRemove,
            onChange = { vm.setConfirmBeforeRemove(it) }
        )
    }
}

@Composable
fun AboutScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    PageScaffold("About CloneHub", onBack) {
        Text("CloneHub 1.0.0 — ad-free universal app cloner.", style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(8.dp))
        Text(
            "How it works: CloneHub uses Android's managed work profile. " +
                "Each supported app gets one real clone (Original + Clone 1) with separate " +
                "storage, accounts and notifications badging.\n\n" +
                "What it does not do: unlimited clones, modified APKs, virtualised app " +
                "containers, bypassing banking or Play Integrity checks, collecting " +
                "credentials, or uploading your apps or data anywhere.\n\n" +
                "Removing the work profile (Android Settings → Accounts / Work profile) " +
                "removes every clone and its data. The original apps stay."
        )
        Spacer(Modifier.height(12.dp))
        OutlinedButton(
            onClick = {
                val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                    data = Uri.parse("package:${context.packageName}")
                }
                runCatching { context.startActivity(intent) }
            },
            modifier = Modifier.fillMaxWidth()
        ) { Text("Open CloneHub in Android Settings") }
    }
}
