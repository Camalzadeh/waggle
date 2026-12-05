package io.github.camalzadeh.waggle.domain.propolis

import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class Base32Test {
    // RFC 4648, section 10, with padding removed.
    private val vectors = listOf(
        "" to "",
        "f" to "MY",
        "fo" to "MZXQ",
        "foo" to "MZXW6",
        "foob" to "MZXW6YQ",
        "fooba" to "MZXW6YTB",
        "foobar" to "MZXW6YTBOI",
    )

    @Test
    fun encodesRfc4648Vectors() {
        for ((plain, encoded) in vectors) {
            assertEquals(encoded, Base32.encode(plain.encodeToByteArray()), "encode(\"$plain\")")
        }
    }

    @Test
    fun decodesRfc4648Vectors() {
        for ((plain, encoded) in vectors) {
            assertEquals(plain, Base32.decode(encoded).decodeToString(), "decode(\"$encoded\")")
        }
    }

    @Test
    fun decodeIgnoresCasePaddingAndSpaces() {
        assertEquals("foobar", Base32.decode("mzxw 6ytb oi======").decodeToString())
        assertEquals("foobar", Base32.decode("MZXW-6YTB-OI").decodeToString())
    }

    @Test
    fun roundTripsArbitraryBytes() {
        val bytes = ByteArray(256) { it.toByte() }
        assertContentEquals(bytes, Base32.decode(Base32.encode(bytes)))
    }

    @Test
    fun rejectsInvalidCharacters() {
        assertFailsWith<IllegalArgumentException> { Base32.decode("MZXW1") }
        assertFailsWith<IllegalArgumentException> { Base32.decode("MZ!W") }
    }
}
