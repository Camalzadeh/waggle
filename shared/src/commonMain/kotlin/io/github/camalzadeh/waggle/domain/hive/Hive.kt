package io.github.camalzadeh.waggle.domain.hive

import io.github.camalzadeh.waggle.domain.monitor.HiveSnapshot

/** A server Waggle is watching: either a real one over SSH or the built-in demo hive. */
interface Hive {
    val displayName: String
    val isDemo: Boolean

    suspend fun snapshot(): HiveSnapshot

    /** Runs a command that has already passed the forager allow-list or a Propolis approval. */
    suspend fun run(command: String): CommandResult

    fun close()
}
