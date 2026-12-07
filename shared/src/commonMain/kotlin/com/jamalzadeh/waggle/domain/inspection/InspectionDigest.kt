package com.jamalzadeh.waggle.domain.inspection

import com.jamalzadeh.waggle.domain.monitor.HiveSnapshot
import kotlin.math.roundToInt

/** Turns an inspection into one Telegram message, in the shape of a daily server report. */
object InspectionDigest {

    fun telegram(hiveName: String, vitality: Int?, snapshot: HiveSnapshot?, report: InspectionReport): String = buildString {
        appendLine("📋 *Hive Inspection · ${esc(hiveName)}*")
        val head = listOfNotNull(vitality?.let { "Colony Vitality $it/100" }, report.uptime?.let { "up ${esc(it)}" })
        if (head.isNotEmpty()) appendLine(head.joinToString(" · "))

        val findings = report.findings
        appendLine()
        if (findings.isEmpty()) {
            appendLine("✅ All clear")
        } else {
            appendLine("*Needs attention*")
            findings.forEach { appendLine("${icon(it.level)} ${esc(it.text)}") }
        }

        snapshot?.let { s ->
            appendLine()
            appendLine("*System*")
            val parts = listOfNotNull(
                s.cpuUsagePercent?.let { "CPU ${it.roundToInt()}%" },
                "Memory ${s.memory.usedPercent.roundToInt()}%",
                s.fullestDisk?.let { "Disk ${it.usedPercent.roundToInt()}%" },
                "Load ${s.load.oneMinute} (${s.cpuCores} cores)",
            )
            appendLine(parts.joinToString(" · "))
        }

        if (report.sites.isNotEmpty()) {
            appendLine()
            appendLine("*Sites*")
            report.sites.forEach { appendLine(siteLine(it)) }
        }

        if (report.dockerAvailable) {
            appendLine()
            appendLine("*Containers (${report.containers.size} running)*")
            if (report.containers.isEmpty()) appendLine("none running")
            report.containers.forEach { c ->
                appendLine("• ${esc(c.name)}: ${esc(c.memory)}, CPU ${c.cpuPercent?.let { "$it%" } ?: "?"}")
            }
        }

        appendLine()
        appendLine("*Security*")
        appendLine(securityLines(report.security).joinToString("\n"))

        report.backup?.let { b ->
            appendLine()
            appendLine("*Backups*")
            appendLine(backupLine(b))
        }
    }.trimEnd()

    fun siteLine(site: SiteCheck): String {
        val answer = when {
            site.status == null -> "❌ ${esc(site.host)}: no answer"
            !site.isUp -> "❌ ${esc(site.host)}: HTTP ${site.status}"
            else -> "✅ ${esc(site.host)}: HTTP ${site.status}" + (site.seconds?.let { " (${InspectionReport.formatSeconds(it)})" } ?: "")
        }
        return answer + (site.tlsDaysLeft?.let { " · 🔒 $it days" } ?: "")
    }

    fun securityLines(s: SecurityCheck): List<String> = listOf(
        "Failed SSH logins (24 h): ${s.failedLogins24h ?: "not readable"}",
        "Banned by fail2ban: " + (s.bannedNow?.let { "$it now, ${s.bannedTotal ?: "?"} in total" } ?: "not available"),
        "Updates: " + (s.pendingUpdates?.let { "$it waiting (${s.securityUpdates ?: 0} security)" } ?: "not an APT system"),
    ) + listOfNotNull(if (s.rebootRequired) "⚠️ Reboot required" else null)

    fun backupLine(b: BackupCheck): String = when (b.newestFile) {
        null -> "❌ ${esc(b.folder)}: no backup files"

        else -> "${if ((b.ageHours ?: 0) > InspectionReport.BACKUP_STALE_HOURS) "⚠️" else "✅"} ${esc(b.folder)}: " +
            "newest ${b.ageHours} h ago, ${b.sizeBytes?.let(::humanBytes) ?: "?"}, ${b.copies} files"
    }

    fun humanBytes(bytes: Long): String {
        val units = listOf("B", "KB", "MB", "GB", "TB")
        var value = bytes.toDouble()
        var unit = 0
        while (value >= 1024 && unit < units.lastIndex) {
            value /= 1024
            unit++
        }
        val rounded = (value * 10).roundToInt() / 10.0
        return "${if (rounded % 1.0 == 0.0) rounded.toLong().toString() else rounded.toString()} ${units[unit]}"
    }

    private fun icon(level: FindingLevel) = when (level) {
        FindingLevel.Problem -> "❌"
        FindingLevel.Warning -> "⚠️"
        FindingLevel.Info -> "ℹ️"
    }

    /** Telegram's Markdown treats these as formatting; server text must never switch it on. */
    fun esc(text: String): String = text.replace(Regex("""([_*`\[])"""), "\\\\$1")
}
