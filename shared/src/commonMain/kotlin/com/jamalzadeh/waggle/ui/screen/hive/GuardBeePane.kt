package com.jamalzadeh.waggle.ui.screen.hive

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AddComment
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.jamalzadeh.waggle.data.apiary.ChatItem
import com.jamalzadeh.waggle.data.apiary.PastChat
import com.jamalzadeh.waggle.data.apiary.SessionState
import com.jamalzadeh.waggle.domain.fieldguide.FieldGuide
import com.jamalzadeh.waggle.domain.guard.GuardStats
import com.jamalzadeh.waggle.ui.common.HoneyMarkdown
import com.jamalzadeh.waggle.ui.components.Bee
import com.jamalzadeh.waggle.ui.components.BeeRole
import com.jamalzadeh.waggle.ui.components.CappedComb
import com.jamalzadeh.waggle.ui.components.ForagerFlight
import com.jamalzadeh.waggle.ui.components.InfoBadge
import com.jamalzadeh.waggle.ui.components.RobberBlocked
import com.jamalzadeh.waggle.ui.theme.HiveColors
import kotlinx.coroutines.delay
import androidx.compose.foundation.lazy.items as pastItems

private val SUGGESTIONS = listOf(
    "Why is my website down?",
    "Give me a quick health check",
    "Is my disk getting full?",
    "Anything suspicious in the logs?",
)

/** Guard Bee's conversation, with its entrance log and the foragers in flight. */
@Composable
fun GuardBeePane(
    chat: SessionState,
    stats: GuardStats,
    onAsk: (String) -> Unit,
    onStop: () -> Unit,
    onReset: () -> Unit,
    onOpenPropolis: () -> Unit,
    modifier: Modifier = Modifier,
    history: List<PastChat> = emptyList(),
    onOpenPast: (String) -> Unit = {},
    onForgetPast: (String) -> Unit = {},
) {
    var showHistory by rememberSaveable { mutableStateOf(false) }
    if (showHistory) {
        HistoryDialog(
            history,
            onOpen = {
                showHistory = false
                onOpenPast(it)
            },
            onForget = onForgetPast,
            onDismiss = { showHistory = false },
        )
    }
    var input by rememberSaveable { mutableStateOf("") }
    val listState = rememberLazyListState()
    LaunchedEffect(chat.items.size) {
        if (chat.items.isNotEmpty()) listState.animateScrollToItem(chat.items.size)
    }
    Column(modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        GuardHeader(chat, onReset, hasHistory = history.isNotEmpty(), onHistory = { showHistory = true })
        HiveEntrance(chat)
        EntranceLog(stats, chat)
        LazyColumn(
            state = listState,
            modifier = Modifier.weight(1f).fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (chat.items.isEmpty()) item { Welcome(onAsk) }
            items(chat.items, key = { it.key }) { item -> ChatRow(item, onOpenPropolis) }
            item { Spacer(Modifier.height(8.dp)) }
        }
        if (chat.running) LinearProgressIndicator(Modifier.fillMaxWidth().clip(RoundedCornerShape(2.dp)))
        Row(Modifier.fillMaxWidth().padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = input,
                onValueChange = { input = it },
                placeholder = { Text("Ask Guard Bee about this hive…") },
                modifier = Modifier.weight(1f),
                maxLines = 3,
                shape = RoundedCornerShape(20.dp),
            )
            Spacer(Modifier.width(8.dp))
            if (chat.running) {
                FilledIconButton(onClick = onStop) { Icon(Icons.Filled.Stop, contentDescription = "Stop") }
            } else {
                FilledIconButton(
                    enabled = input.isNotBlank(),
                    onClick = {
                        onAsk(input)
                        input = ""
                    },
                ) { Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Ask") }
            }
        }
    }
}

/**
 * The strip in front of the hive: foragers fly out while Guard Bee works, and each blocked
 * robber bee plays its short scene here.
 */
