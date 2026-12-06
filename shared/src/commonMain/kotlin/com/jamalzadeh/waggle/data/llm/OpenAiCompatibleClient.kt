package com.jamalzadeh.waggle.data.llm

import com.jamalzadeh.waggle.domain.llm.LlmClient
import com.jamalzadeh.waggle.domain.llm.LlmException
import com.jamalzadeh.waggle.domain.llm.LlmRequest
import com.jamalzadeh.waggle.domain.llm.LlmResponse
import com.jamalzadeh.waggle.domain.llm.TokenUsage
import com.jamalzadeh.waggle.domain.llm.ToolCall
import com.jamalzadeh.waggle.domain.llm.Turn
import io.ktor.client.HttpClient
import io.ktor.client.request.bearerAuth
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.contentType
import io.ktor.http.isSuccess
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonNull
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
 * Client for any OpenAI-compatible Chat Completions endpoint: Groq (the default), OpenAI,
 * OpenRouter or a local Ollama server. Pure common Kotlin on top of Ktor.
 */
class OpenAiCompatibleClient(
    private val http: HttpClient,
    private val apiKey: String,
    override val modelName: String,
    private val baseUrl: String = GROQ_BASE_URL,
) : LlmClient {

    override suspend fun generate(request: LlmRequest): LlmResponse {
        val response = try {
            http.post("${baseUrl.trimEnd('/')}/chat/completions") {
                if (apiKey.isNotBlank()) bearerAuth(apiKey)
                contentType(ContentType.Application.Json)
                setBody(requestBody(request).toString())
            }
        } catch (e: Exception) {
            throw LlmException("Could not reach $baseUrl: ${e.message}", e)
        }
        val body = response.bodyAsText()
        if (!response.status.isSuccess()) throw LlmException(errorMessage(response.status.value, body))
        return parseResponse(json.parseToJsonElement(body).jsonObject)
    }

    internal fun requestBody(request: LlmRequest): JsonObject = buildJsonObject {
        put("model", modelName)
        put("temperature", request.temperature)
        put(
            "messages",
            buildJsonArray {
                addJsonObject {
                    put("role", "system")
                    put("content", request.system)
                }
                request.turns.forEach { turn -> messagesFor(turn).forEach { add(it) } }
            },
        )
        if (request.functions.isNotEmpty()) {
            putJsonArray("tools") {
                request.functions.forEach { spec ->
                    addJsonObject {
                        put("type", "function")
                        putJsonObject("function") {
                            put("name", spec.name)
                            put("description", spec.description)
                            putJsonObject("parameters") {
                                put("type", "object")
                                putJsonObject("properties") {
                                    spec.parameters.forEach { (name, description) ->
                                        putJsonObject(name) {
                                            put("type", "string")
                                            put("description", description)
                                        }
                                    }
                                }
                                putJsonArray("required") { spec.parameters.forEach { add(it.first) } }
                            }
                        }
                    }
                }
            }
        }
        if (request.jsonOutput) putJsonObject("response_format") { put("type", "json_object") }
    }

    private fun messagesFor(turn: Turn): List<JsonObject> = when (turn) {
        is Turn.User -> listOf(
            buildJsonObject {
                put("role", "user")
                put("content", turn.text)
            },
        )
        is Turn.Model -> listOf(
            buildJsonObject {
                put("role", "assistant")
                put("content", turn.text?.let { JsonPrimitive(it) } ?: JsonNull)
                if (turn.calls.isNotEmpty()) {
                    putJsonArray("tool_calls") {
                        turn.calls.forEachIndexed { index, call ->
                            addJsonObject {
                                put("id", call.id ?: "call_$index")
                                put("type", "function")
                                putJsonObject("function") {
                                    put("name", call.name)
                                    put("arguments", JsonObject(call.args.mapValues { JsonPrimitive(it.value) }).toString())
                                }
                            }
                        }
                    }
                }
            },
        )
        is Turn.ToolResults -> turn.results.mapIndexed { index, result ->
            buildJsonObject {
                put("role", "tool")
                put("tool_call_id", result.callId ?: "call_$index")
                put("content", result.output)
            }
        }
    }

    internal fun parseResponse(root: JsonObject): LlmResponse {
        val message = root["choices"]?.jsonArray?.firstOrNull()?.jsonObject?.get("message")?.jsonObject
            ?: throw LlmException("The model returned no choices")
        val text = message["content"]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() }
        val calls = message["tool_calls"]?.jsonArray?.mapNotNull { element ->
            val call = element.jsonObject
            val function = call["function"]?.jsonObject ?: return@mapNotNull null
            val arguments = function["arguments"]?.jsonPrimitive?.contentOrNull.orEmpty()
            val args = runCatching { json.parseToJsonElement(arguments.ifBlank { "{}" }).jsonObject }
                .getOrDefault(JsonObject(emptyMap()))
                .mapValues { (_, value) -> (value as? JsonPrimitive)?.contentOrNull ?: value.toString() }
                // Some models send {"": {}} for tools without parameters.
                .filter { (key, value) -> key.isNotBlank() && value != "{}" }
            ToolCall(
                name = function["name"]?.jsonPrimitive?.content.orEmpty(),
                args = args,
                id = call["id"]?.jsonPrimitive?.contentOrNull,
            )
        }.orEmpty()
        val usage = root["usage"]?.jsonObject
        return LlmResponse(
            modelTurn = Turn.Model(message, text, calls),
            usage = TokenUsage(
                promptTokens = usage?.get("prompt_tokens")?.jsonPrimitive?.intOrNull ?: 0,
                outputTokens = usage?.get("completion_tokens")?.jsonPrimitive?.intOrNull ?: 0,
                cachedTokens = usage?.get("prompt_tokens_details")?.jsonObject
                    ?.get("cached_tokens")?.jsonPrimitive?.intOrNull ?: 0,
            ),
        )
    }

    private fun errorMessage(status: Int, body: String): String {
        val message = runCatching {
            json.parseToJsonElement(body).jsonObject["error"]?.jsonObject?.get("message")?.jsonPrimitive?.content
        }.getOrNull() ?: body.take(200)
        return when (status) {
            401, 403 -> "The API key was rejected ($status). Check it in the Beekeeper's Kit."
            404 -> "Model '$modelName' was not found. Pick another model in the Beekeeper's Kit. ($message)"
            429 -> "Rate limit reached (429). The free tier allows a limited number of calls per minute; wait a moment."
            else -> "Model error $status: $message"
        }
    }

    companion object {
        const val GROQ_BASE_URL = "https://api.groq.com/openai/v1"
        const val GROQ_DEFAULT_MODEL = "openai/gpt-oss-120b"
        const val GROQ_GUARD_MODEL = "openai/gpt-oss-20b"
        private val json = Json { ignoreUnknownKeys = true }
    }
}
