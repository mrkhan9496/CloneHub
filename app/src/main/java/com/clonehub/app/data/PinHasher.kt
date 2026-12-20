package com.clonehub.app.data

import java.security.MessageDigest
import java.security.SecureRandom

/**
 * Salted SHA-256 hashing for the optional CloneHub PIN.
 *
 * The PIN itself is never stored. Only a random salt and the hash are kept
 * in DataStore, so reading the preferences file does not reveal the PIN.
 * This is a local app lock, not account security: it stops casual opening
 * of CloneHub, it does not encrypt the cloned apps' data (Android's work
 * profile encryption does that).
 */
object PinHasher {

    fun newSalt(): String {
        val bytes = ByteArray(16)
        SecureRandom().nextBytes(bytes)
        return bytes.toHex()
    }

    fun hash(pin: String, saltHex: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
        digest.update(saltHex.toByteArray(Charsets.UTF_8))
        digest.update(pin.toByteArray(Charsets.UTF_8))
        return digest.digest().toHex()
    }

    fun verify(pin: String, saltHex: String, expectedHashHex: String): Boolean {
        if (saltHex.isEmpty() || expectedHashHex.isEmpty()) return false
        val actual = hash(pin, saltHex)
        // Constant-time comparison so timing does not leak the hash.
        return MessageDigest.isEqual(
            actual.toByteArray(Charsets.UTF_8),
            expectedHashHex.toByteArray(Charsets.UTF_8)
        )
    }

    private fun ByteArray.toHex(): String =
        joinToString("") { "%02x".format(it) }
}
