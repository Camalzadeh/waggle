package io.github.camalzadeh.waggle.domain.agent

/**
 * Changes the agent may *propose* but never run. Each proposal waits in the Propolis queue until
 * the beekeeper approves it with a one-time code; only then is the fixed command template run.
 */
enum class HiveActionKind(
    val id: String,
    val title: String,
    val targetLabel: String?,
    private val template: (String) -> String,
) {
    RestartService("restart_service", "Restart service", "unit", { "sudo -n systemctl restart '$it'" }),
    StopService("stop_service", "Stop service", "unit", { "sudo -n systemctl stop '$it'" }),
    StartContainer("start_container", "Start container", "container", { "docker start '$it'" }),
    VacuumJournal("vacuum_journal", "Shrink the systemd journal to 500 MB", null, { "sudo -n journalctl --vacuum-size=500M" }),
    CleanPackageCache("clean_package_cache", "Clean the APT package cache", null, { "sudo -n apt-get clean" }),
    ;

    fun command(target: String?): String = template(target.orEmpty())

    companion object {
        fun fromId(id: String): HiveActionKind? = entries.firstOrNull { it.id == id }
    }
}

data class ActionProposal(
    val id: Long,
    val kind: HiveActionKind,
    val target: String?,
    val reason: String,
) {
    val command: String get() = kind.command(target)
    val title: String get() = if (target != null) "${kind.title}: $target" else kind.title
}

object ActionValidator {
    private val SAFE_TARGET = Regex("^[A-Za-z0-9@._:-]{1,96}$")

    /** Returns a proposal, or an error message the model can read and correct. */
    fun validate(id: Long, actionId: String, target: String?, reason: String): Result<ActionProposal> {
        val kind = HiveActionKind.fromId(actionId)
            ?: return Result.failure(IllegalArgumentException("Unknown action '$actionId'. Allowed: ${HiveActionKind.entries.joinToString { it.id }}"))
        val cleanTarget = target?.trim()?.takeIf { it.isNotEmpty() }
        if (kind.targetLabel != null && (cleanTarget == null || !SAFE_TARGET.matches(cleanTarget))) {
            return Result.failure(IllegalArgumentException("Action '$actionId' needs a valid ${kind.targetLabel} name"))
        }
        return Result.success(ActionProposal(id, kind, if (kind.targetLabel != null) cleanTarget else null, reason.take(400)))
    }
}
