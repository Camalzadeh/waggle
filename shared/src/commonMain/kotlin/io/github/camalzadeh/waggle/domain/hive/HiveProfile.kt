package io.github.camalzadeh.waggle.domain.hive

import kotlinx.serialization.Serializable

@Serializable
enum class AuthMethod { Password, PrivateKey }

/** A saved server. Only connection details are stored; passwords and keys are asked for on connect. */
@Serializable
data class HiveProfile(
    val id: String,
    val name: String,
    val host: String,
    val port: Int = 22,
    val username: String,
    val authMethod: AuthMethod = AuthMethod.Password,
)
