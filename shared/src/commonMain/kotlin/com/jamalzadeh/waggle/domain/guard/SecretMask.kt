package com.jamalzadeh.waggle.domain.guard

/**
 * Hides secrets in server output before it reaches any AI model. Process command lines,
 * journals and container logs often carry passwords, tokens and connection strings; the
 * model never needs them to explain a problem, so they are replaced with `[hidden]`.
 */
object SecretMask {

    private const val HIDDEN = "[hidden]"

    private val rules: List<Pair<Regex, (MatchResult) -> String>> = listOf(
        // A whole private key block.
        Regex("-----BEGIN [A-Z ]*PRIVATE KEY-----[\\s\\S]*?(-----END [A-Z ]*PRIVATE KEY-----|$)") to { _ -> "$HIDDEN private key" },
        // password=..., token: ..., "api_key": "...", Authorization: ...
        Regex(
            "(?i)((?:pass(?:word|wd)?|pwd|secret|token|api[_-]?key|access[_-]?key|authorization|client[_-]?secret)" +
                "[\"']?\\s*[=:]\\s*[\"']?)(?!\\[hidden])(?!Bearer\\b)([^\\s\"',;&]{4,})",
        ) to { m -> m.groupValues[1] + HIDDEN },
        // --password value, --api-key value
        Regex("(?i)(--(?:password|passwd|token|api-key|secret)\\s+)([^\\s-][^\\s]{3,})") to { m -> m.groupValues[1] + HIDDEN },
        Regex("(?i)\\bBearer\\s+[A-Za-z0-9._~+/=-]{8,}") to { _ -> "Bearer $HIDDEN" },
        // scheme://user:password@host
        Regex("([a-zA-Z][a-zA-Z0-9+.-]*://[^\\s:/@]+:)[^\\s@/]+@") to { m -> m.groupValues[1] + HIDDEN + "@" },
        Regex("\\bAKIA[0-9A-Z]{16}\\b") to { _ -> HIDDEN },
        Regex("\\beyJ[A-Za-z0-9_-]{8,}\\.[A-Za-z0-9_-]{8,}\\.[A-Za-z0-9_-]{8,}") to { _ -> HIDDEN },
        Regex("\\b(?:ghp|gho|ghs|github_pat|glpat|xox[abpr]|sk|gsk|AIza)[_-][A-Za-z0-9_-]{16,}") to { _ -> HIDDEN },
        // Telegram bot tokens: 123456789:AA...
        Regex("\\b\\d{8,10}:[A-Za-z0-9_-]{35}\\b") to { _ -> HIDDEN },
    )

    fun mask(text: String): String = rules.fold(text) { acc, (pattern, replace) -> pattern.replace(acc, replace) }
}
