package io.github.camalzadeh.waggle.ui.screen.hive

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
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
import androidx.compose.foundation.layout.BoxWithConstraints
import io.github.camalzadeh.waggle.ui.common.FieldGuideAction
import io.github.camalzadeh.waggle.ui.common.PropolisAction
import io.github.camalzadeh.waggle.ui.common.WaggleTopBar
import io.github.camalzadeh.waggle.ui.components.HoneycombBackground
import io.github.camalzadeh.waggle.ui.screen.apiary.ApiaryViewModel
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
    val waiting by apiaryViewModel.waitingSeals.collectAsState()
    var tab by rememberSaveable { mutableIntStateOf(0) }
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
            BoxWithConstraints(Modifier.padding(padding).fillMaxSize()) {
                val guardPane = @Composable { modifier: Modifier ->
                    GuardBeePane(
                        chat = chat,
                        stats = stats,
                        onAsk = viewModel::ask,
                        onStop = viewModel::stop,
                        onReset = viewModel::reset,
                        onOpenPropolis = onOpenPropolis,
                        modifier = modifier,
                    )
                }
                if (maxWidth >= 900.dp) {
                    Row(Modifier.fillMaxSize()) {
                        HoneycombPane(current, Modifier.weight(1.05f).fillMaxHeight())
                        VerticalDivider()
                        guardPane(Modifier.weight(1f).fillMaxHeight())
                    }
                } else {
                    Column(Modifier.fillMaxSize()) {
                        TabRow(selectedTabIndex = tab, containerColor = Color.Transparent) {
                            Tab(selected = tab == 0, onClick = { tab = 0 }, text = { Text("Honeycomb") })
                            Tab(selected = tab == 1, onClick = { tab = 1 }, text = { Text("Guard Bee") })
                        }
                        if (tab == 0) HoneycombPane(current, Modifier.weight(1f)) else guardPane(Modifier.weight(1f))
                    }
                }
            }
        }
    }
}
