package io.github.camalzadeh.waggle.domain.monitor

/** Traffic-light level used by the honeycomb cells. */
enum class HealthLevel { Calm, Busy, Stressed, Critical }

/** One honeycomb cell: a metric, how full it is (0..1) and how worried we should be. */
data class HealthCell(
    val id: String,
    val label: String,
    val valueText: String,
    val fill: Double,
    val level: HealthLevel,
)

/**
 * Turns a [HiveSnapshot] into honeycomb cells and a single 0..100 health score.
 *
 * Thresholds are deliberately simple and documented so that a beginner can reason
 * about them; the AI agent is the place for nuance.
 */
object HealthAssessment {

    fun cells(snapshot: HiveSnapshot): List<HealthCell> = buildList {
        snapshot.cpuUsagePercent?.let { cpu ->
            add(HealthCell("cpu", "Nectar Flow", "${cpu.roundToInt()}%", cpu / 100.0, levelFor(cpu, 70.0, 85.0, 95.0)))
        }
        val mem = snapshot.memory.usedPercent
        add(HealthCell("memory", "Honey Stores", "${mem.roundToInt()}%", mem / 100.0, levelFor(mem, 75.0, 88.0, 95.0)))

        snapshot.fullestDisk?.let { disk ->
            val used = disk.usedPercent
            add(
                HealthCell(
                    id = "disk",
                    label = "Comb Space",
                    valueText = "${used.roundToInt()}%",
                    fill = used / 100.0,
                    level = levelFor(used, 75.0, 88.0, 95.0),
                ),
            )
        }
        val loadRatio = snapshot.loadPerCore
        add(
            HealthCell(
                id = "load",
                label = "Hive Buzz",
                valueText = snapshot.load.oneMinute.format(2),
                fill = (loadRatio / 2.0).coerceIn(0.0, 1.0),
                level = levelFor(loadRatio * 100.0, 70.0, 100.0, 150.0),
            ),
        )
        if (snapshot.memory.swapTotalKb > 0) {
            val swap = snapshot.memory.swapUsedPercent
            add(HealthCell("swap", "Spare Comb", "${swap.roundToInt()}%", swap / 100.0, levelFor(swap, 40.0, 70.0, 90.0)))
        }
        val failed = snapshot.failedServices.size
        add(
            HealthCell(
                id = "services",
                label = "Sick Bees",
                valueText = failed.toString(),
                fill = (failed / 3.0).coerceIn(0.0, 1.0),
                level = when {
                    failed == 0 -> HealthLevel.Calm
                    failed == 1 -> HealthLevel.Stressed
                    else -> HealthLevel.Critical
                },
            ),
        )
        if (snapshot.containers.isNotEmpty()) {
            val down = snapshot.containers.count { !it.isRunning }
            val running = snapshot.containers.size - down
            add(
                HealthCell(
                    id = "containers",
                    label = "Brood Frames",
                    valueText = "$running/${snapshot.containers.size}",
                    fill = running.toDouble() / snapshot.containers.size,
                    level = if (down == 0) HealthLevel.Calm else HealthLevel.Stressed,
                ),
            )
        }
    }

    /** 100 means a calm hive; every stressed cell takes points away. */
    /**
     * Colony Vitality: the average health of every cell, capped by the worst one so a
     * single critical cell always pulls the hive into the critical band.
     */
    fun score(snapshot: HiveSnapshot): Int {
        val levels = cells(snapshot).map { it.level }
        if (levels.isEmpty()) return 100
        val average = levels.sumOf { level ->
            when (level) {
                HealthLevel.Calm -> 100
                HealthLevel.Busy -> 70
                HealthLevel.Stressed -> 40
                HealthLevel.Critical -> 10
            }
        } / levels.size
        val cap = when (levels.maxBy { it.ordinal }) {
            HealthLevel.Calm -> 100
            HealthLevel.Busy -> 79
            HealthLevel.Stressed -> 54
            HealthLevel.Critical -> 29
        }
        return minOf(average, cap).coerceIn(1, 100)
    }

    fun levelFor(value: Double, busy: Double, stressed: Double, critical: Double): HealthLevel = when {
        value >= critical -> HealthLevel.Critical
        value >= stressed -> HealthLevel.Stressed
        value >= busy -> HealthLevel.Busy
        else -> HealthLevel.Calm
    }
}

internal fun Double.roundToInt(): Int = kotlin.math.round(this).toInt()

internal fun Double.format(decimals: Int): String {
    var factor = 1.0
    repeat(decimals) { factor *= 10 }
    val rounded = kotlin.math.round(this * factor) / factor
    val text = rounded.toString()
    val dot = text.indexOf('.')
    if (decimals == 0) return text.substringBefore('.')
    if (dot < 0) return text + "." + "0".repeat(decimals)
    val fraction = text.length - dot - 1
    return if (fraction >= decimals) text.substring(0, dot + 1 + decimals) else text + "0".repeat(decimals - fraction)
}
