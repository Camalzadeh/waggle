package com.jamalzadeh.waggle.domain.agent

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
    // Starts with a letter or digit, so a target can never be read as an option.
    private val SAFE_TARGET = Regex("^[A-Za-z0-9][A-Za-z0-9@._:-]{0,95}$")

    /**
     * Services that keep the server reachable or the machine itself running. Stopping or
     * restarting one can lock the beekeeper out, so Guard Bee may never propose it, even if
     * a log line "suggests" it. Prefixes end with `-` or `@`.
     */
    private val PROTECTED_UNITS = setOf(
        "ssh", "sshd", "dbus", "dbus-broker", "networking", "NetworkManager", "network", "docker", "containerd",
        "ufw", "firewalld", "nftables", "iptables", "netfilter-persistent", "fail2ban", "cron", "crond", "init",
    )
    private val OTHER_UNIT_TYPES = setOf("target", "mount", "automount", "socket", "timer", "path", "slice", "scope", "swap", "device")
    private val PROTECTED_PREFIXES = listOf("systemd-", "getty", "serial-getty", "user@", "user-runtime-dir@", "wpa_supplicant")

    /** Returns a proposal, or an error message the model can read and correct. */
    fun validate(id: Long, actionId: String, target: String?, reason: String): Result<ActionProposal> {
        val kind = HiveActionKind.fromId(actionId)
            ?: return Result.failure(IllegalArgumentException("Unknown action '$actionId'. Allowed: ${HiveActionKind.entries.joinToString { it.id }}"))
        val cleanTarget = target?.trim()?.takeIf { it.isNotEmpty() }
        if (kind.targetLabel != null && (cleanTarget == null || !SAFE_TARGET.matches(cleanTarget))) {
            return Result.failure(IllegalArgumentException("Action '$actionId' needs a valid ${kind.targetLabel} name"))
        }
        if (kind.targetLabel == "unit" && cleanTarget != null) {
            unitProblem(cleanTarget)?.let { return Result.failure(IllegalArgumentException(it)) }
        }
        return Result.success(ActionProposal(id, kind, if (kind.targetLabel != null) cleanTarget else null, reason.take(400)))
    }

    private fun unitProblem(unit: String): String? {
        val suffix = unit.substringAfterLast('.', "")
        if (suffix in OTHER_UNIT_TYPES) {
            return "Only .service units can be restarted or stopped, not '$unit'."
        }
        val name = unit.removeSuffix(".service")
        if (name in PROTECTED_UNITS || PROTECTED_PREFIXES.any { name.startsWith(it) }) {
            return "'$unit' keeps the server reachable or running, so Waggle never proposes changing it. Find another fix."
        }
        return null
    }
}
