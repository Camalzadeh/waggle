package io.github.camalzadeh.waggle.domain.propolis

import org.kotlincrypto.macs.hmac.sha1.HmacSHA1

/**
 * HMAC-based one-time password generator (RFC 4226) using HMAC-SHA1.
 *
 * @property digits number of decimal digits in each code, between 6 and 9.
 */
class Hotp(secret: ByteArray, val digits: Int = DEFAULT_DIGITS) {
    private val secret: ByteArray = secret.copyOf()

    init {
        require(secret.isNotEmpty()) { "Secret must not be empty" }
        require(digits in MIN_DIGITS..MAX_DIGITS) { "Digits must be in $MIN_DIGITS..$MAX_DIGITS" }
    }

    /**
     * Returns the zero-padded code for [counter].
     */
    fun code(counter: Long): String {
        val message = ByteArray(Long.SIZE_BYTES) { index ->
            (counter ushr (Long.SIZE_BITS - Byte.SIZE_BITS * (index + 1))).toByte()
        }
        val hash = HmacSHA1(secret).apply { update(message) }.doFinal()
        val offset = hash.last().toInt() and LOW_NIBBLE
        val binary = ((hash[offset].toInt() and SIGN_MASK) shl 24) or
            ((hash[offset + 1].toInt() and BYTE_MASK) shl 16) or
            ((hash[offset + 2].toInt() and BYTE_MASK) shl 8) or
            (hash[offset + 3].toInt() and BYTE_MASK)
        val value = binary.toLong() % POWERS_OF_TEN[digits]
        return value.toString().padStart(digits, '0')
    }

    private companion object {
        const val DEFAULT_DIGITS = 6
        const val MIN_DIGITS = 6
        const val MAX_DIGITS = 9
        const val LOW_NIBBLE = 0x0F
        const val SIGN_MASK = 0x7F
        const val BYTE_MASK = 0xFF
        val POWERS_OF_TEN = LongArray(MAX_DIGITS + 1) { exponent ->
            var result = 1L
            repeat(exponent) { result *= 10 }
            result
        }
    }
}
