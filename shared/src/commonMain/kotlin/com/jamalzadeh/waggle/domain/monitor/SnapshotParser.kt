package com.jamalzadeh.waggle.domain.monitor

/** Parses the output of [ForagerScript] into a [HiveSnapshot]. */
object SnapshotParser {

    fun parse(raw: String, collectedAtEpochMillis: Long): HiveSnapshot {
        val sections = splitSections(raw)
        val cores = sections["nproc"]?.firstOrNull()?.trim()?.toIntOrNull() ?: 1
        return HiveSnapshot(
            hostname = sections["hostname"]?.firstOrNull()?.trim().orEmpty().ifEmpty { "unknown" },
            osName = sections["os"]?.firstOrNull()?.trim()?.takeIf { it.isNotEmpty() },
            uptimeSeconds = parseUptime(sections["uptime"].orEmpty()),
            cpuCores = cores,
            cpuUsagePercent = parseCpuUsage(sections["stat1"].orEmpty(), sections["stat2"].orEmpty()),
            load = parseLoadAverage(sections["loadavg"].orEmpty()),
            memory = parseMemInfo(sections["meminfo"].orEmpty()),
            disks = parseDf(sections["df"].orEmpty()),
            processes = parseProcesses(sections["ps"].orEmpty()),
            failedServices = parseFailedUnits(sections["failed"].orEmpty()),
            containers = parseContainers(sections["docker"].orEmpty()),
            collectedAtEpochMillis = collectedAtEpochMillis,
        )
    }

    fun splitSections(raw: String): Map<String, List<String>> {
        val result = mutableMapOf<String, MutableList<String>>()
        var current: MutableList<String>? = null
        raw.lineSequence().forEach { line ->
            val trimmed = line.trimEnd('\r')
            if (trimmed.startsWith(ForagerScript.MARKER) && trimmed.length > ForagerScript.MARKER.length &&
                trimmed.drop(ForagerScript.MARKER.length).all { it.isLetterOrDigit() }
            ) {
                current = result.getOrPut(trimmed.drop(ForagerScript.MARKER.length)) { mutableListOf() }
            } else {
                current?.add(trimmed)
            }
        }
        return result.mapValues { (_, lines) -> lines.filter { it.isNotBlank() } }
    }

    fun parseUptime(lines: List<String>): Long =
        lines.firstOrNull()?.trim()?.split(WHITESPACE)?.firstOrNull()?.toDoubleOrNull()?.toLong() ?: 0L

    fun parseLoadAverage(lines: List<String>): LoadAverage {
        val parts = lines.firstOrNull()?.trim()?.split(WHITESPACE).orEmpty()
        return LoadAverage(
            oneMinute = parts.getOrNull(0)?.toDoubleOrNull() ?: 0.0,
            fiveMinutes = parts.getOrNull(1)?.toDoubleOrNull() ?: 0.0,
            fifteenMinutes = parts.getOrNull(2)?.toDoubleOrNull() ?: 0.0,
        )
    }

    /**
     * CPU usage between two `/proc/stat` samples: everything except idle and iowait counts as busy.
     * Returns `null` when the samples are missing or identical.
     */
    fun parseCpuUsage(first: List<String>, second: List<String>): Double? {
        val a = cpuTimes(first.firstOrNull()) ?: return null
        val b = cpuTimes(second.firstOrNull()) ?: return null
        val totalDelta = b.sum() - a.sum()
        if (totalDelta <= 0) return null
        val idleDelta = (b.idle() - a.idle())
        return ((totalDelta - idleDelta) * 100.0 / totalDelta).coerceIn(0.0, 100.0)
    }

    private fun cpuTimes(line: String?): List<Long>? {
        if (line == null || !line.startsWith("cpu ")) return null
        val values = line.trim().split(WHITESPACE).drop(1).mapNotNull { it.toLongOrNull() }
        return values.takeIf { it.size >= 4 }?.take(8)
    }

    private fun List<Long>.idle(): Long = this[3] + (getOrNull(4) ?: 0L)

    fun parseMemInfo(lines: List<String>): MemoryUsage {
        val values = lines.associate { line ->
            val key = line.substringBefore(':').trim()
            val value = line.substringAfter(':').trim().split(WHITESPACE).firstOrNull()?.toLongOrNull() ?: 0L
            key to value
        }
        return MemoryUsage(
            totalKb = values["MemTotal"] ?: 0L,
            availableKb = values["MemAvailable"] ?: 0L,
            swapTotalKb = values["SwapTotal"] ?: 0L,
            swapFreeKb = values["SwapFree"] ?: 0L,
        )
    }

    /** Parses POSIX `df -P -k` output, skipping the header and pseudo filesystems. */
    fun parseDf(lines: List<String>): List<DiskUsage> = lines
        .filterNot { it.startsWith("Filesystem") }
        .mapNotNull { line ->
            val parts = line.trim().split(WHITESPACE)
            if (parts.size < 6) return@mapNotNull null
            val total = parts[1].toLongOrNull() ?: return@mapNotNull null
            if (total <= 0) return@mapNotNull null
            DiskUsage(
                filesystem = parts[0],
                mountPoint = parts.subList(5, parts.size).joinToString(" "),
                totalKb = total,
                usedKb = parts[2].toLongOrNull() ?: 0L,
                availableKb = parts[3].toLongOrNull() ?: 0L,
            )
        }
        // /boot and /snap are expected to be full; files under /etc are container bind mounts.
        .filterNot { it.mountPoint.startsWith("/boot") || it.mountPoint.startsWith("/snap") || it.mountPoint.startsWith("/etc/") }
        .distinctBy { it.filesystem to it.mountPoint }

    /** Parses `ps` output, leaving out the `ps` and `head` that the forager script itself started. */
    fun parseProcesses(lines: List<String>): List<ProcessInfo> = lines.mapNotNull { line ->
        val parts = line.trim().split(WHITESPACE, limit = 5)
        if (parts.size < 5) return@mapNotNull null
        ProcessInfo(
            pid = parts[0].toIntOrNull() ?: return@mapNotNull null,
            user = parts[1],
            cpuPercent = parts[2].toDoubleOrNull() ?: 0.0,
            memoryPercent = parts[3].toDoubleOrNull() ?: 0.0,
            command = parts[4],
        )
    }.filterNot { it.command == "ps" || it.command == "head" }.take(8)

    fun parseFailedUnits(lines: List<String>): List<String> = lines
        .map { it.trim().removePrefix("●").trim() }
        .mapNotNull { it.split(WHITESPACE).firstOrNull()?.takeIf { unit -> unit.contains('.') } }

    fun parseContainers(lines: List<String>): List<ContainerInfo> = lines.mapNotNull { line ->
        val parts = line.split('\t')
        if (parts.size < 3) return@mapNotNull null
        ContainerInfo(name = parts[0].trim(), status = parts[1].trim(), image = parts[2].trim())
    }

    private val WHITESPACE = Regex("\\s+")
}
