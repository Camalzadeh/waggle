package io.github.camalzadeh.waggle.domain.propolis

import java.security.SecureRandom

private val secureRandom = SecureRandom()

actual fun secureRandomBytes(size: Int): ByteArray {
    require(size >= 0) { "Size must not be negative" }
    return ByteArray(size).also(secureRandom::nextBytes)
}
