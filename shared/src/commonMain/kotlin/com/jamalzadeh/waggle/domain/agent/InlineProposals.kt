package com.jamalzadeh.waggle.domain.agent

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

/**
 * Some models write a proposal as JSON inside their answer instead of calling `propose_action`.
 * This finds such blocks so they still reach Propolis (after the same validation as a real call)
 * instead of being lost as text.
 */
object InlineProposals {

    data class Found(val range: IntRange, val args: List<Map<String, String>>)

    private val FENCED = Regex("```[a-zA-Z]*\\s*([\\s\\S]*?)```")
    private val BARE = Regex("""\{[^{}]*"action"\s*:\s*"[^"]+"[^{}]*\}""")
    private val json = Json { isLenient = true }

    fun find(text: String): List<Found> {
        val fenced = FENCED.findAll(text).mapNotNull { match ->
            parse(match.groupValues[1]).takeIf { it.isNotEmpty() }?.let { Found(match.range, it) }
        }.toList()
        val bare = BARE.findAll(text)
            .filter { match -> fenced.none { match.range.first in it.range } }
            .mapNotNull { match -> parse(match.value).takeIf { it.isNotEmpty() }?.let { Found(match.range, it) } }
        return (fenced + bare).sortedBy { it.range.first }
    }

    /** Replaces every found block with the text [replacement] returns for it. */
    fun replace(text: String, found: List<Found>, replacement: (Found) -> String): String {
        val out = StringBuilder()
        var cursor = 0
        found.forEach { block ->
            out.append(text, cursor, block.range.first)
            out.append(replacement(block))
            cursor = block.range.last + 1
        }
        out.append(text, cursor, text.length)
        return out.toString()
    }

    private fun parse(source: String): List<Map<String, String>> {
        val element = runCatching { json.parseToJsonElement(source.trim()) }.getOrNull() ?: return emptyList()
        val objects = when (element) {
            is JsonObject -> listOf(element)
            is JsonArray -> element.filterIsInstance<JsonObject>()
            else -> emptyList()
        }
        return objects.map { obj -> obj.mapValues { (_, value) -> value.text() } }
            .filter { it["action"]?.let(HiveActionKind::fromId) != null }
    }

    private fun JsonElement.text(): String = (this as? JsonPrimitive)?.content ?: toString()
}
