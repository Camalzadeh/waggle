package com.jamalzadeh.waggle.ui.screen.propolis

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jamalzadeh.waggle.data.apiary.Seal
import com.jamalzadeh.waggle.data.apiary.SealStatus
import com.jamalzadeh.waggle.domain.fieldguide.FieldGuide
import com.jamalzadeh.waggle.ui.common.WaggleTopBar
import com.jamalzadeh.waggle.ui.components.Bee
import com.jamalzadeh.waggle.ui.components.BeeRole
import com.jamalzadeh.waggle.ui.components.HoneycombBackground
import com.jamalzadeh.waggle.ui.components.InfoBadge
import com.jamalzadeh.waggle.ui.theme.HiveColors
import io.github.alexzhirkevich.qrose.rememberQrCodePainter
import org.koin.compose.viewmodel.koinViewModel

@Composable
fun PropolisScreen(onBack: () -> Unit, viewModel: PropolisViewModel = koinViewModel()) {
    val enrollment by viewModel.enrollment.collectAsState()
    val pending by viewModel.pending.collectAsState()
    val setupError by viewModel.setupError.collectAsState()
    val qrVisible by viewModel.qrVisible.collectAsState()
    val seals by viewModel.seals.collectAsState()
    val demoCode by viewModel.demoCode.collectAsState()
    val notice by viewModel.notice.collectAsState()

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
                item { HowItWorks() }
                item {
                    val saved = enrollment
                    val draft = pending
                    when {
                        draft != null -> SetupCard(draft, setupError, onConfirm = viewModel::confirmSetup, onCancel = viewModel::cancelSetup)
                        saved != null -> SealedCard(saved, qrVisible, viewModel::revealQr, viewModel::hideQr, viewModel::resetEnrollment)
                        else -> StartCard(onStart = viewModel::startSetup)
                    }
                }
                val visible = seals.filter { it.status != SealStatus.Dismissed }.reversed()
                if (visible.isEmpty()) {
                    item {
                        Column(Modifier.fillMaxWidth().padding(32.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            Bee(BeeRole.Worker, size = 48.dp)
                            Text("No changes are waiting.", style = MaterialTheme.typography.titleSmall)
                            Text(
                                "When Guard Bee proposes a fix, it appears here. Try it: open web-01 and ask why the website is down.",
                                style = MaterialTheme.typography.bodySmall,
                                textAlign = TextAlign.Center,
                            )
                        }
                    }
                }
                items(visible, key = { it.key }) { seal ->
                    SealCard(
                        seal = seal,
                        enrolled = enrollment != null,
                        practiceCode = demoCode,
                        notice = notice?.takeIf { it.key == seal.key }?.text,
                        onCodeChange = viewModel::clearNotice,
                        onApprove = { viewModel.approve(seal.key, it) },
                        onDismiss = { viewModel.dismiss(seal.key) },
                    )
                }
            }
        }
    }
}

/** Propolis in three steps, so nobody has to guess what the code is for. */
@Composable
private fun HowItWorks() {
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Bee(BeeRole.Guard, size = 28.dp)
                Spacer(Modifier.width(8.dp))
                Text("How Propolis works", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                InfoBadge(FieldGuide.Propolis.name, FieldGuide.Propolis.inTheHive + "\n\n" + FieldGuide.Propolis.onYourServer)
            }
            Step(1, "Guard Bee finds a fix, but it cannot run anything. It seals the change here instead.")
            Step(2, "You read the exact command that would run on the server.")
            Step(3, "You approve it with the 6-digit code from the authenticator app on your phone. The change runs once, and that code is used up.")
            Text(
                "Why: neither the AI nor someone who hides instructions in a server log can change your server. Only the person holding your phone can.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun Step(number: Int, text: String) {
    Row(verticalAlignment = Alignment.Top) {
        Box(Modifier.size(24.dp).background(HiveColors.Honey, CircleShape), contentAlignment = Alignment.Center) {
            Text("$number", color = HiveColors.NightComb, fontWeight = FontWeight.Black, style = MaterialTheme.typography.labelLarge)
        }
        Spacer(Modifier.width(10.dp))
        Text(text, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
    }
}

@Composable
private fun StartCard(onStart: () -> Unit) {
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Seal your real servers", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text(
                "Takes two minutes: you need Google Authenticator, Microsoft Authenticator or any app that makes 6-digit codes. " +
                    "The secret stays on this device.",
            )
            Text(
                "Demo hives do not need this: each demo seal shows a practice code you can use right away.",
                style = MaterialTheme.typography.bodySmall,
            )
            Button(onClick = onStart) { Text("Set up Propolis") }
        }
    }
}

/** The three setup steps; the secret is saved only after a code proves the phone has it. */
@Composable
private fun SetupCard(draft: Enrollment, error: String?, onConfirm: (String) -> Unit, onCancel: () -> Unit) {
    var code by remember(draft.secret) { mutableStateOf("") }
    val uriHandler = LocalUriHandler.current
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Set up Propolis", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Step(1, "Install Google Authenticator (or any authenticator app) on your phone.")
            Step(2, "In the app, tap + and Scan a QR code, then scan this:")
            Image(
                painter = rememberQrCodePainter(draft.uri),
                contentDescription = "Authenticator QR code",
                modifier = Modifier.size(200.dp).clip(RoundedCornerShape(12.dp)).background(Color.White).padding(12.dp),
            )
            Text(
                "Waggle on this phone? Tap Open in authenticator, or type this setup key by hand:",
                style = MaterialTheme.typography.bodySmall,
            )
            Text(draft.secret.chunked(4).joinToString(" "), fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold)
            OutlinedButton(onClick = { runCatching { uriHandler.openUri(draft.uri) } }) { Text("Open in authenticator") }
            Step(3, "Type the 6-digit code the app shows now, to prove it works.")
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    code,
                    { code = it.filter(Char::isDigit).take(6) },
                    Modifier.weight(1f).widthIn(max = 220.dp),
                    label = { Text("6-digit code") },
                    singleLine = true,
                    isError = error != null,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword, imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { if (code.length == 6) onConfirm(code) }),
                )
                Button(onClick = { onConfirm(code) }, enabled = code.length == 6) { Text("Confirm") }
            }
            error?.let { Text(it, color = HiveColors.Sting, style = MaterialTheme.typography.bodySmall) }
            TextButton(onClick = onCancel) { Text("Cancel") }
        }
    }
}

