package io.github.camalzadeh.waggle.domain.monitor

/**
 * The read-only shell script a forager bee runs on the server to collect a snapshot.
 *
 * One SSH round trip collects everything. Each section starts with a `@@name` marker so
 * [SnapshotParser] can split the output without guessing. Every command is read-only and
 * tolerant of missing tools (`2>/dev/null`), so the script works on minimal servers too.
 */
object ForagerScript {

    const val MARKER = "@@"

    val script: String = listOf(
        "export LC_ALL=C",
        "echo '@@hostname'; hostname 2>/dev/null",
        "echo '@@os'; (. /etc/os-release 2>/dev/null && echo \"\$PRETTY_NAME\")",
        "echo '@@uptime'; cat /proc/uptime 2>/dev/null",
        "echo '@@loadavg'; cat /proc/loadavg 2>/dev/null",
        "echo '@@nproc'; (nproc 2>/dev/null || getconf _NPROCESSORS_ONLN 2>/dev/null)",
        "echo '@@stat1'; head -n 1 /proc/stat 2>/dev/null; sleep 0.5",
        "echo '@@stat2'; head -n 1 /proc/stat 2>/dev/null",
        "echo '@@meminfo'; grep -E '^(MemTotal|MemAvailable|SwapTotal|SwapFree):' /proc/meminfo 2>/dev/null",
        "echo '@@df'; df -P -k -x tmpfs -x devtmpfs -x squashfs -x overlay 2>/dev/null",
        "echo '@@ps'; ps -eo pid=,user=,pcpu=,pmem=,comm= --sort=-pcpu 2>/dev/null | head -n 8",
        "echo '@@failed'; systemctl list-units --state=failed --no-legend --plain 2>/dev/null",
        "echo '@@docker'; docker ps -a --format '{{.Names}}\t{{.Status}}\t{{.Image}}' 2>/dev/null",
        "echo '@@end'",
    ).joinToString("; ")
}
