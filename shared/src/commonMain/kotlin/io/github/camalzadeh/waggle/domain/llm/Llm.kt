package io.github.camalzadeh.waggle.domain.llm

import kotlinx.serialization.json.JsonObject

/** A function the model may call. Parameters are all strings to keep validation simple. */
data class FunctionSpec(
    val name: String,
    val description: String,
    val parameters: List<Pair<String, String>> = emptyList(),
)

data class ToolCall(val name: String, val args: Map<String, String>, val id: String? = null)

data class ToolOutput(val name: String, val output: String, val callId: String? = null)

/** One entry of a conversation as the model sees it. */
sealed interface Turn {
    /** Rough size used for fold planning; about four characters per token. */
    val estimatedTokens: Double

    data class User(val text: String) : Turn {
        override val estimatedTokens: Double get() = text.length / 4.0
    }

    /** A model turn kept verbatim (including any provider signatures) so it can be replayed. */
    data class Model(val raw: JsonObject, val text: String?, val calls: List<ToolCall>) : Turn {
        override val estimatedTokens: Double
            get() = ((text?.length ?: 0) + calls.sumOf { it.name.length + it.args.toString().length }) / 4.0
    }

    data class ToolResults(val results: List<ToolOutput>) : Turn {
        override val estimatedTokens: Double get() = results.sumOf { it.output.length + it.name.length } / 4.0
    }
}

data class TokenUsage(val promptTokens: Int = 0, val outputTokens: Int = 0, val cachedTokens: Int = 0) {
    val total: Int get() = promptTokens + outputTokens
    operator fun plus(other: TokenUsage) = TokenUsage(
        promptTokens + other.promptTokens,
        outputTokens + other.outputTokens,
        cachedTokens + other.cachedTokens,
    )
}

data class LlmRequest(
    val system: String,
    val turns: List<Turn>,
    val functions: List<FunctionSpec> = emptyList(),
    val temperature: Double = 0.2,
    val jsonOutput: Boolean = false,
)

data class LlmResponse(
    val modelTurn: Turn.Model,
    val usage: TokenUsage,
) {
    val text: String? get() = modelTurn.text
    val calls: List<ToolCall> get() = modelTurn.calls
}

class LlmException(message: String, cause: Throwable? = null) : Exception(message, cause)

interface LlmClient {
    val modelName: String
    suspend fun generate(request: LlmRequest): LlmResponse
}
