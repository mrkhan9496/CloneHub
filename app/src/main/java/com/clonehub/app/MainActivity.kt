package com.clonehub.app

import android.os.Bundle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import com.clonehub.app.data.CloneRecord
import com.clonehub.app.engine.InstalledApp
import com.clonehub.app.ui.screens.AppDetailScreen
import com.clonehub.app.ui.screens.AppsScreen
import com.clonehub.app.ui.screens.CloneDetailsScreen
import com.clonehub.app.ui.screens.DashboardScreen
import com.clonehub.app.ui.screens.MyClonesScreen
import com.clonehub.app.ui.screens.OnboardingScreen
import com.clonehub.app.ui.screens.PinLockScreen
import com.clonehub.app.ui.screens.SettingsPage
import com.clonehub.app.ui.screens.SettingsScreen
import com.clonehub.app.ui.screens.SplashScreen
import com.clonehub.app.ui.theme.CloneHubTheme
import com.clonehub.app.viewmodel.MainViewModel

// FragmentActivity (not ComponentActivity) so BiometricPrompt can attach.
class MainActivity : FragmentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { CloneHubRoot() }
    }
}

private sealed interface Screen {
    data object Dashboard : Screen
    data object Apps : Screen
    data object MyClones : Screen
    data class Settings(val page: SettingsPage = SettingsPage.HOME) : Screen
    data class AppDetail(val app: InstalledApp) : Screen
    data class CloneDetails(val packageName: String) : Screen
}

@Composable
private fun CloneHubRoot(vm: MainViewModel = viewModel()) {
    val settings by vm.settings.collectAsState()
    val state by vm.state.collectAsState()
    val clones by vm.clones.collectAsState()
    val context = LocalContext.current

    var splashDone by remember { mutableStateOf(false) }
    var unlocked by remember { mutableStateOf(false) }
    var screen by remember { mutableStateOf<Screen>(Screen.Dashboard) }
    val snackbar = remember { SnackbarHostState() }

    // Returning from Android provisioning / a clone / settings: re-check
    // the real state instead of trusting what we last saw.
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) vm.refresh()
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(state.message) {
        state.message?.let {
            snackbar.showSnackbar(it)
            vm.clearMessage()
        }
    }

    // Do NOT use rememberLauncherForActivityResult here. MainActivity is a
    // FragmentActivity (for BiometricPrompt), and FragmentActivity rejects
    // the ActivityResultRegistry-generated requestCode with
    // "Can only use lower 16 bits for requestCode" on real devices
    // (reported 2026-12-20). Provisioning needs no result: plain
    // startActivity starts Android's setup flow, and the ON_RESUME
    // observer above re-checks the real profile state on return.
    val startProvisioning: () -> Unit = {
        // Pre-check BEFORE opening Android setup. Blindly launching when
        // provisioning is not allowed (or a foreign work profile already
        // exists) only produces Android's generic "Can't set up device /
        // Contact your IT admin for help" dialog (reported 2026-12-20).
        val fresh = vm.freshWorkState()
        when {
            fresh.isProfileOwnerHere || fresh.cloneHubInWorkProfile ->
                vm.showMessage(fresh.diagnostic)
            !fresh.supportsManagedUsers || !fresh.provisioningHandlerFound ||
                fresh.foreignProfile || fresh.addProfileRestricted || !fresh.provisioningAllowed ->
                vm.showMessage(fresh.diagnostic)
            else -> try {
            context.startActivity(vm.provisioningIntent())
            vm.showMessage(
                "If Android created the work profile, a badged CloneHub icon now exists. " +
                    "Pick an app and tap Create clone; choose the badged CloneHub if asked."
            )
            } catch (e: Exception) {
                vm.showMessage("Android would not start work-profile setup on this device: ${e.message}")
            }
        }
        vm.refresh()
    }

    CloneHubTheme(darkTheme = settings.darkTheme) {
        when {
            !splashDone -> SplashScreen { splashDone = true }
            !settings.onboardingDone -> OnboardingScreen(vm) { /* settings flow flips the gate */ }
            settings.pinEnabled && !unlocked -> PinLockScreen(vm) { unlocked = true }
            else -> {
                val bottomSelected = when (screen) {
                    Screen.Dashboard -> 0
                    Screen.MyClones, is Screen.CloneDetails -> 1
                    Screen.Apps, is Screen.AppDetail -> 2
                    is Screen.Settings -> 3
                }
                BackHandler(enabled = screen !is Screen.Dashboard) {
                    screen = when (val s = screen) {
                        is Screen.Settings ->
                            if (s.page != SettingsPage.HOME) Screen.Settings() else Screen.Dashboard
                        is Screen.AppDetail -> Screen.Apps
                        is Screen.CloneDetails -> Screen.MyClones
                        else -> Screen.Dashboard
                    }
                }
                Scaffold(
                    snackbarHost = { SnackbarHost(snackbar) },
                    bottomBar = {
                        NavigationBar {
                            NavigationBarItem(
                                selected = bottomSelected == 0,
                                onClick = { screen = Screen.Dashboard },
                                icon = { Icon(Icons.Filled.Home, contentDescription = "Home") },
                                label = { Text("Home") }
                            )
                            NavigationBarItem(
                                selected = bottomSelected == 1,
                                onClick = { screen = Screen.MyClones },
                                icon = { Icon(Icons.Filled.ContentCopy, contentDescription = "My Clones") },
                                label = { Text("My Clones") }
                            )
                            NavigationBarItem(
                                selected = bottomSelected == 2,
                                onClick = { screen = Screen.Apps },
                                icon = { Icon(Icons.Filled.Apps, contentDescription = "Apps") },
                                label = { Text("Apps") }
                            )
                            NavigationBarItem(
                                selected = bottomSelected == 3,
                                onClick = { screen = Screen.Settings() },
                                icon = { Icon(Icons.Filled.Settings, contentDescription = "Settings") },
                                label = { Text("Settings") }
                            )
                        }
                    }
                ) { padding ->
                    androidx.compose.foundation.layout.Box(modifier = Modifier.padding(padding)) {
                        when (val s = screen) {
                            Screen.Dashboard -> DashboardScreen(
                                vm = vm,
                                onCloneNew = { screen = Screen.Apps },
                                onOpenClone = { screen = Screen.CloneDetails(it.packageName) },
                                onSetupProfile = startProvisioning
                            )
                            Screen.Apps -> AppsScreen(vm) { screen = Screen.AppDetail(it) }
                            Screen.MyClones -> MyClonesScreen(
                                vm = vm,
                                onCloneNew = { screen = Screen.Apps },
                                onOpenClone = { screen = Screen.CloneDetails(it.packageName) }
                            )
                            is Screen.Settings -> SettingsScreen(
                                vm = vm,
                                page = s.page,
                                onOpenPage = { screen = Screen.Settings(it) },
                                onBack = { screen = Screen.Settings() }
                            )
                            is Screen.AppDetail -> AppDetailScreen(
                                vm = vm,
                                app = s.app,
                                onBack = { screen = Screen.Apps },
                                onSetupProfile = startProvisioning,
                                onDone = { screen = Screen.MyClones }
                            )
                            is Screen.CloneDetails -> {
                                val clone: CloneRecord? =
                                    clones.firstOrNull { it.packageName == s.packageName }
                                if (clone == null) {
                                    // Record was removed while viewing it.
                                    LaunchedEffect(Unit) { screen = Screen.MyClones }
                                } else {
                                    CloneDetailsScreen(vm, clone) { screen = Screen.MyClones }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
