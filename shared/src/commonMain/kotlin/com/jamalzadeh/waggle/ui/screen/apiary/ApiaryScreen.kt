package com.jamalzadeh.waggle.ui.screen.apiary

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jamalzadeh.waggle.data.apiary.HiveState
import com.jamalzadeh.waggle.data.apiary.HiveStatus
import com.jamalzadeh.waggle.data.apiary.SshPrompt
import com.jamalzadeh.waggle.data.apiary.UnlockResult
import com.jamalzadeh.waggle.domain.fieldguide.FieldGuide
import com.jamalzadeh.waggle.domain.hive.AuthMethod
import com.jamalzadeh.waggle.domain.monitor.HealthLevel
import com.jamalzadeh.waggle.ui.common.FieldGuideAction
import com.jamalzadeh.waggle.ui.common.PropolisAction
import com.jamalzadeh.waggle.ui.common.WaggleTopBar
import com.jamalzadeh.waggle.ui.components.Bee
import com.jamalzadeh.waggle.ui.components.BeeRole
import com.jamalzadeh.waggle.ui.components.HoneyCell
import com.jamalzadeh.waggle.ui.components.HoneyTextShadow
import com.jamalzadeh.waggle.ui.components.HoneycombBackground
import com.jamalzadeh.waggle.ui.components.HoneycombGrid
import com.jamalzadeh.waggle.ui.components.InfoBadge
import com.jamalzadeh.waggle.ui.onboarding.ApiaryTour
import com.jamalzadeh.waggle.ui.onboarding.BeeTour
import com.jamalzadeh.waggle.ui.onboarding.LocalTourTargets
import com.jamalzadeh.waggle.ui.onboarding.TourIds
import com.jamalzadeh.waggle.ui.onboarding.TourTargets
import com.jamalzadeh.waggle.ui.onboarding.tourTarget
import com.jamalzadeh.waggle.ui.theme.HiveColors
import com.jamalzadeh.waggle.ui.theme.levelColor
import org.koin.compose.viewmodel.koinViewModel

@Composable
fun ApiaryScreen(
    onOpenHive: (String) -> Unit,
    onOpenPropolis: () -> Unit,
    onOpenKit: () -> Unit,
    onOpenGuide: () -> Unit,
    viewModel: ApiaryViewModel = koinViewModel(),
) {
    val hives by viewModel.hives.collectAsState()
    val waiting by viewModel.waitingSeals.collectAsState()
    val aiConfigured by viewModel.aiConfigured.collectAsState()
    val prompt by viewModel.prompt.collectAsState()
    val tourSeen by viewModel.tourSeen.collectAsState()
    val tourTargets = remember { TourTargets() }
    var adding by remember { mutableStateOf(false) }
    var connecting by remember { mutableStateOf<HiveState?>(null) }

    CompositionLocalProvider(LocalTourTargets provides tourTargets) {
        Box(Modifier.fillMaxSize()) {
            HoneycombBackground(Modifier.fillMaxSize())
            Scaffold(
                containerColor = Color.Transparent,
                topBar = {
                    WaggleTopBar(title = "Waggle", subtitle = "Your apiary") {
                        PropolisAction(waiting, onOpenPropolis, Modifier.tourTarget(TourIds.PROPOLIS))
                        FieldGuideAction(onOpenGuide, Modifier.tourTarget(TourIds.FIELD_GUIDE))
                        IconButton(onClick = onOpenKit, modifier = Modifier.tourTarget(TourIds.KIT)) {
                            Icon(Icons.Filled.Tune, contentDescription = "Beekeeper's Kit")
                        }
                    }
                },
            ) { padding ->
                BoxWithConstraints(Modifier.padding(padding).fillMaxSize()) {
                    val wide = maxWidth >= 860.dp
                    val narrow = maxWidth < 480.dp
                    val real = hives.filterNot { it.isDemo }
                    val demo = hives.filter { it.isDemo }
                    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
                        Column(
                            Modifier.fillMaxWidth().wrapContentWidth().widthIn(max = 1200.dp)
                                .padding(horizontal = if (narrow) 14.dp else 24.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            if (!aiConfigured) BrainBanner(onOpenKit, compact = narrow)
                            val yourHives: @Composable () -> Unit = {
                                YourHives(
                                    real = real,
                                    onAdd = { adding = true },
                                    onHive = { hive -> if (hive.status == HiveStatus.Live) onOpenHive(hive.id) else connecting = hive },
                                )
                            }
                            val demoApiary: @Composable () -> Unit = { DemoApiary(demo, onOpenHive) }
                            if (wide) {
                                Row(horizontalArrangement = Arrangement.spacedBy(28.dp)) {
                                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(14.dp)) { yourHives() }
                                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(14.dp)) { demoApiary() }
                                }
                            } else {
                                yourHives()
                                demoApiary()
                            }
                            Spacer(Modifier.height(24.dp))
                        }
                    }
                }
            }

            if (!tourSeen) {
                BeeTour(
                    steps = ApiaryTour,
                    onDone = viewModel::finishTour,
                    onFinish = {
                        viewModel.finishTour()
                        onOpenHive(TourIds.FIRST_DEMO_HIVE)
                    },
                )
            }
        }
    }

    if (adding) {
        AddHiveDialog(
            onDismiss = { adding = false },
            onAdd = { name, host, port, user, auth ->
                adding = false
                val id = viewModel.addHive(name, host, port, user, auth)
                connecting = HiveState(id, name.ifBlank { host }, false, HiveStatus.Offline)
            },
        )
    }
    connecting?.let { target ->
        val current = hives.firstOrNull { it.id == target.id } ?: target
        ConnectDialog(
            hive = current,
            onDismiss = { connecting = null },
            canRemember = viewModel.canRemember(),
            onConnect = { secret, passphrase, remember ->
                viewModel.connect(current.id, secret, passphrase, remember)
            },
            onUnlock = { code, onResult -> viewModel.unlock(current.id, code, onResult) },
            onForget = { viewModel.forgetLogin(current.id) },
            onOpen = {
                connecting = null
                onOpenHive(current.id)
            },
            onRemove = {
                connecting = null
                viewModel.remove(current.id)
            },
        )
    }
    prompt?.let { PromptDialog(it, onAnswer = viewModel::answerPrompt) }
}

