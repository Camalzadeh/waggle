package com.jamalzadeh.waggle.data.llm

import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import kotlinx.coroutines.delay

/**
 * Free tiers (Groq, Gemini) answer 429 when a minute's budget is used up, often in the middle
 * of an investigation. When the provider says the wait is short, wait and send the call again,
 * so the beekeeper still gets the final answer. Long waits (a daily limit) fail as before.
 */
internal object RateLimit {
    const val MAX_WAIT_MILLIS = 20_000L
    private const val ATTEMPTS = 3

    class Reply(val status: Int, val body: String)

    suspend fun send(call: suspend () -> HttpResponse): Reply {
        var attempt = 0
        while (true) {
            val response = call()
            val reply = Reply(response.status.value, response.bodyAsText())
            if (reply.status != 429 || ++attempt >= ATTEMPTS) return reply
            val wait = waitMillis(response.headers["Retry-After"], reply.body) ?: (2_000L * attempt)
            if (wait > MAX_WAIT_MILLIS) return reply
            delay(wait + 250)
        }
    }

    private val tryAgainIn = Regex("""(?:try again|retry) in (?:(\d+)m)?(\d+(?:\.\d+)?)(ms|s)""", RegexOption.IGNORE_CASE)

    /** The wait the provider asked for, from the Retry-After header or the error text. */
    fun waitMillis(retryAfter: String?, body: String): Long? {
        retryAfter?.trim()?.toDoubleOrNull()?.let { return (it * 1000).toLong() }
        val match = tryAgainIn.find(body) ?: return null
        val minutes = match.groupValues[1].toLongOrNull() ?: 0L
        val amount = match.groupValues[2].toDouble()
        val millis = if (match.groupValues[3].equals("ms", ignoreCase = true)) amount else amount * 1000
        return minutes * 60_000 + millis.toLong()
    }
}
