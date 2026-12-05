package io.github.camalzadeh.waggle.ui.screen.kit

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
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Switch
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
import io.github.camalzadeh.waggle.data.settings.AiProvider
import io.github.camalzadeh.waggle.data.settings.AiSettings
import io.github.camalzadeh.waggle.data.settings.TelegramSettings
import io.github.camalzadeh.waggle.domain.fieldguide.FieldGuide
import io.github.camalzadeh.waggle.ui.common.WaggleTopBar
import io.github.camalzadeh.waggle.ui.components.HoneycombBackground
import io.github.camalzadeh.waggle.ui.components.InfoBadge
import io.github.camalzadeh.waggle.ui.components.WaggleDance
import org.koin.compose.viewmodel.koinViewModel

@Composable
fun KitScreen(onBack: () -> Unit, viewModel: KitViewModel = koinViewModel()) {
    val ai by viewModel.ai.collectAsState()
    val telegram by viewModel.telegram.collectAsState()
    val telegramStatus by viewModel.telegramStatus.collectAsState()
    val log by viewModel.danceLog.collectAsState()

    Box(Modifier.fillMaxSize()) {
        HoneycombBackground(Modifier.fillMaxSize())
        Scaffold(
            containerColor = Color.Transparent,
            topBar = { WaggleTopBar("Beekeeper's Kit", "Settings", onBack) },
        ) { padding ->
            Column(
                Modifier.padding(padding).fillMaxSize().verticalScroll(rememberScrollState())
                    .wrapContentWidth().widthIn(max = 880.dp).padding(horizontal = 20.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                BrainSection(ai, onSelect = viewModel::selectProvider, onSave = viewModel::saveAi)
                DanceSection(
                    telegram = telegram,
                    status = telegramStatus,
                    log = log.takeLast(5).reversed().map { (if (it.delivered) "✓ " else "✗ ") + it.text.lineSequence().first() },
                    onSave = viewModel::saveTelegram,
                    onTest = viewModel::testTelegram,
                )
                KitSection("About Waggle", FieldGuide.Apiary.name, FieldGuide.Apiary.onYourServer) {
                    Text(
                        "Waggle is open source (MIT) and written in Kotlin Multiplatform: the same code runs on Android and Desktop.\n\n" +
                            "Capping uses the survival-discounted fold timing from: Jamalov, H. (2026). When to Summarise: " +
                            "Survival-Discounted Fold Timing for Multi-Turn LLM Guardrails. doi:10.5281/zenodo.24845443",
                        style = MaterialTheme.typography.bodySmall,
                    )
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
        SingleChoiceSegmentedButtonRow {
            AiProvider.entries.forEachIndexed { i, provider ->
                SegmentedButton(
                    selected = ai.provider == provider,
                    onClick = { onSelect(provider) },
                    shape = SegmentedButtonDefaults.itemShape(i, AiProvider.entries.size),
                ) { Text(provider.title) }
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
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(model, { model = it.trim() }, label = { Text("Guard Bee model") }, singleLine = true, modifier = Modifier.weight(1f))
            OutlinedTextField(
                guardModel,
                { guardModel = it.trim() },
                label = { Text("Hive Memory model") },
                singleLine = true,
                modifier = Modifier.weight(1f),
            )
        }
        if (ai.provider == AiProvider.OpenAiCompatible) {
            OutlinedTextField(
                baseUrl,
                { baseUrl = it.trim() },
                label = { Text("Base URL, e.g. http://localhost:11434/v1 for Ollama") },
                singleLine = true,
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
    onSave: (TelegramSettings) -> Unit,
    onTest: (TelegramSettings) -> Unit,
) {
    var token by remember { mutableStateOf(telegram.botToken) }
    var chatId by remember { mutableStateOf(telegram.chatId) }
    var enabled by remember { mutableStateOf(telegram.enabled) }
    KitSection("Waggle Dance on Telegram", FieldGuide.WaggleDance.name, FieldGuide.WaggleDance.onYourServer) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            WaggleDance(active = enabled, modifier = Modifier.size(72.dp))
            Spacer(Modifier.width(12.dp))
            Text(
                "1. In Telegram, message @BotFather and send /newbot.\n" +
                    "2. Paste the token below, then send any message to your new bot.\n" +
                    "3. Open api.telegram.org/bot<token>/getUpdates and copy chat.id.",
                style = MaterialTheme.typography.bodySmall,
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
                onSave(TelegramSettings(token, chatId, it))
            })
            Spacer(Modifier.width(8.dp))
            Text("Dance when a hive gets stressed", modifier = Modifier.weight(1f))
            OutlinedButton(
                enabled = token.isNotBlank() && chatId.isNotBlank(),
                onClick = { onTest(TelegramSettings(token, chatId, enabled)) },
            ) { Text("Test dance") }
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
