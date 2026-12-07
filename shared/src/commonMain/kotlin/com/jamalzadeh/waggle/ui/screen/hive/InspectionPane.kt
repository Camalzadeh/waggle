package com.jamalzadeh.waggle.ui.screen.hive

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.jamalzadeh.waggle.data.apiary.HiveState
import com.jamalzadeh.waggle.data.apiary.HiveStatus
import com.jamalzadeh.waggle.domain.fieldguide.FieldGuide
import com.jamalzadeh.waggle.domain.fieldguide.GuideEntry
import com.jamalzadeh.waggle.domain.inspection.FindingLevel
import com.jamalzadeh.waggle.domain.inspection.InspectionDigest
import com.jamalzadeh.waggle.domain.inspection.InspectionReport
import com.jamalzadeh.waggle.domain.inspection.InspectionScript
import com.jamalzadeh.waggle.domain.inspection.SiteCheck
import com.jamalzadeh.waggle.ui.components.Bee
import com.jamalzadeh.waggle.ui.components.BeeRole
import com.jamalzadeh.waggle.ui.components.InfoBadge
import com.jamalzadeh.waggle.ui.theme.HiveColors

/**
 * The Hive Inspection: everything a daily server report holds (sites, containers, security,
 * backups), laid out as cards that reflow from one column on a phone to two on a wide window.
 */
@Composable
fun InspectionPane(
    hive: HiveState,
    state: InspectionState,
    telegramReady: Boolean,
    onInspect: () -> Unit,
    onSend: () -> Unit,
    onAddSite: (String) -> Boolean,
    onRemoveSite: (String) -> Unit,
    onBackupFolder: (String) -> Boolean,
    modifier: Modifier = Modifier,
) {
    val live = hive.status == HiveStatus.Live
    LaunchedEffect(hive.id, live) { if (live && state.report == null) onInspect() }
    val report = state.report

    BoxWithConstraints(modifier.fillMaxSize()) {
        val twoColumns = maxWidth >= 720.dp
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Header(state.running, live, onInspect)
            when {
                !live -> Hint("Connect to ${hive.name} first. The inspection runs on the server over SSH.")

                report == null && state.error != null -> Hint(state.error)

                report == null -> Hint("The foragers are walking every frame…")

                else -> {
                    state.error?.let { Text(it, color = HiveColors.Sting, style = MaterialTheme.typography.bodySmall) }
                    FindingsCard(report)
                    val cards: List<@Composable () -> Unit> = listOf(
                        { SitesCard(report, editable = !hive.isDemo, sites = hive.profile?.sites.orEmpty(), onAddSite, onRemoveSite) },
                        { ContainersCard(report) },
                        { SecurityCard(report) },
                        { BackupCard(report, editable = !hive.isDemo, folder = hive.profile?.backupFolder, onBackupFolder) },
                    )
                    if (twoColumns) {
                        Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                                cards[0]()
                                cards[2]()
                            }
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                                cards[1]()
                                cards[3]()
                            }
                        }
                    } else {
                        cards.forEach { it() }
                    }
                    TelegramCard(state, telegramReady, onSend)
                }
            }
        }
    }
}

@Composable
private fun Header(running: Boolean, live: Boolean, onInspect: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Bee(BeeRole.Worker, size = 36.dp)
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(FieldGuide.Inspection.name, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                InfoBadge(FieldGuide.Inspection.name, FieldGuide.Inspection.onYourServer)
            }
            Text(
                "Sites, containers, security and backups in one read-only check.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (running) {
            CircularProgressIndicator(Modifier.size(24.dp), strokeWidth = 2.dp)
        } else {
            IconButton(onClick = onInspect, enabled = live) { Icon(Icons.Filled.Refresh, contentDescription = "Inspect again") }
        }
    }
}

