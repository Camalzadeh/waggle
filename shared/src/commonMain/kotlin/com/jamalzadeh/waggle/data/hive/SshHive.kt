package com.jamalzadeh.waggle.data.hive

import com.jamalzadeh.waggle.domain.hive.CommandResult
import com.jamalzadeh.waggle.domain.hive.Hive
import com.jamalzadeh.waggle.domain.hive.SshSession
import com.jamalzadeh.waggle.domain.monitor.ForagerScript
import com.jamalzadeh.waggle.domain.monitor.HiveSnapshot
import com.jamalzadeh.waggle.domain.monitor.SnapshotParser
import kotlin.time.Clock

/** A real server reached over SSH. */
class SshHive(
    private val session: SshSession,
    override val displayName: String,
) : Hive {
    override val isDemo: Boolean = false

    override suspend fun snapshot(): HiveSnapshot {
        val result = session.execute(ForagerScript.script)
        return SnapshotParser.parse(result.stdout, Clock.System.now().toEpochMilliseconds())
    }

    override suspend fun run(command: String): CommandResult = session.execute(command)

    override fun close() = session.close()
}
