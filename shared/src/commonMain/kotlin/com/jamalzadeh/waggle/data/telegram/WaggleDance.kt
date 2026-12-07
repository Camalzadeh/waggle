package com.jamalzadeh.waggle.data.telegram

import com.jamalzadeh.waggle.data.apiary.Apiary
import com.jamalzadeh.waggle.data.apiary.HiveState
import com.jamalzadeh.waggle.data.apiary.HiveStatus
import com.jamalzadeh.waggle.domain.inspection.InspectionDigest
import com.jamalzadeh.waggle.data.settings.TelegramSettings
import com.jamalzadeh.waggle.data.settings.WaggleSettings
import com.jamalzadeh.waggle.domain.monitor.HealthAssessment
import com.jamalzadeh.waggle.domain.monitor.HealthLevel
import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.contentType
import io.ktor.http.isSuccess
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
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
        scope.launch {
            while (isActive) {
                sendDailyReportIfDue()
                delay(60_000)
            }
        }
    }

    /** Runs a Hive Inspection and sends it to Telegram, like the daily report of a server. */
    suspend fun sendInspection(hiveId: String): Result<Unit> {
        val config = settings.telegram.value
        if (!config.isConfigured) return Result.failure(IllegalStateException("Set up Waggle Dance in the Beekeeper's Kit first."))
        val hive = apiary.state(hiveId) ?: return Result.failure(IllegalStateException("Unknown hive."))
        val report = apiary.inspect(hiveId).getOrElse { return Result.failure(it) }
        return send(config, InspectionDigest.telegram(hive.name, hive.vitality, hive.snapshot, report)).also { result ->
            _log.update {
                (it + DanceLogEntry(hive.name, "Hive Inspection", result.isSuccess, Clock.System.now().toEpochMilliseconds())).takeLast(50)
            }
        }
    }

    /** Once a day at the chosen hour: one report per connected server (demo hives are left out). */
    private suspend fun sendDailyReportIfDue() {
        val config = settings.telegram.value
        if (!config.isConfigured || config.dailyHour !in 0..23 || localHour() != config.dailyHour) return
        val today = localDate()
        if (settings.lastDailyReport == today) return
        val live = apiary.hives.value.filter { !it.isDemo && it.status == HiveStatus.Live }
        if (live.isEmpty()) return
        settings.lastDailyReport = today
        live.forEach { sendInspection(it.id) }
    }

    suspend fun sendTest(config: TelegramSettings = settings.telegram.value): Result<Unit> =
        send(config, "🐝 *Waggle Dance test*\nYour Telegram is connected. I will dance here when a hive gets stressed.")

    /**
     * Finds the chat of the newest message sent to the bot, so the beekeeper never has to
     * copy a chat id from a raw API page.
     */
    suspend fun findChatId(botToken: String): Result<FoundChat> = runCatching {
        val response = http.get("https://api.telegram.org/bot$botToken/getUpdates")
        if (!response.status.isSuccess()) error("Telegram answered ${response.status.value}. Is the bot token right?")
        val updates = Json.parseToJsonElement(response.bodyAsText()).jsonObject["result"]?.jsonArray.orEmpty()
        updates.reversed().firstNotNullOfOrNull { update ->
            val obj = update.jsonObject
            val message = obj["message"] ?: obj["edited_message"] ?: obj["my_chat_member"] ?: obj["channel_post"]
            val chat = message?.jsonObject?.get("chat")?.jsonObject ?: return@firstNotNullOfOrNull null
            val id = chat["id"]?.jsonPrimitive?.content ?: return@firstNotNullOfOrNull null
            val title = listOfNotNull(
                chat["title"]?.jsonPrimitive?.content,
                chat["first_name"]?.jsonPrimitive?.content,
                chat["username"]?.jsonPrimitive?.content?.let { "@$it" },
            ).firstOrNull() ?: id
            FoundChat(id, title)
        } ?: error("No message yet. Send any message to your bot in Telegram, then try again.")
    }.hidingToken(botToken)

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
    }.hidingToken(config.botToken)

    private companion object {
        /** Network errors can quote the request URL, which contains the bot token. */
        fun <T> Result<T>.hidingToken(token: String): Result<T> {
            val message = exceptionOrNull()?.message ?: return this
            return if (token.isBlank() || token !in message) this else Result.failure(IllegalStateException(message.replace(token, "<bot token>")))
        }

        const val ALERT_BELOW = 55
        const val CALM_ABOVE = 70
    }
}

/** The chat that last wrote to the bot: its id, and a name the beekeeper can recognise. */
data class FoundChat(val id: String, val title: String)
