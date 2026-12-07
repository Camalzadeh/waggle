package com.jamalzadeh.waggle.data.llm

import com.jamalzadeh.waggle.domain.llm.LlmException
import kotlinx.coroutines.CancellationException

/** A network failure in words a beekeeper can act on. Cancellation (the Stop button) is passed through. */
internal fun reachError(service: String, e: Exception): Exception = when {
    e is CancellationException -> e

    e.message.orEmpty().contains("timeout", ignoreCase = true) ->
        LlmException("$service did not answer in time. Try again in a moment.", e)

    else -> LlmException("Could not reach $service: ${e.message}", e)
}
