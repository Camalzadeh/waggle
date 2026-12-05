package io.github.camalzadeh.waggle.data.hive

import io.github.camalzadeh.waggle.domain.hive.CommandResult
import io.github.camalzadeh.waggle.domain.hive.Hive
import io.github.camalzadeh.waggle.domain.hive.SshSession
import io.github.camalzadeh.waggle.domain.monitor.ForagerScript
import io.github.camalzadeh.waggle.domain.monitor.HiveSnapshot
import io.github.camalzadeh.waggle.domain.monitor.SnapshotParser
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
