package com.jamalzadeh.waggle.ui.screen.kit

import androidx.compose.runtime.LaunchedEffect
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.Icons
import androidx.compose.material3.Icon
import androidx.compose.material3.FilterChip
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.TextButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.jamalzadeh.waggle.data.settings.AiProvider
import com.jamalzadeh.waggle.data.settings.AiSettings
import com.jamalzadeh.waggle.data.settings.TelegramSettings
import com.jamalzadeh.waggle.domain.fieldguide.FieldGuide
import com.jamalzadeh.waggle.ui.common.WaggleTopBar
import com.jamalzadeh.waggle.ui.components.HoneycombBackground
import com.jamalzadeh.waggle.ui.components.InfoBadge
import com.jamalzadeh.waggle.ui.components.WaggleDance
import org.koin.compose.viewmodel.koinViewModel

@Composable
fun KitScreen(onBack: () -> Unit, viewModel: KitViewModel = koinViewModel()) {
    val ai by viewModel.ai.collectAsState()
    val telegram by viewModel.telegram.collectAsState()
    val telegramStatus by viewModel.telegramStatus.collectAsState()
    val log by viewModel.danceLog.collectAsState()
    val foundChatId by viewModel.foundChatId.collectAsState()

    Box(Modifier.fillMaxSize()) {
        HoneycombBackground(Modifier.fillMaxSize())
        Scaffold(
            containerColor = Color.Transparent,
            topBar = { WaggleTopBar("Beekeeper's Kit", "Settings", onBack) },
        ) { padding ->
            Column(
                Modifier.padding(padding).fillMaxSize().verticalScroll(rememberScrollState())
                    .wrapContentWidth().widthIn(max = 880.dp).padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                BrainSection(ai, onSelect = viewModel::selectProvider, onSave = viewModel::saveAi)
                DanceSection(
                    telegram = telegram,
                    status = telegramStatus,
                    log = log.takeLast(5).reversed().map { (if (it.delivered) "✓ " else "✗ ") + it.text.lineSequence().first() },
                    foundChatId = foundChatId,
                    onSave = viewModel::saveTelegram,
                    onFindChat = viewModel::findChat,
                    onTest = viewModel::testTelegram,
                )
                KitSection("About Waggle", FieldGuide.Apiary.name, FieldGuide.Apiary.onYourServer) {
                    Text(
                        "Waggle is open source (MIT) and written in Kotlin Multiplatform: the same code runs on Android and Desktop.\n\n" +
                            "Capping uses the survival-discounted fold timing from: Jamalov, H. (2026). When to Summarise: " +
                            "Survival-Discounted Fold Timing for Multi-Turn LLM Guardrails. doi:10.5281/zenodo.24845443",
                        style = MaterialTheme.typography.bodySmall,
                    )
                    OutlinedButton(onClick = {
                        viewModel.replayTour()
                        onBack()
                    }) { Text("Replay Scout's tour", maxLines = 1) }
                }
                Spacer(Modifier.height(24.dp))
            }
        }
    }
}