@Composable
private fun FindingsCard(report: InspectionReport) {
    val findings = report.findings
    val worst = findings.maxOfOrNull { it.level }
    val tint = when (worst) {
        FindingLevel.Problem -> HiveColors.Sting
        FindingLevel.Warning -> HiveColors.Nectar
        else -> HiveColors.Clover
    }
    Card(
        Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = tint.copy(alpha = 0.16f)),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                when (worst) {
                    null, FindingLevel.Info -> "All clear"
                    else -> "Needs attention"
                },
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = tint,
            )
            if (findings.isEmpty()) Text("Every site answers, backups are fresh and nothing is waiting for you.")
            findings.forEach { finding ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Dot(levelTint(finding.level))
                    Spacer(Modifier.width(8.dp))
                    Text(finding.text, style = MaterialTheme.typography.bodyMedium)
                }
            }
            report.uptime?.let {
                Text("Up $it", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun SitesCard(
    report: InspectionReport,
    editable: Boolean,
    sites: List<String>,
    onAdd: (String) -> Boolean,
    onRemove: (String) -> Unit,
) = Section(FieldGuide.FlowerPatrol, BeeRole.Forager) {
    if (report.sites.isEmpty()) {
        Text(
            if (editable) {
                "Add a website. It is checked from the server: does it answer, how fast, and when does the certificate end."
            } else {
                "This demo hive has no websites."
            },
            style = MaterialTheme.typography.bodySmall,
        )
    }
    report.sites.forEach { site -> SiteRow(site, onRemove = if (editable && site.url in sites) ({ onRemove(site.url) }) else null) }
    if (editable && sites.size < InspectionScript.MAX_SITES) {
        var text by remember { mutableStateOf("") }
        var bad by remember { mutableStateOf(false) }
        val submit = {
            if (onAdd(text)) {
                text = ""
                bad = false
            } else {
                bad = true
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                text,
                {
                    text = it
                    bad = false
                },
                Modifier.weight(1f),
                label = { Text("example.com") },
                singleLine = true,
                isError = bad,
                supportingText = if (bad) ({ Text("Use a plain address like example.com or https://example.com/health") }) else null,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { submit() }),
            )
            OutlinedButton(onClick = submit, enabled = text.isNotBlank()) { Text("Add") }
        }
    }
}

@Composable
private fun SiteRow(site: SiteCheck, onRemove: (() -> Unit)?) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Dot(if (site.isUp) HiveColors.Clover else HiveColors.Sting)
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(site.host, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    site.status?.let { "HTTP $it" } ?: "no answer",
                    style = MaterialTheme.typography.labelMedium,
                    color = if (site.isUp) HiveColors.Clover else HiveColors.Sting,
                )
                site.seconds?.let { Text(InspectionReport.formatSeconds(it), style = MaterialTheme.typography.labelMedium) }
                site.tlsDaysLeft?.let { days ->
                    Text(
                        "🔒 $days days",
                        style = MaterialTheme.typography.labelMedium,
                        color = if (days < InspectionReport.TLS_WARN_DAYS) HiveColors.Nectar else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
        onRemove?.let { IconButton(onClick = it) { Icon(Icons.Filled.Close, contentDescription = "Stop checking ${site.host}") } }
    }
}

@Composable
private fun ContainersCard(report: InspectionReport) = Section(FieldGuide.BroodFrames, BeeRole.Forager) {
    when {
        !report.dockerAvailable -> Text("Docker is not installed on this server.", style = MaterialTheme.typography.bodySmall)
        report.containers.isEmpty() -> Text("No container is running.", style = MaterialTheme.typography.bodySmall)
    }
    report.containers.forEach { c ->
        Column {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(c.name, Modifier.weight(1f), fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(c.memory, style = MaterialTheme.typography.labelMedium, fontFamily = FontFamily.Monospace)
                Spacer(Modifier.width(12.dp))
                Text("CPU ${c.cpuPercent ?: "?"}%", style = MaterialTheme.typography.labelMedium, fontFamily = FontFamily.Monospace)
            }
            LinearProgressIndicator(
                progress = { ((c.cpuPercent ?: 0.0) / 100.0).coerceIn(0.0, 1.0).toFloat() },
                modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                color = HiveColors.Honey,
            )
        }
    }
}

@Composable
private fun SecurityCard(report: InspectionReport) = Section(FieldGuide.NightWatch, BeeRole.Guard) {
    val s = report.security
    Stat("Failed SSH logins, 24 h", s.failedLogins24h?.toString() ?: "not readable", warn = (s.failedLogins24h ?: 0) >= InspectionReport.MANY_FAILED_LOGINS)
    Stat("Banned by fail2ban", s.bannedNow?.let { "$it now · ${s.bannedTotal ?: "?"} total" } ?: "not available")
    Stat("Updates waiting", s.pendingUpdates?.let { "$it (${s.securityUpdates ?: 0} security)" } ?: "not an APT system", warn = (s.securityUpdates ?: 0) > 0)
    Stat("Reboot required", if (s.rebootRequired) "yes" else "no", warn = s.rebootRequired)
    if (s.failedLogins24h == null) {
        Text(
            "Tip: add your SSH user to the adm group so Waggle can read the login journal.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun BackupCard(report: InspectionReport, editable: Boolean, folder: String?, onSet: (String) -> Boolean) = Section(FieldGuide.HoneyReserve, BeeRole.Queen) {
    val b = report.backup
    if (b == null) {
        Text(
            if (editable) {
                "Choose the folder your backups land in, and Waggle reports the newest file every time."
            } else {
                "This demo hive keeps no backups."
            },
            style = MaterialTheme.typography.bodySmall,
        )
    } else {
        Text(b.folder, fontFamily = FontFamily.Monospace, style = MaterialTheme.typography.labelMedium)
        if (b.newestFile == null) {
            Text("No backup files here.", color = HiveColors.Sting)
        } else {
            Stat("Newest", b.newestFile)
            Stat("Age", "${b.ageHours} h", warn = (b.ageHours ?: 0) > InspectionReport.BACKUP_STALE_HOURS)
            Stat("Size", b.sizeBytes?.let(InspectionDigest::humanBytes) ?: "?")
            Stat("Files", b.copies.toString())
        }
    }
    if (editable) {
        var text by remember(folder) { mutableStateOf(folder.orEmpty()) }
        var bad by remember { mutableStateOf(false) }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                text,
                {
                    text = it
                    bad = false
                },
                Modifier.weight(1f),
                label = { Text("Backup folder, e.g. /srv/backups") },
                singleLine = true,
                isError = bad,
                supportingText = if (bad) ({ Text("Use an absolute path with letters, digits, . _ - and /") }) else null,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { bad = !onSet(text) }),
            )
            OutlinedButton(onClick = { bad = !onSet(text) }, enabled = text.trim() != folder.orEmpty()) { Text("Save") }
        }
    }
}

