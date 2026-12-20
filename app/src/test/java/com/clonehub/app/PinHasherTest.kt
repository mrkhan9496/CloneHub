package com.clonehub.app

import com.clonehub.app.data.PinHasher
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PinHasherTest {

    @Test
    fun `correct pin verifies`() {
        val salt = PinHasher.newSalt()
        val hash = PinHasher.hash("1234", salt)
        assertTrue(PinHasher.verify("1234", salt, hash))
    }

    @Test
    fun `wrong pin does not verify`() {
        val salt = PinHasher.newSalt()
        val hash = PinHasher.hash("1234", salt)
        assertFalse(PinHasher.verify("9999", salt, hash))
    }

    @Test
    fun `same pin with different salts hashes differently`() {
        val hashA = PinHasher.hash("1234", PinHasher.newSalt())
        val hashB = PinHasher.hash("1234", PinHasher.newSalt())
        assertNotEquals(hashA, hashB)
    }

    @Test
    fun `hash is deterministic for same pin and salt`() {
        val salt = PinHasher.newSalt()
        assertEquals(PinHasher.hash("5678", salt), PinHasher.hash("5678", salt))
    }

    @Test
    fun `empty stored values never verify`() {
        assertFalse(PinHasher.verify("1234", "", ""))
    }
}
