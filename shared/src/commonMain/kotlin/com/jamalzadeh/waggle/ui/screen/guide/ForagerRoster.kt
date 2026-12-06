package com.jamalzadeh.waggle.ui.screen.guide

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.jamalzadeh.waggle.domain.fieldguide.FieldGuide
import com.jamalzadeh.waggle.ui.components.Bee
import com.jamalzadeh.waggle.ui.components.BeeRole
import com.jamalzadeh.waggle.ui.theme.HiveColors

/**
 * Every forager with the tool it runs. A grid when there is room; on a phone one row that
 * scrolls sideways, so twelve bees do not turn into another long list.
 */
@Composable
internal fun ForagerRoster(
    query: String,
    faded: Boolean,
    onOpen: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val foragers = FieldGuide.foragerNames.entries.toList()
    val alpha by animateFloatAsState(if (faded) 0.3f else 1f, tween(260), label = "roster")
    Column(modifier.fillMaxWidth().graphicsLayer { this.alpha = alpha }, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Bee(BeeRole.Forager, size = 26.dp)
            Spacer(Modifier.width(10.dp))
            Text(
                "The forager bees",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Text(
                "${foragers.size} tools",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            if (maxWidth < 560.dp) {
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    foragers.forEach { (tool, name) -> ForagerPill(tool, name, query, onOpen, Modifier.width(196.dp)) }
                }
            } else {
                val columns = (maxWidth / 210.dp).toInt().coerceIn(2, 4)
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    foragers.chunked(columns).forEach { row ->
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            row.forEach { (tool, name) -> ForagerPill(tool, name, query, onOpen, Modifier.weight(1f)) }
                            repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ForagerPill(tool: String, name: String, query: String, onOpen: () -> Unit, modifier: Modifier) {
    val scheme = MaterialTheme.colorScheme
    val found = query.isNotBlank() && matchesForager(tool, name, query)
    val alpha by animateFloatAsState(if (query.isBlank() || found) 1f else 0.3f, tween(260), label = "pill")
    val shape = RoundedCornerShape(16.dp)
    Row(
        modifier
            .graphicsLayer { this.alpha = alpha }
            .clip(shape)
            .background(scheme.surfaceContainerHigh.copy(alpha = 0.92f))
            .border(1.dp, if (found) HiveColors.Pollen else HiveColors.Pollen.copy(alpha = 0.22f), shape)
            .clickable(onClick = onOpen)
            .padding(horizontal = 12.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Bee(BeeRole.Forager, size = 24.dp, flapping = false)
        Spacer(Modifier.width(10.dp))
        Column {
            Text(
                name,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                tool,
                style = MaterialTheme.typography.labelSmall,
                fontFamily = FontFamily.Monospace,
                color = scheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
