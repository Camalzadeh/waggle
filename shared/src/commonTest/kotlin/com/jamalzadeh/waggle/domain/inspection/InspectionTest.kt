package com.jamalzadeh.waggle.domain.inspection

import com.jamalzadeh.waggle.data.demo.DemoInspection
import com.jamalzadeh.waggle.data.demo.DemoScenario
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class InspectionTest {

    private val now = 1_765_000_000L

    @Test
    fun onlyPlainAddressesBecomeSites() {
        assertEquals("https://example.com", InspectionScript.normalizeSite("example.com"))
        assertEquals("http://example.com:8080/health", InspectionScript.normalizeSite(" http://example.com:8080/health "))
        listOf("example.com/'; rm -rf /", "https://ex ample.com", "https://\$(id).com", "ftp://example.com", "https://-oProxy.com", "")
            .forEach { assertNull(InspectionScript.normalizeSite(it), it) }
    }

    @Test
    fun backupFolderMustBeAPlainAbsolutePath() {
        assertTrue(InspectionScript.isValidFolder("/srv/backups"))
        listOf("srv/backups", "/srv/'x'", "/srv/../etc", "/srv/\$HOME", "/a b").forEach { assertFalse(InspectionScript.isValidFolder(it), it) }
    }

    @Test
    fun theScriptQuotesEveryInputAndSkipsBadOnes() {
        val script = InspectionScript.build(listOf("example.com", "bad'site"), "/srv/backups")
        assertTrue("'https://example.com'" in script)
        assertTrue("-servername 'example.com' -connect 'example.com:443'" in script)
        assertTrue("find '/srv/backups'" in script)
        assertFalse("bad'site" in script)
        assertTrue(script.startsWith(InspectionScript.FIRST_LINE))
    }

    @Test
    fun parsesTheDemoWebServerBeforeTheFix() {
        val scenario = DemoScenario.WebIncident
        val raw = DemoInspection.output(scenario, shopUp = false, redisUp = false, now = now)
        val report = InspectionParser.parse(raw, DemoInspection.sites(scenario), DemoInspection.backupFolder(scenario), 0)

        assertEquals(now, report.takenAtEpochSeconds)
        assertEquals(listOf("api"), report.containers.map { it.name })
        assertEquals(3.12, report.containers.single().cpuPercent)
        assertNull(report.sites[0].status, "the shop is down")
        assertEquals(9, report.sites[1].tlsDaysLeft)
        assertEquals(1284, report.security.failedLogins24h)
        assertEquals(7, report.security.securityUpdates)
        assertEquals(12, report.security.bannedNow)
        assertTrue(report.security.rebootRequired)
        assertEquals(52L, report.backup?.ageHours)
        assertEquals(7, report.backup?.copies)

        val findings = report.findings
        assertEquals(FindingLevel.Problem, findings.first().level)
        assertTrue(findings.any { "ends in 9 days" in it.text })
        assertTrue(findings.any { "52 hours old" in it.text })
    }

    @Test
    fun theShopComesBackAfterTheFix() {
        val scenario = DemoScenario.WebIncident
        val raw = DemoInspection.output(scenario, shopUp = true, redisUp = true, now = now)
        val report = InspectionParser.parse(raw, DemoInspection.sites(scenario), DemoInspection.backupFolder(scenario), 0)
        assertEquals(200, report.sites[0].status)
        assertEquals(2, report.containers.size)
        assertTrue(report.findings.none { it.level == FindingLevel.Problem })
    }

    @Test
    fun missingToolsAreNotProblems() {
        val raw = "@@inspection\n@@docker\nnodocker\n@@sshfail\nnoaccess\n@@updates\nnone\n@@reboot\nno\n@@fail2ban\n@@now\n$now\n@@end\n"
        val report = InspectionParser.parse(raw, emptyList(), null, 0)
        assertFalse(report.dockerAvailable)
        assertNull(report.security.failedLogins24h)
        assertNull(report.security.pendingUpdates)
        assertNull(report.security.bannedNow)
        assertTrue(report.findings.isEmpty())
    }

    @Test
    fun theTelegramReportEscapesServerText() {
        val raw = "@@docker\nmy_app|10MiB / 1GiB|1.00%\n@@now\n$now\n"
        val report = InspectionParser.parse(raw, emptyList(), null, 0)
        val text = InspectionDigest.telegram("web_01", vitality = 90, snapshot = null, report = report)
        assertTrue("web\\_01" in text)
        assertTrue("my\\_app" in text)
        assertTrue("✅ All clear" in text)
    }
}
