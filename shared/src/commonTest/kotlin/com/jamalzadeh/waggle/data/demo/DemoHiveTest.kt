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
}
