package com.clonehub.app.engine

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.clonehub.app.ui.theme.CloneHubTheme

/**
 * Landing screen for cross-profile enable/hide requests.
 *
 * When Android resolves the intent to the badged (work profile) copy,
 * this activity runs as profile owner and performs the real
 * DevicePolicyManager call. When it resolves to the personal copy
 * (no work profile yet, or the user picked the wrong CloneHub in the
 * chooser) it explains that instead of pretending the clone was made.
 */
class EnablePackageActivity : ComponentActivity() {

    companion object {
        const val ACTION_ENABLE = "com.clonehub.action.ENABLE_PACKAGE"
        const val ACTION_HIDE = "com.clonehub.action.HIDE_PACKAGE"
        const val EXTRA_PACKAGE = "com.clonehub.extra.PACKAGE"
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val packageName = intent?.getStringExtra(EXTRA_PACKAGE).orEmpty()
        val isHide = intent?.action == ACTION_HIDE
        val manager = WorkProfileManager(this)

        val result: Result<Unit> = when {
            packageName.isEmpty() ->
                Result.failure(IllegalStateException("No app was specified."))
            !manager.isProfileOwnerHere() ->
                Result.failure(
                    IllegalStateException(
                        "This opened in the personal profile, where Android does not allow installing clones. " +
                            "If Android showed a chooser, pick the badged CloneHub (the one with the briefcase badge). " +
                            "If there is no badged CloneHub yet, create the work profile from CloneHub's home screen first."
                    )
                )
            isHide -> manager.hidePackageHere(packageName)
            else -> manager.enablePackageHere(packageName)
        }

        setContent {
            CloneHubTheme(darkTheme = true) {
                Surface(modifier = Modifier.fillMaxSize()) {
                    ResultScreen(
                        packageName = packageName,
                        isHide = isHide,
                        result = result,
                        onDone = { finish() }
                    )
                }
            }
        }
    }
}

@Composable
private fun ResultScreen(
    packageName: String,
    isHide: Boolean,
    result: Result<Unit>,
    onDone: () -> Unit
) {
    val title = remember(result, isHide) {
        when {
            result.isSuccess && isHide -> "Clone removed"
            result.isSuccess -> "Clone ready"
            else -> "Could not finish"
        }
    }
    val body = remember(result, isHide, packageName) {
        result.fold(
            onSuccess = {
                if (isHide) {
                    "The clone of $packageName was hidden in the work profile. The original app and its data were not touched."
                } else {
                    "$packageName is now installed in the work profile with its own separate data. " +
                        "Open CloneHub and tap the clone to sign in with your second account."
                }
            },
            onFailure = { it.message ?: "Android refused the request." }
        )
    }
    Column(
        modifier = Modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.Center
    ) {
        Text(title, style = MaterialTheme.typography.headlineMedium)
        Text(body, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(vertical = 16.dp))
        Button(onClick = onDone) { Text("Done") }
    }
}
