package com.jamalzadeh.waggle.domain.inspection

/** One website, checked from the server itself: does it answer, how fast, and when does its certificate end. */
data class SiteCheck(
    val url: String,
    val status: Int?,
    val seconds: Double?,
    val tlsDaysLeft: Int?,
) {
    val host: String get() = url.substringAfter("://").substringBefore('/').substringBefore(':')
    val isUp: Boolean get() = status != null && status in 200..399
}

/** A running container and what it uses right now (`docker stats`). */
data class ContainerUsage(val name: String, val memory: String, val cpuPercent: Double?)

/**
 * The guards at the entrance. A `null` means the server would not tell this user
 * (for example the journal needs the `adm` group, fail2ban needs sudo).
 */
data class SecurityCheck(
    val failedLogins24h: Int?,
    val pendingUpdates: Int?,
    val securityUpdates: Int?,
    val rebootRequired: Boolean,
    val bannedNow: Int?,
    val bannedTotal: Int?,
)

/** The newest file in the beekeeper's backup folder. */
data class BackupCheck(
    val folder: String,
    val newestFile: String?,
    val ageHours: Long?,
    val sizeBytes: Long?,
    val copies: Int,
)

enum class FindingLevel { Info, Warning, Problem }

data class Finding(val level: FindingLevel, val text: String)

/**
 * A Hive Inspection: the slower, wider check a beekeeper does once a day, next to the live
 * Honeycomb. It covers what a daily server report usually holds: sites, containers,
 * security and backups.
 */
data class InspectionReport(
    val uptime: String?,
    val dockerAvailable: Boolean,
    val containers: List<ContainerUsage>,
    val sites: List<SiteCheck>,
    val security: SecurityCheck,
    val backup: BackupCheck?,
    val takenAtEpochSeconds: Long,
) {
    /** What needs the beekeeper's eyes, worst first. */
    val findings: List<Finding>
        get() = buildList {
            sites.forEach { site ->
                when {
                    site.status == null -> add(Finding(FindingLevel.Problem, "${site.host} does not answer"))

                    !site.isUp -> add(Finding(FindingLevel.Problem, "${site.host} answers HTTP ${site.status}"))

                    (site.seconds ?: 0.0) > SLOW_SECONDS ->
                        add(Finding(FindingLevel.Warning, "${site.host} is slow: ${formatSeconds(site.seconds!!)}"))
                }
                site.tlsDaysLeft?.let { days ->
                    when {
                        days < 0 -> add(Finding(FindingLevel.Problem, "The certificate of ${site.host} has expired"))
                        days < TLS_WARN_DAYS -> add(Finding(FindingLevel.Warning, "The certificate of ${site.host} ends in $days days"))
                    }
                }
            }
            backup?.let { b ->
                when {
                    b.newestFile == null -> add(Finding(FindingLevel.Problem, "No backup files in ${b.folder}"))
                    (b.ageHours ?: 0) > BACKUP_STALE_HOURS -> add(Finding(FindingLevel.Warning, "The newest backup is ${b.ageHours} hours old"))
                }
            }
            security.securityUpdates?.takeIf { it > 0 }?.let { add(Finding(FindingLevel.Warning, "$it security updates are waiting")) }
            if (security.rebootRequired) add(Finding(FindingLevel.Warning, "The server asks for a reboot after updates"))
            security.failedLogins24h?.takeIf { it >= MANY_FAILED_LOGINS }?.let {
                add(Finding(FindingLevel.Info, "$it failed SSH logins in 24 hours (bots knocking)"))
            }
        }.sortedByDescending { it.level }

    companion object {
        const val SLOW_SECONDS = 3.0
        const val TLS_WARN_DAYS = 14
        const val BACKUP_STALE_HOURS = 36L
        const val MANY_FAILED_LOGINS = 100

        fun formatSeconds(seconds: Double): String {
            val tenths = (seconds * 100).toLong()
            return "${tenths / 100}.${(tenths % 100).toString().padStart(2, '0')} s"
        }
    }
}
