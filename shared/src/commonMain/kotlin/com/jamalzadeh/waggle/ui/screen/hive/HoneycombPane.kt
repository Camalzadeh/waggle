package com.jamalzadeh.waggle.ui.screen.hive

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jamalzadeh.waggle.data.apiary.HiveState
import com.jamalzadeh.waggle.data.apiary.HiveStatus
import com.jamalzadeh.waggle.domain.fieldguide.FieldGuide
import com.jamalzadeh.waggle.domain.fieldguide.GuideEntry
import com.jamalzadeh.waggle.domain.monitor.HealthAssessment
import com.jamalzadeh.waggle.domain.monitor.HealthLevel
import com.jamalzadeh.waggle.domain.monitor.HiveSnapshot
import com.jamalzadeh.waggle.ui.common.GuideDialog
import com.jamalzadeh.waggle.ui.components.Bee
import com.jamalzadeh.waggle.ui.components.BeeRole
import com.jamalzadeh.waggle.ui.components.HoneyCell
import com.jamalzadeh.waggle.ui.components.HoneyTextShadow
import com.jamalzadeh.waggle.ui.components.HoneycombGrid
import com.jamalzadeh.waggle.ui.components.InfoBadge
import com.jamalzadeh.waggle.ui.components.VitalityRing
import com.jamalzadeh.waggle.ui.theme.HiveColors
import com.jamalzadeh.waggle.ui.theme.levelColor

/** The live honeycomb of one hive: vitality, metric cells and the lists behind them. */
@Composable
fun HoneycombPane(hive: HiveState, modifier: Modifier = Modifier) {
    var guide by remember { mutableStateOf<GuideEntry?>(null) }
    val snapshot = hive.snapshot
    Column(
        modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        when {
            snapshot != null -> {
                VitalityHeader(hive, snapshot)
                val cells = HealthAssessment.cells(snapshot)
                HoneycombGrid(count = cells.size, cellSize = 160.dp, minCellSize = 108.dp) { index ->
                    val cell = cells[index]
                    HoneyCell(
                        fill = cell.fill.toFloat(),
                        color = levelColor(cell.level),
                        onClick = { guide = FieldGuide.entry(cell.id) },
                    ) {
                        Column(
                            Modifier.align(Alignment.Center).padding(horizontal = 14.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Text(cell.valueText, fontSize = 24.sp, fontWeight = FontWeight.Black, style = LocalTextStyle.current.copy(shadow = HoneyTextShadow))
                            Text(
                                cell.label,
                                style = MaterialTheme.typography.labelMedium.copy(shadow = HoneyTextShadow),
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.Center,
                                maxLines = 2,
                            )
                            Text(
                                technicalName(cell.id, snapshot),
                                style = MaterialTheme.typography.labelSmall.copy(shadow = HoneyTextShadow),
                                color = Color.White.copy(alpha = 0.78f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
                Text(
                    "Tap a cell to read what it means in a real hive and on your server.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                WorkersCard(snapshot)
                if (snapshot.failedServices.isNotEmpty()) SickBeesCard(snapshot)
                if (snapshot.containers.isNotEmpty()) BroodCard(snapshot)
            }

            hive.status == HiveStatus.Error -> EmptyHive("The hive is unreachable", hive.error ?: "")

            else -> EmptyHive("Buzzing in…", "Collecting the first reading from ${hive.name}.")
        }
    }
    guide?.let { GuideDialog(it) { guide = null } }
}

@Composable
private fun VitalityHeader(hive: HiveState, snapshot: HiveSnapshot) {
    Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)) {
        BoxWithConstraints {
            val tight = maxWidth < 380.dp
            Row(Modifier.padding(if (tight) 12.dp else 16.dp), verticalAlignment = Alignment.CenterVertically) {
                VitalityRing(score = hive.vitality ?: 0, size = if (tight) 80.dp else 104.dp)
                Spacer(Modifier.width(if (tight) 12.dp else 18.dp))
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Colony Vitality", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        InfoBadge(FieldGuide.Vitality.name, FieldGuide.Vitality.onYourServer)
                    }
                    Text(mood(hive.vitality ?: 0), style = MaterialTheme.typography.bodyMedium)
                    Text(
                        listOfNotNull(snapshot.hostname, snapshot.osName).joinToString(" · "),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        "Days in bloom: ${snapshot.uptimeSeconds / 86_400} · ${snapshot.cpuCores} cores",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun WorkersCard(snapshot: HiveSnapshot) = ListCard(FieldGuide.BusiestWorkers, BeeRole.Worker) {
    if (snapshot.processes.isEmpty()) Text("No process list available.")
    snapshot.processes.take(6).forEach { p ->
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(p.command, Modifier.weight(1f), fontFamily = FontFamily.Monospace, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text("${p.cpuPercent}% cpu", style = MaterialTheme.typography.labelMedium, modifier = Modifier.width(84.dp), textAlign = TextAlign.End)
            Text("${p.memoryPercent}% mem", style = MaterialTheme.typography.labelMedium, modifier = Modifier.width(84.dp), textAlign = TextAlign.End)
        }
    }
}

@Composable
private fun SickBeesCard(snapshot: HiveSnapshot) = ListCard(FieldGuide.SickBees, BeeRole.Robber) {
    snapshot.failedServices.forEach { unit ->
        Text("● $unit", color = HiveColors.Sting, fontFamily = FontFamily.Monospace)
    }
    Text("Ask Guard Bee why it failed.", style = MaterialTheme.typography.bodySmall)
}

@Composable
private fun BroodCard(snapshot: HiveSnapshot) = ListCard(FieldGuide.BroodFrames, BeeRole.Forager) {
    snapshot.containers.forEach { c ->
        Row(Modifier.fillMaxWidth()) {
            Text(c.name, Modifier.weight(1f), fontWeight = FontWeight.Bold, maxLines = 1)
            Text(
                c.status,
                color = if (c.isRunning) levelColor(HealthLevel.Calm) else HiveColors.Sting,
                style = MaterialTheme.typography.labelMedium,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun ListCard(entry: GuideEntry, role: BeeRole, content: @Composable () -> Unit) {
    Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Bee(role, size = 22.dp)
                Spacer(Modifier.width(8.dp))
                Text(entry.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                InfoBadge(entry.name, entry.onYourServer)
            }
            HorizontalDivider()
            content()
        }
    }
}

@Composable
private fun EmptyHive(title: String, text: String) {
    Box(Modifier.fillMaxWidth().height(320.dp), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Bee(BeeRole.Forager, size = 56.dp)
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text(text, style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center)
        }
    }
}

private fun technicalName(id: String, snapshot: HiveSnapshot) = when (id) {
    "cpu" -> "CPU"
    "memory" -> "Memory"
    "disk" -> "Disk ${snapshot.fullestDisk?.mountPoint.orEmpty()}"
    "load" -> "Load avg"
    "swap" -> "Swap"
    "services" -> "Failed units"
    "containers" -> "Containers"
    else -> id
}

private fun mood(score: Int) = when {
    score >= 80 -> "A calm hive. The bees are content."
    score >= 55 -> "Busy but healthy. Keep an eye on it."
    score >= 30 -> "Stressed. Something needs attention."
    else -> "The hive is in trouble. Ask Guard Bee."
}
