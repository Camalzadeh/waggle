package io.github.camalzadeh.waggle.data.telegram

import io.github.camalzadeh.waggle.data.apiary.Apiary
import io.github.camalzadeh.waggle.data.apiary.HiveState
import io.github.camalzadeh.waggle.data.settings.TelegramSettings
import io.github.camalzadeh.waggle.data.settings.WaggleSettings
import io.github.camalzadeh.waggle.domain.monitor.HealthAssessment
import io.github.camalzadeh.waggle.domain.monitor.HealthLevel
import io.ktor.client.HttpClient
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.contentType
import io.ktor.http.isSuccess
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlin.time.Clock

data class DanceLogEntry(val hiveName: String, val text: String, val delivered: Boolean, val atEpochMillis: Long)

/**
 * Waggle Dance: tells the beekeeper on Telegram when a hive turns stressed, and when it calms down again.
 * Uses the plain Bot API over Ktor, so it is the same code on every platform.
 */
class WaggleDance(
    private val http: HttpClient,
    private val settings: WaggleSettings,
    private val apiary: Apiary,
    private val scope: CoroutineScope,
) {
    private val alerted = mutableSetOf<String>()
    private val _log = MutableStateFlow<List<DanceLogEntry>>(emptyList())
    val log: StateFlow<List<DanceLogEntry>> = _log.asStateFlow()

    fun start() {
        scope.launch {
            apiary.hives.collect { hives -> hives.forEach { inspect(it) } }
        }
    }

    suspend fun sendTest(config: TelegramSettings = settings.telegram.value): Result<Unit> =
        send(config, "🐝 *Waggle Dance test*\nYour Telegram is connected. I will dance here when a hive gets stressed.")

    private fun inspect(hive: HiveState) {
        val telegram = settings.telegram.value
        val snapshot = hive.snapshot ?: return
        val vitality = hive.vitality ?: return
        if (!telegram.enabled || !telegram.isConfigured) return
        val stressed = vitality < ALERT_BELOW
        when {
            stressed && hive.id !in alerted -> {
                alerted += hive.id
                val worst = HealthAssessment.cells(snapshot)
                    .filter { it.level >= HealthLevel.Stressed }
                    .joinToString("\n") { "• ${it.label}: ${it.valueText}" }
                report(hive.name, "🚨 *${hive.name}* is stressed. Colony Vitality $vitality/100\n$worst\n\nOpen Waggle and ask Guard Bee what happened.")
            }
            !stressed && vitality >= CALM_ABOVE && hive.id in alerted -> {
                alerted -= hive.id
                report(hive.name, "✅ *${hive.name}* is calm again. Colony Vitality $vitality/100")
            }
        }
    }

    private fun report(hiveName: String, text: String) {
        scope.launch {
            val result = send(settings.telegram.value, text)
            _log.update {
                (it + DanceLogEntry(hiveName, text, result.isSuccess, Clock.System.now().toEpochMilliseconds())).takeLast(50)
            }
        }
    }

    private suspend fun send(config: TelegramSettings, text: String): Result<Unit> = runCatching {
        val response = http.post("https://api.telegram.org/bot${config.botToken}/sendMessage") {
            contentType(ContentType.Application.Json)
            setBody(
                buildJsonObject {
                    put("chat_id", config.chatId)
                    put("text", text)
                    put("parse_mode", "Markdown")
                }.toString(),
            )
        }
        if (!response.status.isSuccess()) error("Telegram answered ${response.status.value}: ${response.bodyAsText().take(160)}")
    }

    private companion object {
        const val ALERT_BELOW = 55
        const val CALM_ABOVE = 70
    }
}
