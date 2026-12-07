package com.jamalzadeh.waggle.data.demo

import kotlin.math.PI
import kotlin.math.sin

/** The three hives of the Demo Apiary. */
enum class DemoScenario(val id: String, val hostname: String, val summary: String) {
    WebIncident("demo-web", "web-01", "A web server in trouble: the site is down."),
    HealthyDatabase("demo-db", "db-01", "A calm, healthy database server."),
    BusyRunner("demo-ci", "ci-runner", "A CI runner working hard on builds."),
    ;

    internal fun snapshotRaw(tick: Int): String {
        val wave = sin(tick * PI / 6)
        return when (this) {
            WebIncident -> error("WebIncident is rendered by DemoHive")

            HealthyDatabase -> snapshot(
                hostname = hostname,
                load = "${0.31 + wave * 0.05}".take(4) + " 0.28 0.25",
                cores = 4,
                cpuBusy = (120 + wave * 40).toLong(),
                memAvailable = 9_100_000 + (wave * 90_000).toInt(),
                memTotal = 16_000_000,
                diskUsed = 61_000_000,
                diskTotal = 205_000_000,
                ps = listOf("  1033 postgres   6.2 18.0 postgres", "  1101 postgres   1.1  2.3 postgres", "   980 root       0.4  0.3 pgbouncer"),
                failed = emptyList(),
                docker = emptyList(),
            )

            BusyRunner -> snapshot(
                hostname = hostname,
                load = "${6.4 + wave * 0.9}".take(4) + " 5.80 5.10",
                cores = 8,
                cpuBusy = (870 + wave * 60).toLong(),
                memAvailable = 4_300_000 + (wave * 400_000).toInt(),
                memTotal = 16_000_000,
                diskUsed = 151_000_000,
                diskTotal = 205_000_000,
                ps = listOf(
                    "  7311 runner   312.0 12.1 java",
                    "  7402 runner    96.4  6.3 kotlin-daemon",
                    "  7520 runner    41.0  2.2 node",
                ),
                failed = emptyList(),
                docker = listOf("gradle-cache\tUp 6 days\tgradle:9-jdk21", "registry-mirror\tUp 6 days\tregistry:2"),
            )
        }
    }

    internal fun respond(command: String): String? = when (this) {
        WebIncident -> null

        HealthyDatabase -> when {
            command.startsWith("free -m") -> "               total        used        free      shared  buff/cache   available\nMem:           15625        6740        1180         410        7705        8890\nSwap:           2047           0        2047"
            command.startsWith("ps -eo") -> "    PID USER     %CPU %MEM     ELAPSED COMMAND\n   1033 postgres  6.2 18.0 21-03:11:42 postgres\n    980 root      0.4  0.3 21-03:11:50 pgbouncer"
            command.startsWith("df -h") -> "Filesystem      Size  Used Avail Use% Mounted on\n/dev/nvme0n1p1  196G   58G  128G  32% /"
            command.startsWith("systemctl list-units --state=failed") -> "0 loaded units listed."
            command.startsWith("journalctl -p err") -> "-- No entries --"
            command.startsWith("(ss -tulpn") -> "tcp LISTEN 0 4096 0.0.0.0:22 users:((\"sshd\",pid=812,fd=3))\ntcp LISTEN 0 244 127.0.0.1:5432 users:((\"postgres\",pid=1033,fd=6))\ntcp LISTEN 0 128 0.0.0.0:6432 users:((\"pgbouncer\",pid=980,fd=7))"
            command.startsWith("docker") -> "docker: command not found"
            else -> "(no notable output)"
        }

        BusyRunner -> when {
            command.startsWith("free -m") -> "               total        used        free      shared  buff/cache   available\nMem:           15625       11420         620         210        3585        4190\nSwap:           4095         310        3785"
            command.startsWith("ps -eo") -> "    PID USER     %CPU %MEM     ELAPSED COMMAND\n   7311 runner  312.0 12.1       04:12 java\n   7402 runner   96.4  6.3       04:30 kotlin-daemon\n   7520 runner   41.0  2.2       01:02 node"
            command.startsWith("df -h") -> "Filesystem      Size  Used Avail Use% Mounted on\n/dev/nvme0n1p1  196G  145G   42G  78% /"
            command.startsWith("du -xh") -> "145G\t/\n61G\t/home/runner/.gradle\n38G\t/var/lib/docker\n22G\t/home/runner/work"
            command.startsWith("systemctl list-units --state=failed") -> "0 loaded units listed."
            command.startsWith("journalctl -p err") -> "Dec 06 09:41:10 ci-runner kernel: TCP: request_sock_TCP: Possible SYN flooding on port 5000. Sending cookies."
            command.startsWith("docker ps") -> "gradle-cache\tUp 6 days\tgradle:9-jdk21\nregistry-mirror\tUp 6 days\tregistry:2"
            else -> "(no notable output)"
        }
    }

    private fun snapshot(
        hostname: String,
        load: String,
        cores: Int,
        cpuBusy: Long,
        memAvailable: Int,
        memTotal: Int,
        diskUsed: Long,
        diskTotal: Long,
        ps: List<String>,
        failed: List<String>,
        docker: List<String>,
    ): String = buildString {
        appendLine("@@hostname")
        appendLine(hostname)
        appendLine("@@os")
        appendLine("Debian GNU/Linux 13 (trixie)")
        appendLine("@@uptime")
        appendLine("1827340.12 7000000.00")
        appendLine("@@loadavg")
        appendLine("$load 3/402 99999")
        appendLine("@@nproc")
        appendLine(cores.toString())
        appendLine("@@stat1")
        appendLine("cpu  1000 0 0 9000 0 0 0 0 0 0")
        appendLine("@@stat2")
        appendLine("cpu  ${1000 + cpuBusy} 0 0 ${9000 + 1000 - cpuBusy} 0 0 0 0 0 0")
        appendLine("@@meminfo")
        appendLine("MemTotal:       $memTotal kB")
        appendLine("MemAvailable:   $memAvailable kB")
        appendLine("SwapTotal:      2097148 kB")
        appendLine("SwapFree:       ${if (this@DemoScenario == BusyRunner) 1_780_000 else 2_097_148} kB")
        appendLine("@@df")
        appendLine("Filesystem     1024-blocks     Used Available Capacity Mounted on")
        appendLine("/dev/nvme0n1p1  $diskTotal $diskUsed ${diskTotal - diskUsed} 0% /")
        appendLine("@@ps")
        ps.forEach { appendLine(it) }
        appendLine("@@failed")
        failed.forEach { appendLine(it) }
        appendLine("@@docker")
        docker.forEach { appendLine(it) }
        appendLine("@@end")
    }
}
