package com.jamalzadeh.waggle.domain.agent

import com.jamalzadeh.waggle.domain.hive.Hive

/** A parameter of a forager tool, described for the model's function-calling schema. */
data class ToolParameter(val name: String, val description: String)

/**
 * A read-only command the agent may run on the server. The model only chooses a tool and its
 * arguments; the actual shell text is built here from a fixed template after strict validation,
 * so the model can never smuggle arbitrary shell into the hive.
 */
data class ForagerTool(
    val name: String,
    val description: String,
    val parameters: List<ToolParameter> = emptyList(),
    val command: (Map<String, String>) -> String,
)

class ToolArgumentException(message: String) : IllegalArgumentException(message)

object ForagerTools {

    // The first character is a letter or digit, so a value can never be read as an option ("-f", "-H host").
    private val UNIT_NAME = Regex("^[A-Za-z0-9][A-Za-z0-9@._:-]{0,95}$")
    private val ABSOLUTE_PATH = Regex("^/[A-Za-z0-9._/-]{0,200}$")
    private const val DOCKER_FORMAT = "'{{.Names}}\t{{.Status}}\t{{.Image}}'"

    val all: List<ForagerTool> = listOf(
        ForagerTool(
            name = "disk_usage",
            description = "Show filesystem usage (df -h) for real disks.",
        ) { "df -h -x tmpfs -x devtmpfs -x squashfs -x overlay 2>/dev/null" },
        ForagerTool(
            name = "largest_directories",
            description = "List the ten largest directories directly under an absolute path, e.g. /var.",
            parameters = listOf(ToolParameter("path", "Absolute directory path such as /var/log")),
        ) { args ->
            val path = args.require("path", ABSOLUTE_PATH)
            "du -xh --max-depth=1 '$path' 2>/dev/null | sort -rh | head -n 10"
        },
        ForagerTool(
            name = "memory",
            description = "Show memory and swap usage in megabytes (free -m).",
        ) { "free -m" },
        ForagerTool(
            name = "top_processes",
            description = "List the processes using the most CPU, with memory share and elapsed time.",
        ) { "ps -eo pid,user,pcpu,pmem,etime,comm --sort=-pcpu 2>/dev/null | head -n 12" },
        ForagerTool(
            name = "failed_services",
            description = "List systemd units that are in the failed state.",
        ) { "systemctl list-units --state=failed --no-pager 2>/dev/null" },
        ForagerTool(
            name = "service_status",
            description = "Show systemctl status and the last log lines for one systemd unit.",
            parameters = listOf(ToolParameter("unit", "Unit name such as nginx.service")),
        ) { args -> "systemctl status '${args.require("unit", UNIT_NAME)}' --no-pager -n 15 2>&1" },
        ForagerTool(
            name = "service_logs",
            description = "Show the last 40 journal lines of one systemd unit.",
            parameters = listOf(ToolParameter("unit", "Unit name such as nginx.service")),
        ) { args -> "journalctl -u '${args.require("unit", UNIT_NAME)}' -n 40 --no-pager 2>&1" },
        ForagerTool(
            name = "recent_errors",
            description = "Show the 40 most recent error-level journal entries from the whole system.",
        ) { "journalctl -p err -n 40 --no-pager 2>&1" },
        ForagerTool(
            name = "listening_ports",
            description = "Show which processes listen on which TCP/UDP ports.",
        ) { "(ss -tulpn 2>/dev/null || netstat -tulpn 2>/dev/null)" },
        ForagerTool(
            name = "containers",
            description = "List Docker containers with status and image.",
        ) { "docker ps -a --format $DOCKER_FORMAT 2>&1" },
        ForagerTool(
            name = "container_logs",
            description = "Show the last 40 log lines of one Docker container.",
            parameters = listOf(ToolParameter("name", "Container name")),
        ) { args -> "docker logs --tail 40 '${args.require("name", UNIT_NAME)}' 2>&1" },
    )

    private val byName = all.associateBy { it.name }

    fun find(name: String): ForagerTool? = byName[name]

    /** Validates the arguments and runs the tool; never throws for bad input, returns an error text instead. */
    suspend fun run(hive: Hive, name: String, args: Map<String, String>): String {
        val tool = find(name) ?: return "Unknown tool '$name'. Available: ${all.joinToString { it.name }}"
        val command = try {
            tool.command(args)
        } catch (e: ToolArgumentException) {
            return "Rejected: ${e.message}"
        }
        val result = hive.run(command)
        val output = (result.stdout + if (result.stderr.isNotBlank()) "\n" + result.stderr else "").trim()
        return output.ifEmpty { "(no output, exit code ${result.exitCode})" }.take(MAX_TOOL_OUTPUT_CHARS)
    }

    private fun Map<String, String>.require(key: String, pattern: Regex): String {
        val value = this[key]?.trim() ?: throw ToolArgumentException("missing argument '$key'")
        if (!pattern.matches(value)) throw ToolArgumentException("argument '$key' has an unsafe value")
        return value
    }

    const val MAX_TOOL_OUTPUT_CHARS = 6_000
}
