package com.jamalzadeh.waggle.data.demo

/**
 * Recorded Hive Inspection answers for the Demo Apiary. web-01's shop comes back once
 * nginx is restarted, so the inspection tells the same story as the Honeycomb.
 */
internal object DemoInspection {

    fun sites(scenario: DemoScenario): List<String> = when (scenario) {
        DemoScenario.WebIncident -> listOf("https://shop.web-01.example/", "https://api.web-01.example/health")
        DemoScenario.HealthyDatabase -> emptyList()
        DemoScenario.BusyRunner -> listOf("https://ci.example.dev/")
    }

    fun backupFolder(scenario: DemoScenario): String? = when (scenario) {
        DemoScenario.WebIncident -> "/srv/backups"
        DemoScenario.HealthyDatabase -> "/var/backups/postgres"
        DemoScenario.BusyRunner -> null
    }

    fun output(scenario: DemoScenario, shopUp: Boolean, redisUp: Boolean, now: Long): String = buildString {
        fun section(name: String, vararg lines: String) {
            appendLine("@@$name")
            lines.forEach(::appendLine)
        }
        val day = 86_400L
        section("inspection")
        when (scenario) {
            DemoScenario.WebIncident -> {
                section("uptime", "up 4 days, 2 hours, 11 minutes")
                section("docker", *listOfNotNull("api|182.4MiB / 3.81GiB|3.12%", if (redisUp) "redis|64.2MiB / 3.81GiB|0.41%" else null).toTypedArray())
                section("sshfail", "1284")
                section("updates", "23", "7")
                section("reboot", "yes")
                section("fail2ban", "   |- Currently banned:\t12", "   `- Total banned:\t341")
                section("site 0", if (shopUp) "200 0.184" else "000 0.002")
                section("tls 0", *if (shopUp) arrayOf("${now + 61 * day + 3_600}") else emptyArray())
                section("site 1", "200 0.092")
                section("tls 1", "${now + 9 * day + 7_200}")
                section("backup", "${now - 52 * 3_600}.0 1395864371 shop-20261204-023000.sql.gz", "count 7")
            }

            DemoScenario.HealthyDatabase -> {
                section("uptime", "up 3 weeks, 1 day, 3 hours")
                section("docker", "nodocker")
                section("sshfail", "37")
                section("updates", "0", "0")
                section("reboot", "no")
                section("fail2ban", "   |- Currently banned:\t2", "   `- Total banned:\t58")
                section("backup", "${now - 6 * 3_600}.0 432013312 orders-20261206-023000.dump", "count 14")
            }

            DemoScenario.BusyRunner -> {
                section("uptime", "up 6 days, 19 hours, 40 minutes")
                section("docker", "gradle-cache|2.1GiB / 15.6GiB|40.20%", "registry-mirror|310MiB / 15.6GiB|1.52%")
                section("sshfail", "0")
                section("updates", "4", "0")
                section("reboot", "no")
                section("fail2ban")
                section("site 0", "200 1.214")
                section("tls 0", "${now + 64 * day}")
            }
        }
        section("now", "$now")
        section("end")
    }
}
