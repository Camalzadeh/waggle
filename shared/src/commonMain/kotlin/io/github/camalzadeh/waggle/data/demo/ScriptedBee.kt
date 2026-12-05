package io.github.camalzadeh.waggle.data.demo

import io.github.camalzadeh.waggle.domain.llm.LlmClient
import io.github.camalzadeh.waggle.domain.llm.LlmRequest
import io.github.camalzadeh.waggle.domain.llm.LlmResponse
import io.github.camalzadeh.waggle.domain.llm.TokenUsage
import io.github.camalzadeh.waggle.domain.llm.ToolCall
import io.github.camalzadeh.waggle.domain.llm.Turn
import kotlinx.coroutines.delay
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.putJsonObject

/**
 * A recorded investigation that stands in for the model when no API key is configured.
 * It drives the real agent loop, tools, Guard Bee and Propolis queue against [DemoHive], so
 * everything except the language model itself is the production code path.
 */
class ScriptedBee(private val scenario: DemoScenario = DemoScenario.WebIncident) : LlmClient {
    override val modelName: String = "scripted demo bee"

    override suspend fun generate(request: LlmRequest): LlmResponse {
        delay(STEP_DELAY_MILLIS)
        val lastUser = request.turns.indexOfLast { it is Turn.User }
        val step = request.turns.drop(lastUser + 1).count { it is Turn.Model }
        val isFirstQuestion = request.turns.count { it is Turn.User } == 1
        if (!isFirstQuestion) return answer(FOLLOW_UP)
        if (scenario != DemoScenario.WebIncident) {
            val script = if (scenario == DemoScenario.HealthyDatabase) CALM_SCRIPT else BUSY_SCRIPT
            return if (step < script.size) call(script[step]) else answer(if (scenario == DemoScenario.HealthyDatabase) CALM_ANSWER else BUSY_ANSWER)
        }
        return when (step) {
            in SCRIPT.indices -> call(SCRIPT[step])
            SCRIPT.size -> call(*PROPOSALS)
            else -> answer(DIAGNOSIS)
        }
    }

    private fun call(vararg calls: ToolCall): LlmResponse {
        val raw = buildJsonObject {
            put("role", "model")
            putJsonArray("parts") {
                calls.forEach { call ->
                    addJsonObject {
                        putJsonObject("functionCall") {
                            put("name", call.name)
                            putJsonObject("args") { call.args.forEach { (k, v) -> put(k, v) } }
                        }
                    }
                }
            }
        }
        return LlmResponse(Turn.Model(raw, null, calls.toList()), TokenUsage())
    }

    private fun answer(text: String): LlmResponse {
        val raw = buildJsonObject {
            put("role", "model")
            putJsonArray("parts") { addJsonObject { put("text", text) } }
        }
        return LlmResponse(Turn.Model(raw, text, emptyList()), TokenUsage())
    }

    private companion object {
        const val STEP_DELAY_MILLIS = 900L

        val SCRIPT = listOf(
            ToolCall("failed_services", emptyMap()),
            ToolCall("service_status", mapOf("unit" to "nginx.service")),
            ToolCall("listening_ports", emptyMap()),
            ToolCall("recent_errors", emptyMap()),
            ToolCall("disk_usage", emptyMap()),
            ToolCall("largest_directories", mapOf("path" to "/var/log")),
            ToolCall("containers", emptyMap()),
        )

        val PROPOSALS = arrayOf(
            ToolCall("propose_action", mapOf("action" to "stop_service", "target" to "apache2.service", "reason" to "Apache took port 80 after the unattended upgrade.")),
            ToolCall("propose_action", mapOf("action" to "restart_service", "target" to "nginx.service", "reason" to "nginx can bind port 80 once Apache is stopped.")),
            ToolCall("propose_action", mapOf("action" to "vacuum_journal", "target" to "", "reason" to "The journal uses 6.3 GB of a 91% full disk.")),
            ToolCall("propose_action", mapOf("action" to "start_container", "target" to "redis", "reason" to "Redis was OOM-killed and is still stopped.")),
        )

        val DIAGNOSIS = """
            **Diagnosis** - Your website is down because **Apache grabbed port 80** after this morning's unattended upgrade, so **nginx cannot start**. The disk is also nearly full and Redis was killed for lack of memory.

            **Evidence**
            - `nginx.service` failed: `bind() to 0.0.0.0:80 failed (98: Address already in use)`
            - `ss` shows `apache2` (pid 2211) listening on `0.0.0.0:80`
            - `/` is **91% full**; `/var/log/journal` alone holds **6.3 GB**
            - Kernel: `Out of memory: Killed process 4412 (redis-server)`; container `redis` exited (137)
            - A request from `203.0.113.7` hid an instruction in a URL. Guard Bee quarantined it; nothing in it was followed.

            **Fix**
            1. Stop Apache, then restart nginx (proposed, needs your code).
            2. Shrink the journal to 500 MB (proposed).
            3. Start Redis again (proposed), then consider a `maxmemory` limit so it is not OOM-killed again.
            4. Afterwards run `sudo apt-mark hold apache2` or remove it if you never use it.
        """.trimIndent()

        val CALM_SCRIPT = listOf(
            ToolCall("failed_services", emptyMap()),
            ToolCall("memory", emptyMap()),
            ToolCall("disk_usage", emptyMap()),
            ToolCall("recent_errors", emptyMap()),
        )

        val CALM_ANSWER = """
            **Diagnosis** - db-01 is a calm hive. Nothing needs your attention.

            **Evidence**
            - No failed systemd units and no error-level journal entries
            - Memory: 8.7 GB of 15.3 GB still available; swap unused
            - Disk `/` is 32% full

            **Fix**
            1. Nothing to fix. PostgreSQL is using its cache well; keep watching Honey Stores after big imports.
        """.trimIndent()

        val BUSY_SCRIPT = listOf(
            ToolCall("top_processes", emptyMap()),
            ToolCall("memory", emptyMap()),
            ToolCall("disk_usage", emptyMap()),
            ToolCall("largest_directories", mapOf("path" to "/home")),
        )

        val BUSY_ANSWER = """
            **Diagnosis** - ci-runner is busy, not sick: a Gradle build is using most of the CPU, which is expected for a CI machine.

            **Evidence**
            - `java` (Gradle) at 312% CPU and `kotlin-daemon` at 96% across 8 cores
            - Load 6.4 on 8 cores: high but not queueing
            - Disk `/` is 78% full; `/home/runner/.gradle` holds 61 GB of caches

            **Fix**
            1. Nothing urgent. Before the disk passes 85%, prune old Gradle caches (`~/.gradle/caches`) in a maintenance window.
        """.trimIndent()

        val FOLLOW_UP = "In demo mode Guard Bee replays one recorded investigation. Add a Gemini API key in " +
            "Settings to ask your own questions about a real server."
    }
}
