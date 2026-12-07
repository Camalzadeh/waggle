package com.jamalzadeh.waggle.domain.hive

import javax.crypto.KeyGenerator
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class AesGcmVaultTest {
    private val key = KeyGenerator.getInstance("AES").apply { init(256) }.generateKey()
    private val vault = AesGcmVault { key }

    @Test
    fun aSealedLoginOpensOnlyWithItsKey() {
        val sealed = vault.seal("hunter2")!!
        assertTrue("hunter2" !in sealed)
        assertNotEquals(sealed, vault.seal("hunter2"), "every seal uses a fresh IV")
        assertEquals("hunter2", vault.open(sealed))
        val otherKey = KeyGenerator.getInstance("AES").apply { init(256) }.generateKey()
        assertNull(AesGcmVault { otherKey }.open(sealed))
    }

    @Test
    fun aTamperedSealIsRejected() {
        val sealed = vault.seal("hunter2")!!
        val flipped = sealed.dropLast(3) + if (sealed[sealed.length - 3] == 'A') "B==" else "A=="
        assertNull(vault.open(flipped))
    }
}
