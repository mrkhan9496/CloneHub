package com.clonehub.app

import com.clonehub.app.engine.CompatibilityChecker
import com.clonehub.app.engine.CompatibilityStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CompatibilityCheckerTest {

    private fun evaluate(
        isSelf: Boolean = false,
        hasLauncher: Boolean = true,
        isSystem: Boolean = false,
        isGame: Boolean = false,
        profileExists: Boolean = true,
        provisioningAllowed: Boolean = true,
        profileQuiet: Boolean = false
    ) = CompatibilityChecker.evaluate(
        packageName = "com.example.app",
        isSelf = isSelf,
        hasLauncherActivity = hasLauncher,
        isSystemApp = isSystem,
        isGame = isGame,
        profileExists = profileExists,
        provisioningAllowed = provisioningAllowed,
        profileQuiet = profileQuiet
    )

    @Test
    fun `normal launcher app with profile is supported`() {
        val result = evaluate()
        assertEquals(CompatibilityStatus.SUPPORTED, result.status)
        assertTrue(result.reasons.isNotEmpty())
    }

    @Test
    fun `clonehub cannot clone itself`() {
        assertEquals(CompatibilityStatus.UNSUPPORTED, evaluate(isSelf = true).status)
    }

    @Test
    fun `no profile and provisioning blocked is unsupported`() {
        val result = evaluate(profileExists = false, provisioningAllowed = false)
        assertEquals(CompatibilityStatus.UNSUPPORTED, result.status)
    }

    @Test
    fun `no profile but provisioning allowed is still supported with setup reason`() {
        val result = evaluate(profileExists = false, provisioningAllowed = true)
        assertEquals(CompatibilityStatus.SUPPORTED, result.status)
        assertTrue(result.reasons.any { it.contains("work profile will be created") })
    }

    @Test
    fun `system app is partial`() {
        assertEquals(CompatibilityStatus.PARTIAL, evaluate(isSystem = true).status)
    }

    @Test
    fun `app without launcher entry is partial`() {
        assertEquals(CompatibilityStatus.PARTIAL, evaluate(hasLauncher = false).status)
    }

    @Test
    fun `game is partial with data warning`() {
        val result = evaluate(isGame = true)
        assertEquals(CompatibilityStatus.PARTIAL, result.status)
        assertTrue(result.reasons.any { it.contains("downloaded again") })
    }

    @Test
    fun `quiet profile is mentioned in reasons`() {
        val result = evaluate(profileQuiet = true)
        assertTrue(result.reasons.any { it.contains("paused") })
    }
}
