package io.github.camalzadeh.waggle.data.llm

import io.github.camalzadeh.waggle.domain.llm.LlmClient
import io.github.camalzadeh.waggle.domain.llm.LlmException
import io.github.camalzadeh.waggle.domain.llm.LlmRequest
import io.github.camalzadeh.waggle.domain.llm.LlmResponse
import io.github.camalzadeh.waggle.domain.llm.TokenUsage
import io.github.camalzadeh.waggle.domain.llm.ToolCall
import io.github.camalzadeh.waggle.domain.llm.Turn
import io.github.camalzadeh.waggle.domain.llm.FunctionSpec

import io.ktor.client.HttpClient
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.contentType
import io.ktor.http.isSuccess
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.add
import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject

/**
 * Minimal Gemini `generateContent` client with function calling, written against the REST API
 * so it runs unchanged on every Kotlin target. The API key travels in a header, never in the URL.
 */
class GeminiClient(
    private val http: HttpClient,
    private val apiKey: String,
    override val modelName: String = DEFAULT_MODEL,
) : LlmClient {

    override suspend fun generate(request: LlmRequest): LlmResponse {
        val response = try {
            http.post("$BASE_URL/models/$modelName:generateContent") {
                header("x-goog-api-key", apiKey)
                contentType(ContentType.Application.Json)
                setBody(requestBody(request).toString())
            }
        } catch (e: Exception) {
            throw LlmException("Could not reach Gemini: ${e.message}", e)
        }
        val body = response.bodyAsText()
        if (!response.status.isSuccess()) {
            throw LlmException(errorMessage(response.status.value, body))
        }
        return parseResponse(json.parseToJsonElement(body).jsonObject)
    }

    internal fun requestBody(request: LlmRequest): JsonObject = buildJsonObject {
        putJsonObject("systemInstruction") {
            putJsonArray("parts") { addJsonObject { put("text", request.system) } }
        }
        put("contents", buildJsonArray { request.turns.forEach { add(turnToContent(it)) } })
        if (request.functions.isNotEmpty()) {
            putJsonArray("tools") {
                addJsonObject {
                    putJsonArray("functionDeclarations") {
                        request.functions.forEach { add(functionDeclaration(it)) }
                    }
                }
            }
        }
        putJsonObject("generationConfig") {
            put("temperature", request.temperature)
            if (request.jsonOutput) put("responseMimeType", "application/json")
        }
    }

    private fun turnToContent(turn: Turn): JsonObject = when (turn) {
        is Turn.User -> buildJsonObject {
            put("role", "user")
            putJsonArray("parts") { addJsonObject { put("text", turn.text) } }
        }
        is Turn.Model -> turn.raw
        is Turn.ToolResults -> buildJsonObject {
            put("role", "user")
            putJsonArray("parts") {
                turn.results.forEach { result ->
                    addJsonObject {
                        putJsonObject("functionResponse") {
                            put("name", result.name)
                            putJsonObject("response") { put("output", result.output) }
                        }
                    }
                }
            }
        }
    }

    private fun functionDeclaration(spec: FunctionSpec): JsonObject = buildJsonObject {
        put("name", spec.name)
        put("description", spec.description)
        if (spec.parameters.isNotEmpty()) {
            putJsonObject("parameters") {
                put("type", "OBJECT")
                putJsonObject("properties") {
                    spec.parameters.forEach { (name, description) ->
                        putJsonObject(name) {
                            put("type", "STRING")
                            put("description", description)
                        }
                    }
                }
                putJsonArray("required") { spec.parameters.forEach { add(it.first) } }
            }
        }
    }

    internal fun parseResponse(root: JsonObject): LlmResponse {
        val candidate = root["candidates"]?.jsonArray?.firstOrNull()?.jsonObject
            ?: throw LlmException("Gemini returned no candidates: ${root["promptFeedback"] ?: root}")
        val content = candidate["content"]?.jsonObject
            ?: throw LlmException("Gemini returned an empty answer (finish reason ${candidate["finishReason"]})")
        val parts = content["parts"]?.jsonArray ?: JsonArray(emptyList())
        val text = parts.mapNotNull { part ->
            val obj = part.jsonObject
            if (obj["thought"]?.jsonPrimitive?.contentOrNull == "true") null else obj["text"]?.jsonPrimitive?.contentOrNull
        }.joinToString("").ifBlank { null }
        val calls = parts.mapNotNull { part ->
            part.jsonObject["functionCall"]?.jsonObject?.let { call ->
                ToolCall(
                    name = call["name"]?.jsonPrimitive?.content.orEmpty(),
                    args = call["args"]?.jsonObject?.mapValues { (_, value) ->
                        (value as? JsonPrimitive)?.contentOrNull ?: value.toString()
                    }.orEmpty(),
                )
            }
        }
        val usage = root["usageMetadata"]?.jsonObject
        val raw = buildJsonObject {
            put("role", "model")
            put("parts", parts)
        }
        return LlmResponse(
            modelTurn = Turn.Model(raw, text, calls),
            usage = TokenUsage(
                promptTokens = usage?.get("promptTokenCount")?.jsonPrimitive?.intOrNull ?: 0,
                outputTokens = (usage?.get("candidatesTokenCount")?.jsonPrimitive?.intOrNull ?: 0) +
                    (usage?.get("thoughtsTokenCount")?.jsonPrimitive?.intOrNull ?: 0),
                cachedTokens = usage?.get("cachedContentTokenCount")?.jsonPrimitive?.intOrNull ?: 0,
            ),
        )
    }

    private fun errorMessage(status: Int, body: String): String {
        val message = runCatching {
            json.parseToJsonElement(body).jsonObject["error"]?.jsonObject?.get("message")?.jsonPrimitive?.content
        }.getOrNull()
        return when (status) {
            400, 403 -> "Gemini rejected the API key or request ($status): ${message ?: body.take(200)}"
            429 -> "Gemini rate limit reached (429). Wait a minute and try again."
            else -> "Gemini error $status: ${message ?: body.take(200)}"
        }
    }

    companion object {
        const val BASE_URL = "https://generativelanguage.googleapis.com/v1beta"
        const val DEFAULT_MODEL = "gemini-flash-latest"
        const val DEFAULT_GUARD_MODEL = "gemini-flash-lite-latest"
        private val json = Json { ignoreUnknownKeys = true }
    }
}

