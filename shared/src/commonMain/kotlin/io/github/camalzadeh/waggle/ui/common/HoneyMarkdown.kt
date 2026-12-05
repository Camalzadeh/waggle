package io.github.camalzadeh.waggle.ui.common

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import io.github.camalzadeh.waggle.ui.components.HexagonShape

/**
 * Renders the small markdown subset Guard Bee answers with: paragraphs, `-` bullets,
 * numbered steps, **bold** and `code`.
 */
@Composable
fun HoneyMarkdown(text: String, modifier: Modifier = Modifier) {
    val accent = MaterialTheme.colorScheme.primary
    val codeBackground = MaterialTheme.colorScheme.surfaceVariant
    Column(modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        text.lines().filter { it.isNotBlank() }.forEach { raw ->
            val line = raw.trim()
            val bullet = line.startsWith("- ") || line.startsWith("* ") || line.startsWith("• ")
            val numbered = Regex("""^(\d+)[.)]\s+""").find(line)
            when {
                bullet -> Row(verticalAlignment = Alignment.Top) {
                    Box(
                        Modifier.padding(top = 7.dp).size(8.dp).background(accent, HexagonShape()),
                    )
                    Box(Modifier.width(10.dp))
                    Text(inline(line.drop(2), accent, codeBackground), style = MaterialTheme.typography.bodyMedium)
                }
                numbered != null -> Row(verticalAlignment = Alignment.Top) {
                    Text(
                        numbered.groupValues[1] + ".",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Bold,
                        color = accent,
                        modifier = Modifier.width(22.dp),
                    )
                    Text(inline(line.substring(numbered.range.last + 1), accent, codeBackground), style = MaterialTheme.typography.bodyMedium)
                }
                else -> Text(inline(line, accent, codeBackground), style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}

private val TOKEN = Regex("""\*\*(.+?)\*\*|`([^`]+)`""")

private fun inline(text: String, accent: androidx.compose.ui.graphics.Color, codeBackground: androidx.compose.ui.graphics.Color): AnnotatedString =
    buildAnnotatedString {
        var last = 0
        TOKEN.findAll(text).forEach { match ->
            append(text.substring(last, match.range.first))
            val bold = match.groupValues[1]
            if (bold.isNotEmpty()) {
                withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = accent)) { append(bold) }
            } else {
                withStyle(SpanStyle(fontFamily = FontFamily.Monospace, background = codeBackground)) {
                    append(" ${match.groupValues[2]} ")
                }
            }
            last = match.range.last + 1
        }
        append(text.substring(last))
    }