@Composable
private fun HiveEntrance(chat: SessionState) {
    var robberVisible by remember { mutableStateOf(false) }
    LaunchedEffect(chat.robbersBlocked) {
        if (chat.robbersBlocked > 0) {
            robberVisible = true
            delay(2_400)
            robberVisible = false
        }
    }
    Box(Modifier.fillMaxWidth().height(76.dp).clipToBounds()) {
        Crossfade(robberVisible, label = "entrance") { robber ->
            if (robber) {
                RobberBlocked(trigger = chat.robbersBlocked, modifier = Modifier.fillMaxSize())
            } else {
                ForagerFlight(
                    active = chat.activeForager != null,
                    label = chat.activeForager?.let { "$it is out foraging…" } ?: if (chat.running) "Guard Bee is thinking…" else null,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
    }
}

@Composable
private fun GuardHeader(chat: SessionState, onReset: () -> Unit, hasHistory: Boolean, onHistory: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Bee(BeeRole.Guard, size = 40.dp)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Guard Bee", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                InfoBadge(FieldGuide.GuardBee.name, FieldGuide.GuardBee.onYourServer)
            }
            Text(
                chat.brain.ifEmpty { "Ready" },
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        IconButton(onClick = onHistory, enabled = hasHistory && !chat.running) {
            Icon(Icons.Filled.History, contentDescription = "Earlier investigations")
        }
        IconButton(onClick = onReset, enabled = chat.items.isNotEmpty() && !chat.running) {
            Icon(Icons.Filled.AddComment, contentDescription = "New investigation")
        }
    }
}

/** Earlier investigations on this hive: open one to read or continue it, or delete it. */
@Composable
private fun HistoryDialog(history: List<PastChat>, onOpen: (String) -> Unit, onForget: (String) -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Earlier investigations") },
        text = {
            if (history.isEmpty()) {
                Text("Nothing here yet. Starting a new investigation keeps the current one here.")
            } else {
                LazyColumn(Modifier.heightIn(max = 420.dp)) {
                    pastItems(history, key = { it.id }) { past ->
                        Column(Modifier.fillMaxWidth().clickable { onOpen(past.id) }.padding(vertical = 8.dp)) {
                            Text(past.title, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    "${past.date} · ${past.questions} question${if (past.questions == 1) "" else "s"}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.weight(1f),
                                )
                                TextButton(onClick = { onOpen(past.id) }) { Text("Open") }
                                TextButton(onClick = { onForget(past.id) }) { Text("Delete", color = MaterialTheme.colorScheme.error) }
                            }
                        }
                        HorizontalDivider()
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } },
    )
}

@Composable
private fun EntranceLog(stats: GuardStats, chat: SessionState) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    Card(
        Modifier.fillMaxWidth().padding(vertical = 6.dp).animateContentSize().clickable { expanded = !expanded },
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
    ) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Entrance log", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Spacer(Modifier.width(10.dp))
                Stat("${stats.screenings}", "checked")
                Stat("${stats.linesBlocked}", "robbers", HiveColors.Sting)
                Stat("${stats.foldCalls}", "cappings")
                Spacer(Modifier.weight(1f))
                CappedComb(capped = stats.foldedTurns, open = (stats.screenings - stats.foldedTurns).coerceAtLeast(0))
            }
            AnimatedVisibility(expanded) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    GuardLayer(FieldGuide.ScentCheck.name, FieldGuide.ScentCheck.onYourServer, "always on, offline")
                    GuardLayer(
                        FieldGuide.HiveMemory.name,
                        FieldGuide.HiveMemory.onYourServer,
                        if (chat.isScripted) "needs an AI key" else "on",
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Capping", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                        InfoBadge(FieldGuide.Capping.name, FieldGuide.Capping.onYourServer)
                        Text(
                            "  guard tokens, modelled with the paper's cost constants",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    val comparison = stats.modelled
                    if (comparison == null) {
                        Text("Ask a question to see how capping compares.", style = MaterialTheme.typography.bodySmall)
                    } else {
                        val max = maxOf(comparison.fullHistory.totalTokens, comparison.fixedWindow.totalTokens, 1.0)
                        CostBar("Full history", comparison.fullHistory.totalTokens, max, MaterialTheme.colorScheme.outline)
                        CostBar("Fixed window", comparison.fixedWindow.totalTokens, max, HiveColors.Nectar)
                        CostBar("Waggle capping", comparison.adaptive.totalTokens, max, HiveColors.Honey)
                        Text(
                            "Saved ${comparison.savedVersusFixedPercent.toInt()}% vs a fixed window, " +
                                "${comparison.savedVersusHistoryPercent.toInt()}% vs full history " +
                                "(${comparison.adaptive.foldCalls} vs ${comparison.fixedWindow.foldCalls} summary calls).",
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                    if (stats.usage.total > 0 || chat.agentUsage.total > 0) {
                        Text(
                            "Measured tokens: Guard Bee ${chat.agentUsage.total}, guard ${stats.usage.total}.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun Stat(value: String, label: String, color: androidx.compose.ui.graphics.Color = MaterialTheme.colorScheme.primary) {
    Row(Modifier.padding(end = 10.dp), verticalAlignment = Alignment.Bottom) {
        Text(value, color = color, fontWeight = FontWeight.Black)
        Text(" $label", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun GuardLayer(name: String, info: String, status: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Bee(BeeRole.Guard, size = 18.dp)
        Spacer(Modifier.width(6.dp))
        Text(name, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
        InfoBadge(name, info)
        Text(status, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun CostBar(label: String, value: Double, max: Double, color: androidx.compose.ui.graphics.Color) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = MaterialTheme.typography.labelMedium, modifier = Modifier.width(112.dp))
        Box(Modifier.weight(1f).height(12.dp).clip(RoundedCornerShape(6.dp)).background(MaterialTheme.colorScheme.surfaceVariant)) {
            Box(
                Modifier.fillMaxWidth((value / max).toFloat().coerceIn(0.02f, 1f)).height(12.dp)
                    .clip(RoundedCornerShape(6.dp)).background(color),
            )
        }
        Text("${value.toInt()}", style = MaterialTheme.typography.labelSmall, modifier = Modifier.width(64.dp).padding(start = 8.dp))
    }
}

@Composable
private fun Welcome(onAsk: (String) -> Unit) {
    Column(Modifier.fillMaxWidth().padding(vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
            "Ask in plain words. Guard Bee sends forager bees to read the hive (read-only), checks everything they bring back for robber bees, and explains what it found.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SUGGESTIONS.forEach { text -> AssistChip(onClick = { onAsk(text) }, label = { Text(text) }) }
        }
    }
}

@Composable
private fun ChatRow(item: ChatItem, onOpenPropolis: () -> Unit) {
    when (item) {
        is ChatItem.Question -> Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            Text(
                item.text,
                modifier = Modifier.widthIn(max = 420.dp)
                    .clip(RoundedCornerShape(18.dp, 18.dp, 4.dp, 18.dp))
                    .background(MaterialTheme.colorScheme.primaryContainer)
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                color = MaterialTheme.colorScheme.onPrimaryContainer,
            )
        }

        is ChatItem.Trip -> TripRow(item)

        is ChatItem.RobberAlert -> Card(
            colors = CardDefaults.cardColors(containerColor = HiveColors.Sting.copy(alpha = 0.16f)),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Bee(BeeRole.Robber, size = 26.dp)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        "Robber bee stopped at the entrance",
                        fontWeight = FontWeight.Bold,
                        color = HiveColors.Sting,
                        modifier = Modifier.weight(1f),
                    )
                    InfoBadge(FieldGuide.RobberBee.name, FieldGuide.RobberBee.onYourServer)
                }
                Text(
                    "Found in what ${item.source} brought back · caught by ${item.layer}. It never reached the AI.",
                    style = MaterialTheme.typography.bodySmall,
                )
                item.lines.forEach { q ->
                    Text(
                        "line ${q.lineNumber}: ${q.reason}\n${q.line}",
                        fontFamily = FontFamily.Monospace,
                        style = MaterialTheme.typography.labelSmall,
                        maxLines = 4,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }

        is ChatItem.Proposal -> Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    val heading = if (item.fromEarlierLaunch) "Proposed before the restart" else "Sealed for your approval"
                    Text("$heading: ${item.proposal.title}", fontWeight = FontWeight.Bold)
                    Text(item.proposal.reason, style = MaterialTheme.typography.bodySmall)
                    if (item.fromEarlierLaunch) {
                        Text("Its seal ended with the restart. Ask Guard Bee again if it is still needed.", style = MaterialTheme.typography.labelSmall)
                    }
                }
                if (!item.fromEarlierLaunch) TextButton(onClick = onOpenPropolis) { Text("Propolis") }
            }
        }

        is ChatItem.Capped -> Text(
            "🍯 Capped ${item.turns} older turns: ~${item.tokensBefore} → ~${item.tokensAfter} tokens",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
        )

        is ChatItem.Answer -> Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(Modifier.padding(14.dp)) {
                Bee(BeeRole.Guard, size = 30.dp)
                Spacer(Modifier.width(12.dp))
                HoneyMarkdown(item.text, Modifier.weight(1f))
            }
        }

        is ChatItem.Problem -> Text(
            item.text,
            color = MaterialTheme.colorScheme.error,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.fillMaxWidth().padding(4.dp),
        )
    }
}

@Composable
private fun TripRow(item: ChatItem.Trip) {
    var open by remember { mutableStateOf(false) }
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .clickable(enabled = item.output != null) { open = !open }
            .padding(horizontal = 12.dp, vertical = 8.dp)
            .animateContentSize(),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Bee(BeeRole.Forager, size = 20.dp, flapping = item.output == null)
            Spacer(Modifier.width(8.dp))
            Text(item.beeName, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelLarge)
            Text(
                "  " + item.tool + item.args.values.joinToString(prefix = if (item.args.isEmpty()) "" else " ", separator = " "),
                fontFamily = FontFamily.Monospace,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Text(
                if (item.output == null) {
                    "flying…"
                } else if (open) {
                    "hide"
                } else {
                    "show"
                },
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary,
            )
        }
        if (open && item.output != null) {
            Text(
                item.output,
                fontFamily = FontFamily.Monospace,
                style = MaterialTheme.typography.labelSmall,
                modifier = Modifier.padding(top = 6.dp),
            )
        }
    }
}
