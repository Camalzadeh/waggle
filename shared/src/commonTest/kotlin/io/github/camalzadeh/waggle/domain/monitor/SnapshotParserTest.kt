package io.github.camalzadeh.waggle.domain.monitor

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SnapshotParserTest {

    private val sample = """
        @@hostname
        web-01
        @@os
        Ubuntu 24.04.1 LTS
        @@uptime
        356425.71 1401234.20
        @@loadavg
        3.52 2.10 1.05 4/312 12345
        @@nproc
        2
        @@stat1
        cpu  1000 0 500 8000 500 0 0 0 0 0
        @@stat2
        cpu  1600 0 700 8100 600 0 0 0 0 0
        @@meminfo
        MemTotal:        4000000 kB
        MemAvailable:     600000 kB
        SwapTotal:       1000000 kB
        SwapFree:         250000 kB
        @@df
        Filesystem     1024-blocks     Used Available Capacity Mounted on
        /dev/sda1         41152736 37450000   3702736      92% /
        /dev/sda15          106858     6186    100672       6% /boot/efi
        /dev/sdb1        102400000 10240000  92160000      10% /var/lib/my data
        @@ps
          812 www-data  87.5  3.1 php-fpm8.3
          640 mysql     12.0 21.4 mysqld
            1 root       0.0  0.2 systemd
        @@failed
        ● nginx.service loaded failed failed A high performance web server
        @@docker
        redis	Exited (137) 2 hours ago	redis:7
        api	Up 3 days	ghcr.io/acme/api:1.4
        @@end
    """.trimIndent()

    @Test
    fun parsesAFullSnapshot() {
        val snapshot = SnapshotParser.parse(sample, collectedAtEpochMillis = 42L)

        assertEquals("web-01", snapshot.hostname)
        assertEquals("Ubuntu 24.04.1 LTS", snapshot.osName)
        assertEquals(356425L, snapshot.uptimeSeconds)
        assertEquals(2, snapshot.cpuCores)
        assertEquals(LoadAverage(3.52, 2.10, 1.05), snapshot.load)
        assertEquals(1.76, snapshot.loadPerCore, 1e-9)
        assertEquals(42L, snapshot.collectedAtEpochMillis)
    }

    @Test
    fun cpuUsageCountsIowaitAsIdle() {
        val snapshot = SnapshotParser.parse(sample, 0)
        // busy delta = 600 + 200 = 800, total delta = 1000
        assertEquals(80.0, assertNotNull(snapshot.cpuUsagePercent), 1e-9)
    }

    @Test
    fun cpuUsageIsNullWithoutTwoSamples() {
        assertNull(SnapshotParser.parseCpuUsage(listOf("cpu  1 2 3 4"), emptyList()))
        assertNull(SnapshotParser.parseCpuUsage(listOf("cpu  1 2 3 4"), listOf("cpu  1 2 3 4")))
    }

    @Test
    fun memoryUsesAvailableNotFree() {
        val memory = SnapshotParser.parse(sample, 0).memory
        assertEquals(3_400_000L, memory.usedKb)
        assertEquals(85.0, memory.usedPercent, 1e-9)
        assertEquals(75.0, memory.swapUsedPercent, 1e-9)
    }

    @Test
    fun diskParsingSkipsBootAndKeepsMountPointsWithSpaces() {
        val disks = SnapshotParser.parse(sample, 0).disks
        assertEquals(listOf("/", "/var/lib/my data"), disks.map { it.mountPoint })
        assertEquals("/", SnapshotParser.parse(sample, 0).fullestDisk?.mountPoint)
    }

    @Test
    fun processesServicesAndContainers() {
        val snapshot = SnapshotParser.parse(sample, 0)
        assertEquals(ProcessInfo(812, "www-data", 87.5, 3.1, "php-fpm8.3"), snapshot.processes.first())
        assertEquals(listOf("nginx.service"), snapshot.failedServices)
        assertEquals(2, snapshot.containers.size)
        assertTrue(!snapshot.containers[0].isRunning)
        assertTrue(snapshot.containers[1].isRunning)
    }

    @Test
    fun missingSectionsDegradeGracefully() {
        val snapshot = SnapshotParser.parse("@@hostname\nbox\n@@end", 0)
        assertEquals("box", snapshot.hostname)
        assertNull(snapshot.cpuUsagePercent)
        assertTrue(snapshot.disks.isEmpty())
        assertTrue(snapshot.failedServices.isEmpty())
        assertEquals(0.0, snapshot.memory.usedPercent)
    }

    @Test
    fun windowsLineEndingsAreTolerated() {
        val snapshot = SnapshotParser.parse(sample.replace("\n", "\r\n"), 0)
        assertEquals("web-01", snapshot.hostname)
        assertEquals(listOf("nginx.service"), snapshot.failedServices)
    }

    @Test
    fun healthCellsFlagTheProblems() {
        val snapshot = SnapshotParser.parse(sample, 0)
        val cells = HealthAssessment.cells(snapshot).associateBy { it.id }
        assertEquals(HealthLevel.Busy, cells.getValue("cpu").level)
        assertEquals(HealthLevel.Stressed, cells.getValue("disk").level)
        assertEquals(HealthLevel.Stressed, cells.getValue("services").level)
        assertEquals(HealthLevel.Stressed, cells.getValue("containers").level)
        assertTrue(HealthAssessment.score(snapshot) < 50)
    }

    @Test
    fun formatPadsDecimals() {
        assertEquals("3.50", 3.5.format(2))
        assertEquals("2.00", 2.0.format(2))
        assertEquals("1.23", 1.2345.format(2))
    }
}
