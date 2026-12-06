package com.jamalzadeh.waggle.ui.screen.propolis

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.alexzhirkevich.qrose.rememberQrCodePainter
import com.jamalzadeh.waggle.data.apiary.Seal
import com.jamalzadeh.waggle.data.apiary.SealStatus
import com.jamalzadeh.waggle.domain.fieldguide.FieldGuide
import com.jamalzadeh.waggle.ui.common.WaggleTopBar
import com.jamalzadeh.waggle.ui.components.Bee
import com.jamalzadeh.waggle.ui.components.BeeRole
import com.jamalzadeh.waggle.ui.components.HoneycombBackground
import com.jamalzadeh.waggle.ui.components.InfoBadge
import com.jamalzadeh.waggle.ui.theme.HiveColors
import org.koin.compose.viewmodel.koinViewModel

@Composable
fun PropolisScreen(onBack: () -> Unit, viewModel: PropolisViewModel = koinViewModel()) {
    val enrollment by viewModel.enrollment.collectAsState()
    val seals by viewModel.seals.collectAsState()
    val demoCode by viewModel.demoCode.collectAsState()
    val rejected by viewModel.rejected.collectAsState()
    var showQr by remember { mutableStateOf(false) }

    Box(Modifier.fillMaxSize()) {
        HoneycombBackground(Modifier.fillMaxSize())
        Scaffold(
            containerColor = Color.Transparent,
            topBar = { WaggleTopBar("Propolis", "Changes wait here for your code", onBack) },
        ) { padding ->
            LazyColumn(
                Modifier.padding(padding).imePadding().fillMaxSize().wrapContentWidth().widthIn(max = 880.dp).padding(horizontal = 20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            "Guard Bee can only propose changes. Each one runs after you type a one-time code " +
                                "from Google Authenticator, and every code works once.",
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.weight(1f),
                        )
                        InfoBadge(FieldGuide.Propolis.name, FieldGuide.Propolis.inTheHive + "\n\n" + FieldGuide.Propolis.onYourServer)
                    }
                }
                item {
                    val current = enrollment
                    if (current == null) {
                        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)) {
                            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text("Seal the hive", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                Text("Create a secret and scan it with Google Authenticator (or any TOTP app). It stays on this device.")
                                Button(onClick = {
                                    viewModel.enroll()
                                    showQr = true
                                }) { Text("Set up Propolis") }
                            }
                        }
                    } else {
                        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)) {
                            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                FlowRow(verticalArrangement = Arrangement.Center, modifier = Modifier.fillMaxWidth()) {
                                    Row(Modifier.align(Alignment.CenterVertically).padding(end = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                                        Bee(BeeRole.Guard, size = 26.dp)
                                        Spacer(Modifier.width(8.dp))
                                        Text("Propolis is sealed", fontWeight = FontWeight.Bold, maxLines = 1)
                                    }
                                    Spacer(Modifier.weight(1f))
                                    Row {
                                        TextButton(onClick = { showQr = !showQr }) { Text(if (showQr) "Hide QR" else "Show QR", maxLines = 1) }
                                        TextButton(onClick = viewModel::resetEnrollment) { Text("Reset", maxLines = 1) }
                                    }
                                }
                                if (showQr) {
                                    Image(
                                        painter = rememberQrCodePainter(current.uri),
                                        contentDescription = "Authenticator QR code",
                                        modifier = Modifier.size(220.dp).clip(RoundedCornerShape(12.dp))
                                            .background(Color.White).padding(12.dp),
                                    )
                                    Text(
                                        current.secret.chunked(4).joinToString(" "),
                                        fontFamily = FontFamily.Monospace,
                                        style = MaterialTheme.typography.bodySmall,
                                    )
                                }
                            }
                        }
                    }
                }
                val demoWaiting = seals.any { it.hiveId.startsWith("demo-") && it.status == SealStatus.Waiting }
                if (enrollment != null && demoCode != null && demoWaiting) {
                    item { DemoCodeCard(demoCode.orEmpty()) }
                }
                val visible = seals.filter { it.status != SealStatus.Dismissed }.reversed()
                if (visible.isEmpty()) {
                    item {
                        Column(Modifier.fillMaxWidth().padding(32.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            Bee(BeeRole.Worker, size = 48.dp)
                            Text("No changes are waiting.", style = MaterialTheme.typography.titleSmall)
                            Text("When Guard Bee proposes a fix, it appears here.", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
                items(visible, key = { it.key }) { seal ->
                    SealCard(
                        seal = seal,
                        enrolled = enrollment != null,
                        rejected = rejected == seal.key,
                        onCodeChange = viewModel::clearRejection,
                        onApprove = { viewModel.approve(seal.key, it) },
                        onDismiss = { viewModel.dismiss(seal.key) },
                    )
                }
            }
        }
    }
}

@Composable
private fun DemoCodeCard(code: String) {
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer)) {
        BoxWithConstraints {
            val stacked = maxWidth < 330.dp
            val text = @Composable { textModifier: Modifier ->
                Column(textModifier) {
                    Text("Demo Apiary helper", fontWeight = FontWeight.Bold)
                    Text(
                        "For demo hives only, the current code is shown so you can try Propolis without a phone.",
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
            val digits = @Composable {
                Text(code.chunked(3).joinToString(" "), fontSize = 26.sp, fontWeight = FontWeight.Black, fontFamily = FontFamily.Monospace, maxLines = 1)
            }
            if (stacked) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    text(Modifier)
                    digits()
                }
            } else {
                Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    text(Modifier.weight(1f).padding(end = 12.dp))
                    digits()
                }
            }
        }
    }
}

