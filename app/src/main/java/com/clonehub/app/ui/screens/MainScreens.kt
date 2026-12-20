package com.clonehub.app.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.ui.platform.LocalContext
import com.clonehub.app.data.CloneRecord
import com.clonehub.app.engine.CompatibilityStatus
import com.clonehub.app.engine.InstalledApp
import com.clonehub.app.viewmodel.MainViewModel

@Composable
fun DashboardScreen(
    vm: MainViewModel,
    onCloneNew: () -> Unit,
    onOpenClone: (CloneRecord) -> Unit,
    onSetupProfile: () -> Unit
) {
    val state by vm.state.collectAsState()
    val clones by vm.clones.collectAsState()
    val activeClones = clones.filter { it.status == CloneRecord.STATUS_ACTIVE }
    val recent = clones.sortedByDescending { it.lastLaunchedAtMillis }
        .filter { it.lastLaunchedAtMillis > 0 }
        .take(5)

    LazyColumn(modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("CloneHub", style = MaterialTheme.typography.headlineMedium)
                    Text(
                        "One original + one real clone, separate accounts.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(onClick = { vm.refresh() }) {
                    Icon(Icons.Filled.Refresh, contentDescription = "Refresh")
                }
            }
            if (state.loading) {
                Row(modifier = Modifier.padding(vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(modifier = Modifier.width(20.dp).height(20.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Scanning installed apps…")
                }
            }
            Spacer(Modifier.height(16.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                StatCard("Installed apps", state.apps.size.toString(), Modifier.weight(1f))
                StatCard("Clones created", clones.size.toString(), Modifier.weight(1f))
            }
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                // Android does not let a normal app see other apps' running
                // processes, so this counts clones Android reports as
                // present in an unpaused work profile — labelled honestly.
                val ready = if (state.workState?.profileQuiet == true) 0 else activeClones.size
                StatCard("Clones ready to open", ready.toString(), Modifier.weight(1f))
                StatCard(
                    "Work profile",
                    when {
                        state.workState?.isProfileOwnerHere == true -> "Owner here"
                        state.workState?.profileExists == true && state.workState?.profileQuiet == true -> "Paused"
                        state.workState?.profileExists == true -> "Ready"
                        else -> "Not created"
                    },
                    Modifier.weight(1f)
                )
            }

            if (state.workState?.profileExists != true || state.workState?.foreignProfile == true) {
                Card(
                    modifier = Modifier.fillMaxWidth().padding(top = 16.dp),
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text("Set up the work profile first", style = MaterialTheme.typography.titleMedium)
                        Text(
                            state.workState?.diagnostic?.takeIf { it.isNotBlank() }
                                ?: ("Clones live in Android's managed work profile, with separate storage and logins. " +
                                "Android will ask you to confirm. A badged CloneHub icon will appear — that is normal."),
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.padding(vertical = 8.dp)
                        )
                        state.workState?.diagnosticReport?.takeIf { it.isNotBlank() }?.let { report ->
                            Text(
                                report,
                                fontSize = 16.sp,
                                lineHeight = 22.sp,
                                modifier = Modifier.padding(vertical = 8.dp)
                            )
                            val ctx = LocalContext.current
                            OutlinedButton(onClick = {
                                val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                cm.setPrimaryClip(ClipData.newPlainText("CloneHub diagnostic", report))
                                vm.showMessage("Diagnostic copy ho gaya. Screenshot bhi bhej sakte ho.")
                            }) { Text("Copy diagnostic report") }
                            Spacer(Modifier.height(8.dp))
                        }
                        Button(onClick = onSetupProfile) {
                            Text(
                                if (state.workState?.provisioningAllowed == true &&
                                    state.workState?.foreignProfile != true
                                ) "Create work profile" else "Work profile check karo"
                            )
                        }
                    }
                }
            }
            if (state.workState?.profileQuiet == true) {
                Card(
                    modifier = Modifier.fillMaxWidth().padding(top = 16.dp),
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text("Work profile is paused", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "Clones cannot open or receive notifications while paused.",
                            modifier = Modifier.padding(vertical = 8.dp)
                        )
                        Button(onClick = { vm.unpauseProfile() }) { Text("Unpause work profile") }
                    }
                }
            }

            SectionTitle("Quick access — clones")
            if (activeClones.isEmpty()) {
                Text(
                    "No active clones yet. Tap Clone new app, pick an app, and follow the steps.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        items(activeClones, key = { it.packageName }) { clone ->
            CloneRow(vm, clone, onClick = { onOpenClone(clone) }, onLaunch = { vm.launchClone(clone) })
        }
        item {
            if (recent.isNotEmpty()) {
                SectionTitle("Recently used")
            }
        }
        items(recent, key = { "recent-" + it.packageName }) { clone ->
            CloneRow(vm, clone, onClick = { onOpenClone(clone) }, onLaunch = { vm.launchClone(clone) })
        }
        item {
            Spacer(Modifier.height(16.dp))
            Button(onClick = onCloneNew, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Filled.Add, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Clone new application")
            }
            Spacer(Modifier.height(96.dp))
        }
    }
}

@Composable
fun CloneRow(vm: MainViewModel, clone: CloneRecord, onClick: () -> Unit, onLaunch: () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp).clickable { onClick() },
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            AppIcon(vm.iconFor(clone.packageName), clone.appLabel)
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(clone.instanceName, style = MaterialTheme.typography.titleMedium)
                Text(
                    when (clone.status) {
                        CloneRecord.STATUS_ACTIVE -> "Clone 1 • in work profile"
                        CloneRecord.STATUS_PENDING -> "Pending • finish the enable step, then refresh"
                        else -> "Not found in work profile • add it again"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            IconButton(onClick = onLaunch) {
                Icon(Icons.Filled.PlayArrow, contentDescription = "Launch clone")
            }
        }
    }
}

