package io.github.camalzadeh.waggle.domain.propolis

/**
 * Creates TOTP secrets and the `otpauth://` URIs that authenticator apps scan as QR codes.
 */
object TotpEnrollment {
    /** Secret length recommended by RFC 4226 (160 bits). */
    const val SECRET_SIZE_BYTES = 20

    private const val ISSUER_DEFAULT = "Waggle"
    private const val UNRESERVED = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789-._~"
    private const val HEX = "0123456789ABCDEF"

    /**
     * Generates a new random secret of [SECRET_SIZE_BYTES] bytes.
     */
    fun newSecret(): ByteArray = secureRandomBytes(SECRET_SIZE_BYTES)

    /**
     * Builds the key URI for [secret], labelled `issuer:account`.
     *
     * The format follows the Google Authenticator key URI specification.
     */
    fun otpauthUri(
        secret: ByteArray,
        account: String,
        issuer: String = ISSUER_DEFAULT,
        digits: Int = 6,
        periodSeconds: Long = 30,
    ): String {
        require(account.isNotBlank()) { "Account must not be blank" }
        require(issuer.isNotBlank()) { "Issuer must not be blank" }
        require(':' !in issuer) { "Issuer must not contain ':'" }
        val label = "${percentEncode(issuer)}:${percentEncode(account)}"
        return "otpauth://totp/$label" +
            "?secret=${Base32.encode(secret)}" +
            "&issuer=${percentEncode(issuer)}" +
            "&algorithm=SHA1" +
            "&digits=$digits" +
            "&period=$periodSeconds"
    }

    private fun percentEncode(value: String): String = buildString {
        for (byte in value.encodeToByteArray()) {
            val char = byte.toInt().toChar()
            if (byte >= 0 && char in UNRESERVED) {
                append(char)
            } else {
                val unsigned = byte.toInt() and 0xFF
                append('%')
                append(HEX[unsigned shr 4])
                append(HEX[unsigned and 0x0F])
            }
        }
    }
}
