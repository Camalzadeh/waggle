package com.jamalzadeh.waggle.ui.screen.hive

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.LinkOff
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.jamalzadeh.waggle.data.settings.WaggleSettings
import com.jamalzadeh.waggle.ui.common.FieldGuideAction
import com.jamalzadeh.waggle.ui.common.PropolisAction
import com.jamalzadeh.waggle.ui.common.WaggleTopBar
import com.jamalzadeh.waggle.ui.components.HoneycombBackground
import com.jamalzadeh.waggle.ui.screen.apiary.ApiaryViewModel
import org.koin.compose.koinInject
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

@Composable
fun HiveScreen(
    hiveId: String,
    onBack: () -> Unit,
    onOpenPropolis: () -> Unit,
    onOpenGuide: () -> Unit,
    viewModel: HiveViewModel = koinViewModel(key = hiveId) { parametersOf(hiveId) },
    apiaryViewModel: ApiaryViewModel = koinViewModel(),
) {
    val hive by viewModel.hive.collectAsState()
    val chat by viewModel.chat.collectAsState()
    val stats by viewModel.guardStats.collectAsState()
    val history by viewModel.history.collectAsState()
    val waiting by apiaryViewModel.waitingSeals.collectAsState()
    val inspection by viewModel.inspection.collectAsState()
    val telegram by koinInject<WaggleSettings>().telegram.collectAsState()
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var leftTab by rememberSaveable { mutableIntStateOf(0) }
    val current = hive ?: return

    Box(Modifier.fillMaxSize()) {
        HoneycombBackground(Modifier.fillMaxSize())
        Scaffold(
            containerColor = Color.Transparent,
            topBar = {
                WaggleTopBar(
                    title = current.name,
                    subtitle = if (current.isDemo) "Demo hive" else current.profile?.let { "${it.username}@${it.host}" },
                    onBack = onBack,
                ) {
                    PropolisAction(waiting, onOpenPropolis)
                    FieldGuideAction(onOpenGuide)
                    if (!current.isDemo) {
                        IconButton(onClick = {
                            apiaryViewModel.disconnect(current.id)
                            onBack()
                        }) { Icon(Icons.Filled.LinkOff, contentDescription = "Disconnect") }
                    }
                }
            },
        ) { padding ->
            // The keyboard must never cover the question field (the app draws edge to edge).
            BoxWithConstraints(Modifier.padding(padding).consumeWindowInsets(padding).imePadding().fillMaxSize()) {
                val guardPane = @Composable { modifier: Modifier ->
                    GuardBeePane(
                        chat = chat,
                        stats = stats,
                        onAsk = viewModel::ask,
                        onStop = viewModel::stop,
                        onReset = viewModel::reset,
                        history = history,
                        onOpenPast = viewModel::openPast,
                        onForgetPast = viewModel::forgetPast,
                        onOpenPropolis = onOpenPropolis,
                        modifier = modifier,
                    )
                }
                val inspectionPane = @Composable { modifier: Modifier ->
                    InspectionPane(
                        hive = current,
                        state = inspection,
                        telegramReady = telegram.isConfigured,
                        onInspect = viewModel::inspect,
                        onSend = viewModel::sendToTelegram,
                        onAddSite = viewModel::addSite,
                        onRemoveSite = viewModel::removeSite,
                        onBackupFolder = viewModel::setBackupFolder,
                        modifier = modifier,
                    )
                }
                if (maxWidth >= 900.dp) {
                    Row(Modifier.fillMaxSize()) {
                        Column(Modifier.weight(1.05f).fillMaxHeight()) {
                            TabRow(selectedTabIndex = leftTab, containerColor = Color.Transparent) {
                                Tab(selected = leftTab == 0, onClick = { leftTab = 0 }, text = { Text("Honeycomb") })
                                Tab(selected = leftTab == 1, onClick = { leftTab = 1 }, text = { Text("Inspection") })
                            }
                            if (leftTab == 0) HoneycombPane(current, Modifier.weight(1f)) else inspectionPane(Modifier.weight(1f))
                        }
                        VerticalDivider()
                        guardPane(Modifier.weight(1f).fillMaxHeight())
                    }
                } else {
                    Column(Modifier.fillMaxSize()) {
                        TabRow(selectedTabIndex = tab, containerColor = Color.Transparent) {
                            Tab(selected = tab == 0, onClick = { tab = 0 }, text = { Text("Honeycomb", maxLines = 1) })
                            Tab(selected = tab == 1, onClick = { tab = 1 }, text = { Text("Guard Bee", maxLines = 1) })
                            Tab(selected = tab == 2, onClick = { tab = 2 }, text = { Text("Inspection", maxLines = 1) })
                        }
                        when (tab) {
                            0 -> HoneycombPane(current, Modifier.weight(1f))
                            1 -> guardPane(Modifier.weight(1f))
                            else -> inspectionPane(Modifier.weight(1f))
                        }
                    }
                }
            }
        }
    }
}
