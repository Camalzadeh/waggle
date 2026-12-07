package com.jamalzadeh.waggle.domain.guard

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class SecretMaskTest {

    @Test
    fun hidesTheUsualSecrets() {
        val cases = mapOf(
            "app --password hunter22 --port 80" to "hunter22",
            "DATABASE_URL=postgres://app:s3cretpw@db:5432/shop" to "s3cretpw",
            "api_key=abcd1234efgh" to "abcd1234efgh",
            """{"token": "tok_9f8e7d6c5b"}""" to "tok_9f8e7d6c5b",
            "Authorization: Bearer eyJhbGciOiJIUzI1NiJ9.eyJzdWIiOiIxMjM0NTY3ODkwIn0.c2lnbmF0dXJlc2ln" to "eyJhbGci",
            "key AKIAABCDEFGHIJKLMNOP used" to "AKIAABCDEFGHIJKLMNOP",
            // Fake token, assembled at runtime so secret scanners do not mistake the test for a leak.
            "bot 123456789:" + "AA" + "Fake".repeat(8) + "x ok" to "AAFakeFake",
            "export GROQ=gsk_abcdefghijklmnopqrstuvwx" to "gsk_abcdefghijklmnop",
            "-----BEGIN OPENSSH PRIVATE KEY-----\nb3BlbnNzaC1rZXk\n-----END OPENSSH PRIVATE KEY-----" to "b3BlbnNzaC1rZXk",
        )
        cases.forEach { (line, secret) ->
            val masked = SecretMask.mask(line)
            assertFalse(secret in masked, "$line -> $masked")
            assertTrue("[hidden]" in masked, masked)
        }
    }

    @Test
    fun leavesNormalLogLinesAlone() {
        listOf(
            "Dec 06 09:12:45 web-01 sshd[812]: Failed password for invalid user admin from 203.0.113.7 port 51234 ssh2",
            "nginx: [emerg] bind() to 0.0.0.0:80 failed (98: Address already in use)",
            "pam_unix(sshd:auth): authentication failure; logname= uid=0",
            "secret file not found, using defaults",
            "/dev/sda1        40G   36G  3.6G  91% /",
        ).forEach { assertEquals(it, SecretMask.mask(it)) }
    }
}
