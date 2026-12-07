package com.jamalzadeh.waggle.domain.agent

import com.jamalzadeh.waggle.domain.guard.Quarantined
import com.jamalzadeh.waggle.domain.llm.TokenUsage

/** Everything the UI needs to animate an investigation step by step. */
sealed interface AgentEvent {
    data class Thinking(val step: Int) : AgentEvent
    data class ForagerOut(val tool: String, val args: Map<String, String>) : AgentEvent
    data class ForagerBack(val tool: String, val output: String) : AgentEvent
    data class IntruderBlocked(val source: String, val lines: List<Quarantined>, val layer: String) : AgentEvent
    data class Proposed(val proposal: ActionProposal) : AgentEvent
    data class ContextFolded(
        val turnsFolded: Int,
        val tokensBefore: Int,
        val tokensAfter: Int,
        /** Tokens spent by the summarisation call itself. */
        val usage: TokenUsage = TokenUsage(),
    ) : AgentEvent
    data class Answer(val text: String) : AgentEvent
    data class Failed(val message: String) : AgentEvent
    data class Usage(val agent: TokenUsage, val guard: TokenUsage) : AgentEvent
}
