package com.clonehub.app.ui.screens

import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import com.clonehub.app.viewmodel.MainViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun SplashScreen(onFinished: () -> Unit) {
    LaunchedEffect(Unit) {
        delay(700)
        onFinished()
    }
    Column(
        modifier = Modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.Center
    ) {
        Text("CloneHub", style = MaterialTheme.typography.displayMedium, color = MaterialTheme.colorScheme.primary)
        Text(
            "Original + Clone 1. Separate accounts, real isolation, no ads.",
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.padding(top = 8.dp)
        )
    }
}

@Composable
fun OnboardingScreen(vm: MainViewModel, onDone: () -> Unit) {
    var step by remember { mutableStateOf(0) }
    val pages = listOf(
        "Real clones, not shortcuts" to
            "CloneHub uses Android's managed work profile. A clone is the same signed app " +
            "installed into a separate profile with its own data and login.",
        "One clone per app" to
            "You get Original + Clone 1 for each supported app. CloneHub does not promise " +
            "unlimited clones, and it will tell you when an app is only partially supported.",
        "Private by design" to
            "No ads, no credential collection, no uploading your apps or data. " +
            "Removing the work profile removes every clone; originals stay untouched."
    )
    Column(
        modifier = Modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.Center
    ) {
        Text(pages[step].first, style = MaterialTheme.typography.headlineMedium)
        Text(pages[step].second, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(vertical = 16.dp))
        Button(
            onClick = {
                if (step < pages.lastIndex) step++
                else {
                    vm.setOnboardingDone()
                    onDone()
                }
            },
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(if (step < pages.lastIndex) "Next" else "Start using CloneHub")
        }
        if (step < pages.lastIndex) {
            Spacer(Modifier.height(8.dp))
            OutlinedButton(
                onClick = {
                    vm.setOnboardingDone()
                    onDone()
                },
                modifier = Modifier.fillMaxWidth()
            ) { Text("Skip") }
        }
    }
}

@Composable
fun PinLockScreen(vm: MainViewModel, onUnlocked: () -> Unit) {
    val settings by vm.settings.collectAsState()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var pin by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }

    fun tryBiometric() {
        val activity = context as? FragmentActivity ?: run {
            error = "Fingerprint is not available here. Use your PIN."
            return
        }
        val canAuth = BiometricManager.from(context)
            .canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_WEAK)
        if (canAuth != BiometricManager.BIOMETRIC_SUCCESS) {
            error = "Fingerprint is not set up on this device. Use your PIN."
            return
        }
        val prompt = BiometricPrompt(
            activity,
            ContextCompat.getMainExecutor(context),
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    onUnlocked()
                }

                override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                    error = "Fingerprint unlock cancelled. Use your PIN."
                }
            }
        )
        prompt.authenticate(
            BiometricPrompt.PromptInfo.Builder()
                .setTitle("Unlock CloneHub")
                .setSubtitle("Use your fingerprint")
                .setNegativeButtonText("Use PIN")
                .build()
        )
    }

    LaunchedEffect(settings.biometricEnabled) {
        if (settings.biometricEnabled) tryBiometric()
    }

    Column(
        modifier = Modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.Center
    ) {
        Text("CloneHub is locked", style = MaterialTheme.typography.headlineMedium)
        Text(
            "Enter your PIN to continue.",
            modifier = Modifier.padding(vertical = 12.dp),
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        OutlinedTextField(
            value = pin,
            onValueChange = { pin = it.filter { c -> c.isDigit() }.take(8) },
            label = { Text("PIN") },
            visualTransformation = PasswordVisualTransformation(),
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        error?.let {
            Text(it, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(top = 8.dp))
        }
        Spacer(Modifier.height(16.dp))
        Button(
            onClick = {
                scope.launch {
                    if (vm.verifyPin(pin)) onUnlocked()
                    else {
                        error = "Wrong PIN. Try again."
                        pin = ""
                    }
                }
            },
            modifier = Modifier.fillMaxWidth()
        ) { Text("Unlock") }
        if (settings.biometricEnabled) {
            Spacer(Modifier.height(8.dp))
            OutlinedButton(onClick = { tryBiometric() }, modifier = Modifier.fillMaxWidth()) {
                Text("Use fingerprint")
            }
        }
    }
}
