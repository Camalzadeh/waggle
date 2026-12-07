package com.jamalzadeh.waggle.ui.common

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import com.mikepenz.markdown.m3.Markdown
import com.mikepenz.markdown.m3.markdownColor
import com.mikepenz.markdown.m3.markdownTypography

/**
 * Renders a model's answer as GitHub-flavoured markdown (headings, lists, tables, code blocks,
 * links) with the multiplatform-markdown-renderer library, in the app's colours.
 */
@Composable
fun HoneyMarkdown(text: String, modifier: Modifier = Modifier) {
    val content = remember(text) { forMarkdown(text) }
    val type = MaterialTheme.typography
    val accent = MaterialTheme.colorScheme.primary
    Markdown(
        content = content,
        colors = markdownColor(text = MaterialTheme.colorScheme.onSurface),
        typography = markdownTypography(
            h1 = type.titleLarge.copy(color = accent, fontWeight = FontWeight.Bold),
            h2 = type.titleMedium.copy(color = accent, fontWeight = FontWeight.Bold),
            h3 = type.titleSmall.copy(color = accent, fontWeight = FontWeight.Bold),
            h4 = type.titleSmall.copy(color = accent),
            h5 = type.bodyLarge.copy(color = accent),
            h6 = type.bodyMedium.copy(color = accent),
            paragraph = type.bodyMedium,
            text = type.bodyMedium,
            bullet = type.bodyMedium,
            list = type.bodyMedium,
            ordered = type.bodyMedium,
        ),
        modifier = modifier,
    )
}

/** Models sometimes break lines with HTML tags, which markdown would print as text. */
internal fun forMarkdown(text: String): String =
    text.replace("\r\n", "\n").replace(Regex("""(?i)<br\s*/?>"""), "  \n").replace("&nbsp;", " ")
