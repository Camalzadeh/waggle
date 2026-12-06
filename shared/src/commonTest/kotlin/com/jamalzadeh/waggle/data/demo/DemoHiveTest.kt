package com.jamalzadeh.waggle.data.demo

import com.jamalzadeh.waggle.domain.monitor.HealthAssessment
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class DemoHiveTest {

    @Test
    fun theSealedFixesHealTheWebHive() = runTest {
        val hive = DemoHive(DemoScenario.WebIncident)
        val before = hive.snapshot()
        assertEquals(1, before.failedServices.size)
        assertTrue(HealthAssessment.score(before) < 50, "sick hive scored ${HealthAssessment.score(before)}")

        hive.run("sudo -n systemctl stop 'apache2.service'")
        hive.run("sudo -n systemctl restart 'nginx.service'")
        hive.run("sudo -n journalctl --vacuum-size=500M")
        hive.run("docker start 'redis'")

        val after = hive.snapshot()
        assertEquals(0, after.failedServices.size)
        assertTrue(HealthAssessment.score(after) >= 75, "healed hive scored ${HealthAssessment.score(after)}")
    }

    @Test
    fun foragersSeeTheSameHealedHive() = runTest {
        val hive = DemoHive(DemoScenario.WebIncident)
        val ps = "ps -eo pid,user,pcpu,pmem,etime,comm --sort=-pcpu"
        assertTrue("apache2" in hive.run(ps).stdout)

        hive.run("sudo -n systemctl stop 'apache2.service'")
        hive.run("sudo -n systemctl restart 'nginx.service'")

        val after = hive.run(ps).stdout
        assertTrue("apache2" !in after && "nginx" in after, after)
        assertTrue("87.5" !in after, "php-fpm still looks busy: $after")
        assertTrue("1465" in hive.run("free -m").stdout)
    }

    @Test
    fun aUnitThatDoesNotExistFailsLikeOnARealServer() = runTest {
        val hive = DemoHive(DemoScenario.WebIncident)
        val wrong = hive.run("sudo -n systemctl restart 'php7.3-fpm.service'")
        assertEquals(5, wrong.exitCode)
        assertTrue("not found" in wrong.stderr)
        assertEquals(0, hive.run("sudo -n systemctl restart 'php8.3-fpm.service'").exitCode)
    }
}