@Composable
private fun SealCard(
    seal: Seal,
    enrolled: Boolean,
    rejected: Boolean,
    onCodeChange: () -> Unit,
    onApprove: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var code by remember(seal.key) { mutableStateOf("") }
    val tint = when (seal.status) {
        SealStatus.Done -> HiveColors.Clover
        SealStatus.Failed -> HiveColors.Sting
        else -> HiveColors.Honey
    }
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(10.dp).clip(RoundedCornerShape(5.dp)).background(tint))
                Spacer(Modifier.width(8.dp))
                Text(seal.proposal.title, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                Text(seal.hiveName, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Text(seal.proposal.reason, style = MaterialTheme.typography.bodyMedium)
            Text(
                "$ ${seal.proposal.command}",
                fontFamily = FontFamily.Monospace,
                style = MaterialTheme.typography.labelMedium,
                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant).padding(8.dp),
            )
            when (seal.status) {
                SealStatus.Waiting -> BoxWithConstraints {
                    val ready = enrolled && code.length == 6
                    val field = @Composable { fieldModifier: Modifier ->
                        OutlinedTextField(
                            code,
                            {
                                code = it.filter(Char::isDigit).take(6)
                                onCodeChange()
                            },
                            label = { Text(if (enrolled) "6-digit code" else "Set up Propolis first", maxLines = 1) },
                            enabled = enrolled,
                            singleLine = true,
                            isError = rejected,
                            supportingText = if (rejected) {
                                { Text("Not accepted. Use the current code; each works once.") }
                            } else {
                                null
                            },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword, imeAction = ImeAction.Done),
                            keyboardActions = KeyboardActions(onDone = { if (ready) onApprove(code) }),
                            modifier = fieldModifier,
                        )
                    }
                    val buttons = @Composable {
                        Button(enabled = ready, onClick = { onApprove(code) }) { Text("Approve", maxLines = 1) }
                        TextButton(onClick = onDismiss) { Text("Dismiss", maxLines = 1) }
                    }
                    if (maxWidth < 380.dp) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            field(Modifier.fillMaxWidth())
                            Row(verticalAlignment = Alignment.CenterVertically) { buttons() }
                        }
                    } else {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            field(Modifier.weight(1f).widthIn(max = 220.dp))
                            Spacer(Modifier.width(10.dp))
                            buttons()
                        }
                    }
                }
                SealStatus.Running -> Row(verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                    Spacer(Modifier.width(8.dp))
                    Text("Running on ${seal.hiveName}…")
                }
                SealStatus.Done, SealStatus.Failed -> Text(
                    listOfNotNull(if (seal.status == SealStatus.Done) "Done." else "Failed.", seal.output?.takeIf { it.isNotBlank() }).joinToString(" "),
                    color = tint,
                    style = MaterialTheme.typography.bodySmall,
                )
                SealStatus.Dismissed -> Unit
            }
        }
    }
}
