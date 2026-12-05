package io.github.camalzadeh.waggle.domain.propolis

/**
 * Returns [size] bytes from the platform's cryptographically secure random number generator.
 */
expect fun secureRandomBytes(size: Int): ByteArray
