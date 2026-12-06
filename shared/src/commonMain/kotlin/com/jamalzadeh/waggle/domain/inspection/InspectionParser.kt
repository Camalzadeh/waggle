package com.jamalzadeh.waggle.domain.inspection

/** Reads the output of [InspectionScript]. Missing sections become `null`, never a crash. */
object InspectionParser {

    fun parse(raw: String, sites: List<String>, backupFolder: String?, fallbackNowEpochSeconds: Long): InspectionReport {
        val sections = sections(raw)
        val now = sections["now"]?.firstOrNull()?.trim()?.toLongOrNull() ?: fallbackNowEpochSeconds
        val docker = sections["docker"].orEmpty()
        val updates = sections["updates"].orEmpty().map { it.trim() }
        val fail2ban = sections["fail2ban"].orEmpty()
        val checkedSites = sites.mapNotNull(InspectionScript::normalizeSite).take(InspectionScript.MAX_SITES)

        return InspectionReport(
            uptime = sections["uptime"]?.firstOrNull { it.isNotBlank() }?.trim()?.removePrefix("up "),
            dockerAvailable = docker.none { it.trim() == "nodocker" },
            containers = docker.mapNotNull(::container),
            sites = checkedSites.mapIndexed { index, url ->
                val answer = sections["site $index"]?.firstOrNull { it.isNotBlank() }?.trim()?.split(' ')
                val status = answer?.getOrNull(0)?.toIntOrNull()?.takeIf { it > 0 }
                val tlsEnd = sections["tls $index"]?.firstOrNull { it.isNotBlank() }?.trim()?.toLongOrNull()
                SiteCheck(
                    url = url,
                    status = status,
                    seconds = answer?.getOrNull(1)?.toDoubleOrNull()?.takeIf { status != null },
                    tlsDaysLeft = tlsEnd?.let { floorDiv(it - now, 86_400L).toInt() },
                )
            },
            security = SecurityCheck(
                failedLogins24h = sections["sshfail"]?.firstOrNull { it.isNotBlank() }?.trim()?.toIntOrNull(),
                pendingUpdates = updates.getOrNull(0)?.toIntOrNull(),
                securityUpdates = updates.getOrNull(1)?.toIntOrNull(),
                rebootRequired = sections["reboot"]?.any { it.trim() == "yes" } == true,
                bannedNow = fail2ban.firstOrNull { "Currently banned" in it }?.substringAfter(':')?.trim()?.toIntOrNull(),
                bannedTotal = fail2ban.firstOrNull { "Total banned" in it }?.substringAfter(':')?.trim()?.toIntOrNull(),
            ),
            backup = backupFolder?.takeIf(InspectionScript::isValidFolder)?.let { backup(it, sections["backup"].orEmpty(), now) },
            takenAtEpochSeconds = now,
        )
    }

    private fun sections(raw: String): Map<String, List<String>> {
        val result = mutableMapOf<String, MutableList<String>>()
        var current: MutableList<String>? = null
        raw.lineSequence().forEach { line ->
            if (line.startsWith("@@")) {
                current = mutableListOf<String>().also { result[line.removePrefix("@@").trim()] = it }
            } else {
                current?.add(line)
            }
        }
        return result
    }

    private fun container(line: String): ContainerUsage? {
        val parts = line.trim().split('|')
        if (parts.size < 3 || parts[0].isBlank()) return null
        return ContainerUsage(
            name = parts[0],
            memory = parts[1].substringBefore(" /").trim(),
            cpuPercent = parts[2].trim().removeSuffix("%").toDoubleOrNull(),
        )
    }

    private fun backup(folder: String, lines: List<String>, now: Long): BackupCheck {
        val copies = lines.firstOrNull { it.startsWith("count ") }?.removePrefix("count ")?.trim()?.toIntOrNull() ?: 0
        val newest = lines.firstOrNull { !it.startsWith("count ") && it.isNotBlank() }?.trim()?.split(' ', limit = 3)
        val modified = newest?.getOrNull(0)?.substringBefore('.')?.toLongOrNull()
        return BackupCheck(
            folder = folder,
            newestFile = newest?.getOrNull(2),
            ageHours = modified?.let { ((now - it).coerceAtLeast(0)) / 3_600 },
            sizeBytes = newest?.getOrNull(1)?.toLongOrNull(),
            copies = copies,
        )
    }

    private fun floorDiv(a: Long, b: Long): Long = if (a >= 0) a / b else -((-a + b - 1) / b)
}