@Composable
private fun YourHives(real: List<HiveState>, onAdd: () -> Unit, onHive: (HiveState) -> Unit) {
    SectionHeader("Your hives", FieldGuide.Apiary.name, FieldGuide.Apiary.onYourServer)
    HoneycombGrid(count = real.size + 1, cellSize = 170.dp, minCellSize = 128.dp) { index ->
        if (index == real.size) {
            Box(Modifier.fillMaxSize().tourTarget(TourIds.ADD_HIVE)) { AddHiveCell(onAdd) }
        } else {
            real[index].let { hive -> HiveCell(hive) { onHive(hive) } }
        }
    }
    if (real.isEmpty()) {
        Text(
            "Add a server with its SSH address. Waggle installs nothing on it: every reading is a plain, read-only Linux command.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun DemoApiary(demo: List<HiveState>, onOpenHive: (String) -> Unit) {
    SectionHeader("Demo Apiary", FieldGuide.DemoApiary.name, FieldGuide.DemoApiary.onYourServer)
    HoneycombGrid(count = demo.size, cellSize = 170.dp, minCellSize = 118.dp) { index ->
        val hive = demo[index]
        val marker = if (hive.id == TourIds.FIRST_DEMO_HIVE) Modifier.tourTarget(TourIds.FIRST_DEMO_HIVE, hexagon = true) else Modifier
        Box(Modifier.fillMaxSize().then(marker)) { HiveCell(hive) { onOpenHive(hive.id) } }
    }
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.85f))) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            demo.forEach { hive ->
                val story = hive.scenario?.summary ?: return@forEach
                val color = hive.vitality?.let { levelColor(vitalityLevel(it)) } ?: HiveColors.Wax
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).clickable { onOpenHive(hive.id) }.padding(4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(Modifier.size(12.dp).clip(RoundedCornerShape(3.dp)).background(color))
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text(hive.name, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                        Text(story, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}

@Composable
private fun SectionHeader(title: String, infoTitle: String, info: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        Spacer(Modifier.width(6.dp))
        InfoBadge(infoTitle, info)
    }
}

@Composable
private fun BrainBanner(onOpenKit: () -> Unit, compact: Boolean) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
        modifier = Modifier.fillMaxWidth(),
    ) {
        val title = "Guard Bee is using the recorded demo bee"
        val body = "Add a free Groq or Gemini key to ask your own questions. The Demo Apiary works either way."
        if (compact) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Bee(BeeRole.Guard, size = 30.dp)
                    Spacer(Modifier.width(10.dp))
                    Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                }
                Text(body, style = MaterialTheme.typography.bodySmall)
                TextButton(onClick = onOpenKit, modifier = Modifier.align(Alignment.End)) { Text("Add key") }
            }
        } else {
            Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                Bee(BeeRole.Guard, size = 36.dp)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Text(body, style = MaterialTheme.typography.bodySmall)
                }
                TextButton(onClick = onOpenKit) { Text("Add key") }
            }
        }
    }
}

