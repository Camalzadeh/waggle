package io.github.camalzadeh.waggle.domain.propolis

import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFalse

class TotpEnrollmentTest {
    @Test
    fun buildsOtpauthUri() {
        val secret = "12345678901234567890".encodeToByteArray()
        val uri = TotpEnrollment.otpauthUri(secret, account = "humbat@my server")
        assertEquals(
            "otpauth://totp/Waggle:humbat%40my%20server" +
                "?secret=GEZDGNBVGY3TQOJQGEZDGNBVGY3TQOJQ" +
                "&issuer=Waggle&algorithm=SHA1&digits=6&period=30",
            uri,
        )
    }

    @Test
    fun encodesNonAsciiLabels() {
        val uri = TotpEnrollment.otpauthUri(byteArrayOf(1), account = "é", issuer = "My Hive")
        assertEquals("otpauth://totp/My%20Hive:%C3%A9?secret=AE&issuer=My%20Hive&algorithm=SHA1&digits=6&period=30", uri)
    }

    @Test
    fun newSecretHasRecommendedSizeAndRoundTripsThroughBase32() {
        val secret = TotpEnrollment.newSecret()
        assertEquals(TotpEnrollment.SECRET_SIZE_BYTES, secret.size)
        assertContentEquals(secret, Base32.decode(Base32.encode(secret)))
    }

    @Test
    fun newSecretsDiffer() {
        assertFalse(TotpEnrollment.newSecret().contentEquals(TotpEnrollment.newSecret()))
    }
}
