package io.github.camalzadeh.waggle.domain.monitor

/**
 * A single point-in-time picture of a server ("hive").
 *
 * Every field is derived from plain Linux tooling over SSH, so nothing has to be
 * installed on the server. Sections that the server could not provide are empty
 * or `null` rather than faked.
 */
data class HiveSnapshot(
    val hostname: String,
    val osName: String?,
    val uptimeSeconds: Long,
    val cpuCores: Int,
    val cpuUsagePercent: Double?,
    val load: LoadAverage,
    val memory: MemoryUsage,
    val disks: List<DiskUsage>,
    val processes: List<ProcessInfo>,
    val failedServices: List<String>,
    val containers: List<ContainerInfo>,
    val collectedAtEpochMillis: Long,
) {
    /** Load per core for the last minute; above 1.0 means the CPU queue is saturated. */
    val loadPerCore: Double get() = if (cpuCores > 0) load.oneMinute / cpuCores else load.oneMinute

    /** The fullest real filesystem, or `null` when no disk data was available. */
    val fullestDisk: DiskUsage? get() = disks.maxByOrNull { it.usedPercent }
}

data class LoadAverage(
    val oneMinute: Double,
    val fiveMinutes: Double,
    val fifteenMinutes: Double,
)

data class MemoryUsage(
    val totalKb: Long,
    val availableKb: Long,
    val swapTotalKb: Long,
    val swapFreeKb: Long,
) {
    val usedKb: Long get() = (totalKb - availableKb).coerceAtLeast(0)
    val usedPercent: Double get() = if (totalKb > 0) usedKb * 100.0 / totalKb else 0.0
    val swapUsedPercent: Double
        get() = if (swapTotalKb > 0) (swapTotalKb - swapFreeKb) * 100.0 / swapTotalKb else 0.0
}

data class DiskUsage(
    val filesystem: String,
    val mountPoint: String,
    val totalKb: Long,
    val usedKb: Long,
    val availableKb: Long,
) {
    val usedPercent: Double get() = if (totalKb > 0) usedKb * 100.0 / totalKb else 0.0
}

data class ProcessInfo(
    val pid: Int,
    val user: String,
    val cpuPercent: Double,
    val memoryPercent: Double,
    val command: String,
)

data class ContainerInfo(
    val name: String,
    val status: String,
    val image: String,
) {
    val isRunning: Boolean get() = status.startsWith("Up", ignoreCase = true)
}
