package io.github.camalzadeh.waggle.domain.propolis

/**
 * Base32 encoding as defined in RFC 4648, section 6.
 *
 * Authenticator apps exchange TOTP secrets in this format.
 */
object Base32 {
    private const val ALPHABET = "ABCDEFGHIJKLMNOPQRSTUVWXYZ234567"
    private const val BITS_PER_CHAR = 5
    private const val BITS_PER_BYTE = 8
    private const val CHAR_MASK = 0x1F
    private const val BYTE_MASK = 0xFF

    /**
     * Encodes [data] as upper-case Base32 without `=` padding.
     */
    fun encode(data: ByteArray): String {
        val out = StringBuilder((data.size * BITS_PER_BYTE + BITS_PER_CHAR - 1) / BITS_PER_CHAR)
        var buffer = 0
        var bitCount = 0
        for (byte in data) {
            buffer = (buffer shl BITS_PER_BYTE) or (byte.toInt() and BYTE_MASK)
            bitCount += BITS_PER_BYTE
            while (bitCount >= BITS_PER_CHAR) {
                bitCount -= BITS_PER_CHAR
                out.append(ALPHABET[(buffer shr bitCount) and CHAR_MASK])
            }
        }
        if (bitCount > 0) {
            out.append(ALPHABET[(buffer shl (BITS_PER_CHAR - bitCount)) and CHAR_MASK])
        }
        return out.toString()
    }

    /**
     * Decodes Base32 [text].
     *
     * Decoding is case-insensitive and ignores whitespace, `-` separators and `=` padding,
     * so secrets copied from an authenticator app can be pasted as-is.
     *
     * @throws IllegalArgumentException if [text] contains a character outside the alphabet.
     */
    fun decode(text: String): ByteArray {
        val out = ArrayList<Byte>(text.length * BITS_PER_CHAR / BITS_PER_BYTE)
        var buffer = 0
        var bitCount = 0
        for (char in text) {
            if (char.isWhitespace() || char == '=' || char == '-') continue
            val value = ALPHABET.indexOf(char.uppercaseChar())
            require(value >= 0) { "Invalid Base32 character: '$char'" }
            buffer = (buffer shl BITS_PER_CHAR) or value
            bitCount += BITS_PER_CHAR
            if (bitCount >= BITS_PER_BYTE) {
                bitCount -= BITS_PER_BYTE
                out.add(((buffer shr bitCount) and BYTE_MASK).toByte())
            }
            buffer = buffer and ((1 shl bitCount) - 1)
        }
        return out.toByteArray()
    }
}