@Composable
private fun BrainSection(ai: AiSettings, onSelect: (AiProvider) -> Unit, onSave: (AiSettings) -> Unit) {
    var apiKey by remember(ai.provider) { mutableStateOf(ai.apiKey) }
    var model by remember(ai.provider) { mutableStateOf(ai.model) }
    var guardModel by remember(ai.provider) { mutableStateOf(ai.guardModel) }
    var baseUrl by remember(ai.provider) { mutableStateOf(ai.baseUrl) }
    var saved by remember(ai) { mutableStateOf(false) }
    KitSection("Guard Bee's brain", FieldGuide.GuardBee.name, FieldGuide.GuardBee.onYourServer) {
        // Chips wrap onto a second line on a narrow phone instead of breaking words.
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            AiProvider.entries.forEach { provider ->
                val selected = ai.provider == provider
                FilterChip(
                    selected = selected,
                    onClick = { onSelect(provider) },
                    label = { Text(provider.title, maxLines = 1) },
                    leadingIcon = if (selected) {
                        { Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(18.dp)) }
                    } else {
                        null
                    },
                )
            }
        }
        Text(ai.provider.keyHint, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        OutlinedTextField(
            apiKey,
            { apiKey = it.trim() },
            label = { Text("API key") },
            singleLine = true,
            visualTransformation = PasswordVisualTransformation(),
            modifier = Modifier.fillMaxWidth(),
        )
        BoxWithConstraints {
            val modelField = @Composable { fieldModifier: Modifier ->
                OutlinedTextField(model, { model = it.trim() }, label = { Text("Guard Bee model", maxLines = 1) }, singleLine = true, modifier = fieldModifier)
            }
            val guardField = @Composable { fieldModifier: Modifier ->
                OutlinedTextField(
                    guardModel,
                    { guardModel = it.trim() },
                    label = { Text("Hive Memory model", maxLines = 1) },
                    singleLine = true,
                    modifier = fieldModifier,
                )
            }
            if (maxWidth < 460.dp) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    modelField(Modifier.fillMaxWidth())
                    guardField(Modifier.fillMaxWidth())
                }
            } else {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    modelField(Modifier.weight(1f))
                    guardField(Modifier.weight(1f))
                }
            }
        }
        if (ai.provider == AiProvider.OpenAiCompatible) {
            OutlinedTextField(
                baseUrl,
                { baseUrl = it.trim() },
                label = { Text("Base URL, e.g. http://localhost:11434/v1 for Ollama") },
                singleLine = true,
                isError = sendsKeyInClear(baseUrl),
                supportingText = if (sendsKeyInClear(baseUrl)) {
                    { Text("Plain http to another machine sends your API key and server logs unencrypted. Use https.") }
                } else {
                    null
                },
                modifier = Modifier.fillMaxWidth(),
            )
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Button(onClick = {
                onSave(ai.copy(apiKey = apiKey, model = model, guardModel = guardModel, baseUrl = baseUrl))
                saved = true
            }) { Text("Save") }
            Spacer(Modifier.width(12.dp))
            if (saved) Text("Saved. New investigations use this brain.", style = MaterialTheme.typography.bodySmall)
        }
        Text(
            "Keys are stored in this device's app preferences and sent only to the provider you pick. " +
                "Server output is screened by Guard Bee before it reaches the model.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun DanceSection(
    telegram: TelegramSettings,
    status: String?,
    log: List<String>,
    foundChatId: String?,
    onSave: (TelegramSettings) -> Unit,
    onFindChat: (String) -> Unit,
    onTest: (TelegramSettings) -> Unit,
) {
    var token by remember { mutableStateOf(telegram.botToken) }
    var chatId by remember { mutableStateOf(telegram.chatId) }
    var enabled by remember { mutableStateOf(telegram.enabled) }
    var dailyHour by remember { mutableStateOf(telegram.dailyHour) }
    LaunchedEffect(foundChatId) {
        foundChatId?.let {
            chatId = it
            onSave(TelegramSettings(token, it, enabled, dailyHour))
        }
    }
    KitSection("Waggle Dance on Telegram", FieldGuide.WaggleDance.name, FieldGuide.WaggleDance.onYourServer) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            WaggleDance(active = enabled, modifier = Modifier.size(60.dp))
            Spacer(Modifier.width(12.dp))
            Text(
                "1. In Telegram, message @BotFather, send /newbot and paste the token below.\n" +
                    "2. Send any message to your new bot.\n" +
                    "3. Tap Find my chat.",
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.weight(1f),
            )
        }
        OutlinedTextField(
            token,
            { token = it.trim() },
            label = { Text("Bot token") },
            singleLine = true,
            visualTransformation = PasswordVisualTransformation(),
            modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(chatId, { chatId = it.trim() }, label = { Text("Chat id") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        Row(verticalAlignment = Alignment.CenterVertically) {
            Switch(checked = enabled, onCheckedChange = {
                enabled = it
                onSave(TelegramSettings(token, chatId, it, dailyHour))
            })
            Spacer(Modifier.width(8.dp))
            Text("Dance when a hive gets stressed", modifier = Modifier.weight(1f))
        }
        FlowRow(verticalArrangement = Arrangement.Center, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Switch(checked = dailyHour >= 0, onCheckedChange = {
                    dailyHour = if (it) 9 else -1
                    onSave(TelegramSettings(token, chatId, enabled, dailyHour))
                })
                Spacer(Modifier.width(8.dp))
                Text("Daily Hive Inspection report")
            }
            if (dailyHour >= 0) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    TextButton(onClick = {
                        dailyHour = (dailyHour + 23) % 24
                        onSave(TelegramSettings(token, chatId, enabled, dailyHour))
                    }) { Text("−") }
                    Text("at ${dailyHour.toString().padStart(2, '0')}:00", fontWeight = FontWeight.Bold)
                    TextButton(onClick = {
                        dailyHour = (dailyHour + 1) % 24
                        onSave(TelegramSettings(token, chatId, enabled, dailyHour))
                    }) { Text("+") }
                }
            }
        }
        if (dailyHour >= 0) {
            Text(
                "Sent while Waggle is open, once a day, for every connected server (not the demo hives).",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            OutlinedButton(enabled = token.isNotBlank(), onClick = { onFindChat(token) }) { Text("Find my chat", maxLines = 1) }
            OutlinedButton(
                enabled = token.isNotBlank() && chatId.isNotBlank(),
                onClick = { onTest(TelegramSettings(token, chatId, enabled, dailyHour)) },
            ) { Text("Test dance", maxLines = 1) }
        }
        status?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
        log.forEach { line ->
            Text(line, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun KitSection(title: String, infoTitle: String, info: String, content: @Composable () -> Unit) {
    Card(
        Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                InfoBadge(infoTitle, info)
            }
            content()
        }
    }
}

/** True for an `http://` URL that does not point at this device. */
internal fun sendsKeyInClear(url: String): Boolean {
    if (!url.startsWith("http://", ignoreCase = true)) return false
    val host = url.substringAfter("://").substringBefore('/').substringBefore('?').substringBeforeLast(':').removeSurrounding("[", "]").lowercase()
    return host !in setOf("localhost", "127.0.0.1", "::1", "10.0.2.2") && !host.endsWith(".localhost")
}