@Composable
private fun TelegramCard(state: InspectionState, ready: Boolean, onSend: () -> Unit) {
    Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Daily report on Telegram", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                InfoBadge(FieldGuide.WaggleDance.name, FieldGuide.WaggleDance.onYourServer)
            }
            Text(
                if (ready) {
                    "Send this inspection to your Telegram now. In the Beekeeper's Kit you can also have it sent every day at an hour you pick."
                } else {
                    "Connect Waggle Dance in the Beekeeper's Kit to get this report on Telegram, now or every day."
                },
                style = MaterialTheme.typography.bodySmall,
            )
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Button(onClick = onSend, enabled = ready && !state.sending) {
                    Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(if (state.sending) "Sending…" else "Send to Telegram")
                }
                state.telegramNote?.let { Text(it, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
private fun Section(entry: GuideEntry, role: BeeRole, content: @Composable ColumnScope.() -> Unit) {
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
private fun Stat(label: String, value: String, warn: Boolean = false) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
        Text(
            value,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Bold,
            color = if (warn) HiveColors.Nectar else Color.Unspecified,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.widthIn(max = 220.dp),
        )
    }
}

@Composable
private fun Hint(text: String) {
    Box(Modifier.fillMaxWidth().padding(vertical = 48.dp), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Bee(BeeRole.Worker, size = 48.dp)
            Text(text, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@Composable
private fun Dot(color: Color) {
    Box(Modifier.size(10.dp).background(color, CircleShape))
}

private fun levelTint(level: FindingLevel) = when (level) {
    FindingLevel.Problem -> HiveColors.Sting
    FindingLevel.Warning -> HiveColors.Nectar
    FindingLevel.Info -> HiveColors.Royal
}