@Composable
fun AppsScreen(vm: MainViewModel, onPickApp: (InstalledApp) -> Unit) {
    val state by vm.state.collectAsState()
    var query by remember { mutableStateOf("") }
    val filtered = remember(state.apps, query) {
        if (query.isBlank()) state.apps
        else state.apps.filter {
            it.label.contains(query, ignoreCase = true) ||
                it.packageName.contains(query, ignoreCase = true)
        }
    }
    Column(modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        Text(
            "Installed apps",
            style = MaterialTheme.typography.headlineMedium,
            modifier = Modifier.padding(top = 16.dp)
        )
        Text(
            "Pick an app to check compatibility and create its clone.",
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            label = { Text("Search installed applications") },
            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp)
        )
        if (state.loading) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                CircularProgressIndicator(modifier = Modifier.width(20.dp).height(20.dp))
                Spacer(Modifier.width(8.dp))
                Text("Scanning…")
            }
        }
        LazyColumn {
            items(filtered, key = { it.packageName }) { app ->
                Card(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp)
                        .clickable { onPickApp(app) },
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                ) {
                    Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        AppIcon(vm.iconFor(app.packageName), app.label)
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(app.label, style = MaterialTheme.typography.titleMedium)
                            Text(
                                app.packageName + if (app.isSystemApp) " • system app" else "",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (app.packageName in state.workPackages) {
                            Text("Clone exists", color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
            }
            item { Spacer(Modifier.height(96.dp)) }
        }
    }
}

/** Compatibility + clone-creation workflow for one app. */
@Composable
fun AppDetailScreen(
    vm: MainViewModel,
    app: InstalledApp,
    onBack: () -> Unit,
    onSetupProfile: () -> Unit,
    onDone: () -> Unit
) {
    val state by vm.state.collectAsState()
    val result = remember(app, state.workState) { vm.compatibilityFor(app) }
    val alreadyCloned = app.packageName in state.workPackages

    LazyColumn(modifier = Modifier.fillMaxSize().padding(16.dp)) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                AppIcon(vm.iconFor(app.packageName), app.label, sizeDp = 64)
                Spacer(Modifier.width(16.dp))
                Column {
                    Text(app.label, style = MaterialTheme.typography.headlineSmall)
                    Text(app.packageName, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    app.versionName?.let { Text("Version $it", color = MaterialTheme.colorScheme.onSurfaceVariant) }
                }
            }
            SectionTitle("Compatibility")
            StatusChip(result.status)
            result.reasons.forEach { reason ->
                Text("• $reason", modifier = Modifier.padding(top = 6.dp))
            }

            SectionTitle("How cloning works here")
            Text(
                "1. Android creates a managed work profile (once).\n" +
                    "2. ${app.label} is installed into that profile — same signed app, separate data.\n" +
                    "3. You sign in to the clone with your second account.\n" +
                    "4. Original and clone run independently. Work-profile clones get a small badge on their icon.\n\n" +
                    "CloneHub gives Original + Clone 1. It does not promise unlimited clones, " +
                    "and it never modifies the app or bypasses its security checks."
            )

            Spacer(Modifier.height(24.dp))
            when {
                alreadyCloned -> {
                    Text("This app is already in the work profile.", color = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.height(8.dp))
                    Button(
                        onClick = { vm.createClone(app); onDone() },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("Add to My Clones") }
                }
                state.workState?.profileExists != true || state.workState?.foreignProfile == true -> {
                    Button(onClick = onSetupProfile, modifier = Modifier.fillMaxWidth()) {
                        Text(
                            if (state.workState?.provisioningAllowed == true &&
                                state.workState?.foreignProfile != true
                            ) "Step 1 — Create work profile" else "Work profile check karo"
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(
                        state.workState?.diagnostic?.takeIf { it.isNotBlank() }
                            ?: ("After Android finishes, come back here and tap Create clone. " +
                            "If Android shows a chooser, pick the badged CloneHub."),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                result.status == CompatibilityStatus.UNSUPPORTED -> {
                    Text(
                        "CloneHub will not pretend this app can be cloned on this device.",
                        color = MaterialTheme.colorScheme.error
                    )
                }
                else -> {
                    Button(
                        onClick = { vm.createClone(app); onDone() },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("Create clone (Clone 1)") }
                }
            }
            Spacer(Modifier.height(12.dp))
            OutlinedButton(onClick = { vm.launchOriginal(app.packageName) }, modifier = Modifier.fillMaxWidth()) {
                Text("Open original app")
            }
            Spacer(Modifier.height(12.dp))
            TextButton(onClick = onBack, modifier = Modifier.fillMaxWidth()) { Text("Back") }
            Spacer(Modifier.height(96.dp))
        }
    }
}

@Composable
fun MyClonesScreen(
    vm: MainViewModel,
    onCloneNew: () -> Unit,
    onOpenClone: (CloneRecord) -> Unit
) {
    val clones by vm.clones.collectAsState()
    Column(modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text("My Clones", style = MaterialTheme.typography.headlineMedium)
                Text(
                    "Original app stays untouched. Removing a clone only hides the work-profile copy.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            IconButton(onClick = { vm.refresh() }) {
                Icon(Icons.Filled.Refresh, contentDescription = "Refresh clone status")
            }
        }
        if (clones.isEmpty()) {
            Text(
                "No clones yet.",
                modifier = Modifier.padding(top = 24.dp),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        LazyColumn {
            items(clones, key = { it.packageName }) { clone ->
                CloneRow(vm, clone, onClick = { onOpenClone(clone) }, onLaunch = { vm.launchClone(clone) })
            }
            item {
                Spacer(Modifier.height(16.dp))
                Button(onClick = onCloneNew, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Filled.Add, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Clone new application")
                }
                Spacer(Modifier.height(96.dp))
            }
        }
    }
}

@Composable
fun CloneDetailsScreen(vm: MainViewModel, clone: CloneRecord, onBack: () -> Unit) {
    val settings by vm.settings.collectAsState()
    var renameText by remember(clone.packageName) { mutableStateOf(clone.instanceName) }
    var showRemoveConfirm by remember { mutableStateOf(false) }
    var originalStorage by remember { mutableStateOf<Long?>(null) }
    var cloneStorage by remember { mutableStateOf<Long?>(null) }
    var storageLoaded by remember { mutableStateOf(false) }

    LaunchedEffect(clone.packageName) {
        originalStorage = vm.storageBytes(clone.packageName, inWorkProfile = false)
        cloneStorage = vm.storageBytes(clone.packageName, inWorkProfile = true)
        storageLoaded = true
    }

    LazyColumn(modifier = Modifier.fillMaxSize().padding(16.dp)) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                AppIcon(vm.iconFor(clone.packageName), clone.appLabel, sizeDp = 64)
                Spacer(Modifier.width(16.dp))
                Column {
                    Text(clone.instanceName, style = MaterialTheme.typography.headlineSmall)
                    Text(clone.packageName, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(
                        "Status: ${clone.status.lowercase()}",
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            SectionTitle("Rename instance")
            OutlinedTextField(
                value = renameText,
                onValueChange = { renameText = it },
                label = { Text("Instance name") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(8.dp))
            Button(
                onClick = { vm.renameClone(clone, renameText); vm.showMessage("Renamed to $renameText") },
                modifier = Modifier.fillMaxWidth()
            ) { Text("Save name") }

            SectionTitle("Storage")
            Text("Original app: ${if (storageLoaded) formatBytes(originalStorage) else "Checking…"}")
            Text(
                "Clone (work profile): ${if (storageLoaded) formatBytes(cloneStorage) else "Checking…"}" +
                    if (storageLoaded && cloneStorage == null) " — Android often blocks reading another profile's storage." else ""
            )

            SectionTitle("Actions")
            Button(onClick = { vm.launchClone(clone) }, modifier = Modifier.fillMaxWidth()) {
                Text("Launch clone")
            }
            Spacer(Modifier.height(8.dp))
            OutlinedButton(onClick = { vm.launchOriginal(clone.packageName) }, modifier = Modifier.fillMaxWidth()) {
                Text("Launch original")
            }
            Spacer(Modifier.height(8.dp))
            OutlinedButton(
                onClick = {
                    val app = vm.state.value.apps.firstOrNull { it.packageName == clone.packageName }
                    if (app != null) vm.createClone(app)
                    else vm.showMessage("Original app not found in the installed list. Refresh and try again.")
                },
                modifier = Modifier.fillMaxWidth()
            ) { Text("Re-add / repair clone") }
            Spacer(Modifier.height(8.dp))
            OutlinedButton(
                onClick = {
                    if (settings.confirmBeforeRemove) showRemoveConfirm = true
                    else { vm.removeClone(clone); onBack() }
                },
                modifier = Modifier.fillMaxWidth()
            ) { Text("Remove clone") }
            Spacer(Modifier.height(12.dp))
            TextButton(onClick = onBack, modifier = Modifier.fillMaxWidth()) { Text("Back") }
            Spacer(Modifier.height(96.dp))
        }
    }

    if (showRemoveConfirm) {
        AlertDialog(
            onDismissRequest = { showRemoveConfirm = false },
            title = { Text("Remove this clone?") },
            text = {
                Text(
                    "The work-profile copy of ${clone.appLabel} will be hidden and its CloneHub record deleted. " +
                        "The original app and its data will not be touched. " +
                        "Data inside the clone may be lost when Android later removes hidden profile apps."
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    showRemoveConfirm = false
                    vm.removeClone(clone)
                    onBack()
                }) { Text("Remove clone") }
            },
            dismissButton = {
                TextButton(onClick = { showRemoveConfirm = false }) { Text("Cancel") }
            }
        )
    }
}