@Composable
private fun HiveCell(hive: HiveState, onClick: () -> Unit) {
    val level = hive.vitality?.let { vitalityLevel(it) }
    val color = when {
        hive.status == HiveStatus.Error -> HiveColors.Sting
        level != null -> levelColor(level)
        else -> HiveColors.Wax
    }
    HoneyCell(fill = (hive.vitality ?: 0) / 100f, color = color, onClick = onClick) {
        Column(
            Modifier.align(Alignment.Center).padding(horizontal = 18.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                hive.vitality?.toString() ?: statusGlyph(hive.status),
                fontSize = 30.sp,
                fontWeight = FontWeight.Black,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                hive.name,
                style = MaterialTheme.typography.labelLarge.copy(shadow = HoneyTextShadow),
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
            )
            Text(
                statusText(hive),
                style = MaterialTheme.typography.labelSmall.copy(shadow = HoneyTextShadow),
                color = Color.White.copy(alpha = 0.8f),
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun AddHiveCell(onClick: () -> Unit) {
    HoneyCell(fill = 0f, color = HiveColors.Wax, onClick = onClick) {
        Column(Modifier.align(Alignment.Center), horizontalAlignment = Alignment.CenterHorizontally) {
            Text("+", fontSize = 36.sp, fontWeight = FontWeight.Light, color = MaterialTheme.colorScheme.primary)
            Text("Add hive", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
        }
    }
}

private fun statusGlyph(status: HiveStatus) = when (status) {
    HiveStatus.Connecting -> "…"
    HiveStatus.Error -> "!"
    else -> "·"
}

private fun statusText(hive: HiveState) = when (hive.status) {
    HiveStatus.Live -> if (hive.isDemo) "demo · live" else "live"
    HiveStatus.Connecting -> "buzzing in…"
    HiveStatus.Offline -> "tap to connect"
    HiveStatus.Error -> "unreachable"
}

internal fun vitalityLevel(score: Int): HealthLevel = when {
    score >= 80 -> HealthLevel.Calm
    score >= 55 -> HealthLevel.Busy
    score >= 30 -> HealthLevel.Stressed
    else -> HealthLevel.Critical
}

@Composable
private fun AddHiveDialog(onDismiss: () -> Unit, onAdd: (String, String, Int, String, AuthMethod) -> Unit) {
    var name by remember { mutableStateOf("") }
    var host by remember { mutableStateOf("") }
    var port by remember { mutableStateOf("22") }
    var user by remember { mutableStateOf("") }
    var auth by remember { mutableStateOf(AuthMethod.Password) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add a hive") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.widthIn(max = 420.dp)) {
                OutlinedTextField(name, { name = it }, label = { Text("Name (optional)") }, singleLine = true)
                OutlinedTextField(host, { host = it }, label = { Text("Host or IP") }, singleLine = true)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        port,
                        { port = it.filter(Char::isDigit).take(5) },
                        label = { Text("Port") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.width(96.dp),
                    )
                    OutlinedTextField(user, { user = it }, label = { Text("Username") }, singleLine = true)
                }
                SingleChoiceSegmentedButtonRow {
                    AuthMethod.entries.forEachIndexed { i, method ->
                        SegmentedButton(
                            selected = auth == method,
                            onClick = { auth = method },
                            shape = SegmentedButtonDefaults.itemShape(i, AuthMethod.entries.size),
                        ) { Text(if (method == AuthMethod.Password) "Password" else "Private key") }
                    }
                }
                Text(
                    "Only the address is saved. Passwords and keys stay in memory and are asked for on every connect.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        confirmButton = {
            TextButton(
                enabled = host.isNotBlank() && user.isNotBlank(),
                onClick = { onAdd(name, host, port.toIntOrNull() ?: 22, user, auth) },
            ) { Text("Add") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
private fun ConnectDialog(
    hive: HiveState,
    onDismiss: () -> Unit,
    canRemember: Boolean,
    onConnect: (String, String?, Boolean) -> Unit,
    onUnlock: (String, (UnlockResult) -> Unit) -> Unit,
    onForget: () -> Unit,
    onOpen: () -> Unit,
    onRemove: () -> Unit,
) {
    val usesKey = hive.profile?.authMethod == AuthMethod.PrivateKey
    var secret by remember { mutableStateOf("") }
    var passphrase by remember { mutableStateOf("") }
    var rememberLogin by remember { mutableStateOf(false) }
    var usePassword by remember { mutableStateOf(false) }
    var code by remember { mutableStateOf("") }
    var unlockMessage by remember { mutableStateOf<String?>(null) }
    val unlocking = hive.remembered && !usePassword
    if (hive.status == HiveStatus.Live) {
        LaunchedEffect(hive.id) { onOpen() }
        return
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Open ${hive.name}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.widthIn(max = 460.dp)) {
                hive.profile?.let {
                    Text("${it.username}@${it.host}:${it.port}", style = MaterialTheme.typography.labelLarge)
                }
                if (unlocking) {
                    Text(
                        "The login is saved on this device, encrypted. Open it with the 6-digit code from your " +
                            "authenticator app (the same Propolis code that approves changes).",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    OutlinedTextField(
                        code,
                        { value ->
                            code = value.filter(Char::isDigit).take(6)
                            unlockMessage = null
                        },
                        label = { Text("6-digit code") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    )
                    unlockMessage?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                    TextButton(onClick = { usePassword = true }) {
                        Text(if (usesKey) "Paste the key instead" else "Type the password instead")
                    }
                } else if (usesKey) {
                    OutlinedTextField(
                        secret,
                        { secret = it },
                        label = { Text("Private key (paste the PEM / OpenSSH text)") },
                        minLines = 3,
                        maxLines = 6,
                    )
                    OutlinedTextField(
                        passphrase,
                        { passphrase = it },
                        label = { Text("Key passphrase (if any)") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                    )
                } else {
                    OutlinedTextField(
                        secret,
                        { secret = it },
                        label = { Text("Password") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                    )
                }
                if (!unlocking) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(rememberLogin && canRemember, { rememberLogin = it }, enabled = canRemember)
                        Text(
                            if (canRemember) {
                                "Remember on this device; open it next time with a Propolis code"
                            } else {
                                "Set up Propolis in the Beekeeper's Kit to remember this login"
                            },
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                }
                when (hive.status) {
                    HiveStatus.Connecting -> Row(verticalAlignment = Alignment.CenterVertically) {
                        Bee(BeeRole.Forager, size = 24.dp)
                        Spacer(Modifier.width(8.dp))
                        Text("Buzzing in…")
                    }

                    HiveStatus.Error -> Text(hive.error ?: "Could not connect.", color = MaterialTheme.colorScheme.error)

                    else -> Unit
                }
                Text(
                    "If the server asks for a Google Authenticator code, Waggle will ask you for it.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        confirmButton = {
            if (unlocking) {
                TextButton(
                    enabled = code.length == 6 && hive.status != HiveStatus.Connecting,
                    onClick = {
                        onUnlock(code) { result ->
                            code = ""
                            unlockMessage = when (result) {
                                UnlockResult.Opened -> null
                                UnlockResult.WrongCode -> "That code is not right. Wait for a new one and try again."
                                UnlockResult.LockedOut -> "Too many wrong codes. Wait a few minutes."
                                UnlockResult.NotSetUp -> "Propolis is not set up on this device any more. Type the password instead."
                                UnlockResult.Unreadable -> "The saved login could not be read. Type the password instead."
                            }
                        }
                    },
                ) { Text("Unlock") }
            } else {
                TextButton(
                    enabled = secret.isNotBlank() && hive.status != HiveStatus.Connecting,
                    onClick = { onConnect(secret, passphrase, rememberLogin && canRemember) },
                ) { Text("Connect") }
            }
        },
        dismissButton = {
            Row {
                TextButton(onClick = onRemove) { Text("Remove", color = MaterialTheme.colorScheme.error) }
                if (hive.remembered) {
                    TextButton(onClick = {
                        onForget()
                        usePassword = true
                    }) { Text("Forget login") }
                }
                TextButton(onClick = onDismiss) { Text("Close") }
            }
        },
    )
}

@Composable
private fun PromptDialog(prompt: SshPrompt, onAnswer: (String?) -> Unit) {
    var value by remember(prompt) { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = { onAnswer(null) },
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Bee(BeeRole.Guard, size = 28.dp)
                Spacer(Modifier.width(10.dp))
                Text("${prompt.hiveName} asks")
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(prompt.prompt)
                OutlinedTextField(
                    value,
                    { value = it },
                    singleLine = true,
                    visualTransformation = if (prompt.echo) androidx.compose.ui.text.input.VisualTransformation.None else PasswordVisualTransformation(),
                )
            }
        },
        confirmButton = { TextButton(onClick = { onAnswer(value) }) { Text("Send") } },
        dismissButton = { TextButton(onClick = { onAnswer(null) }) { Text("Cancel") } },
    )
}