@Composable
private fun SealedCard(
    saved: Enrollment,
    qrVisible: Boolean,
    onReveal: (String) -> Boolean,
    onHide: () -> Unit,
    onReset: () -> Unit,
) {
    var asking by remember { mutableStateOf(false) }
    var confirmReset by remember { mutableStateOf(false) }
    var code by remember { mutableStateOf("") }
    var wrong by remember { mutableStateOf(false) }
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            FlowRow(verticalArrangement = Arrangement.Center, modifier = Modifier.fillMaxWidth()) {
                Row(Modifier.align(Alignment.CenterVertically).padding(end = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Bee(BeeRole.Guard, size = 26.dp)
                    Spacer(Modifier.width(8.dp))
                    Text("Your real servers are sealed", fontWeight = FontWeight.Bold, maxLines = 1)
                }
                Spacer(Modifier.weight(1f))
                Row {
                    TextButton(onClick = {
                        if (qrVisible) onHide() else asking = !asking
                    }) { Text(if (qrVisible) "Hide QR" else "Show QR", maxLines = 1) }
                    TextButton(onClick = { confirmReset = !confirmReset }) { Text("Reset", maxLines = 1) }
                }
            }
            if (asking && !qrVisible) {
                Text("The QR code holds your secret, so it is shown again only after a code from your phone.", style = MaterialTheme.typography.bodySmall)
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        code,
                        {
                            code = it.filter(Char::isDigit).take(6)
                            wrong = false
                        },
                        Modifier.weight(1f).widthIn(max = 220.dp),
                        label = { Text("6-digit code") },
                        singleLine = true,
                        isError = wrong,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword, imeAction = ImeAction.Done),
                    )
                    Button(enabled = code.length == 6, onClick = {
                        wrong = !onReveal(code)
                        if (!wrong) {
                            asking = false
                            code = ""
                        }
                    }) { Text("Show") }
                }
            }
            if (qrVisible) {
                Image(
                    painter = rememberQrCodePainter(saved.uri),
                    contentDescription = "Authenticator QR code",
                    modifier = Modifier.size(200.dp).clip(RoundedCornerShape(12.dp)).background(Color.White).padding(12.dp),
                )
                Text(saved.secret.chunked(4).joinToString(" "), fontFamily = FontFamily.Monospace, style = MaterialTheme.typography.bodySmall)
            }
            if (confirmReset) {
                Text(
                    "Reset forgets the secret. Codes from your phone stop working until you set Propolis up again.",
                    style = MaterialTheme.typography.bodySmall,
                )
                Row {
                    Button(onClick = {
                        confirmReset = false
                        onReset()
                    }) { Text("Forget the secret") }
                    TextButton(onClick = { confirmReset = false }) { Text("Keep it") }
                }
            }
        }
    }
}

@Composable
private fun SealCard(
    seal: Seal,
    enrolled: Boolean,
    practiceCode: String,
    notice: String?,
    onCodeChange: () -> Unit,
    onApprove: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var code by remember(seal.key) { mutableStateOf("") }
    val canApprove = seal.isDemo || enrolled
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
                SealStatus.Waiting -> {
                    if (seal.isDemo) {
                        PracticeCode(practiceCode) {
                            code = practiceCode
                            onCodeChange()
                        }
                    }
                    BoxWithConstraints {
                        val ready = canApprove && code.length == 6
                        val field = @Composable { fieldModifier: Modifier ->
                            OutlinedTextField(
                                code,
                                {
                                    code = it.filter(Char::isDigit).take(6)
                                    onCodeChange()
                                },
                                label = {
                                    Text(
                                        when {
                                            seal.isDemo -> "Practice code"
                                            enrolled -> "Code from your phone"
                                            else -> "Set up Propolis first"
                                        },
                                        maxLines = 1,
                                    )
                                },
                                enabled = canApprove,
                                singleLine = true,
                                isError = notice != null,
                                supportingText = notice?.let { { Text(it) } },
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
                                field(Modifier.weight(1f).widthIn(max = 240.dp))
                                Spacer(Modifier.width(10.dp))
                                buttons()
                            }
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

/** Demo seals only: the live practice code, which opens demo seals and nothing else. */
@Composable
private fun PracticeCode(code: String, onUse: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(MaterialTheme.colorScheme.tertiaryContainer).padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text("Practice code (demo hives only)", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
            Text(
                "On a real server this comes from your phone.",
                style = MaterialTheme.typography.bodySmall,
            )
        }
        Text(code.chunked(3).joinToString(" "), fontSize = 22.sp, fontWeight = FontWeight.Black, fontFamily = FontFamily.Monospace, maxLines = 1)
        TextButton(onClick = onUse) { Text("Use") }
    }
}
