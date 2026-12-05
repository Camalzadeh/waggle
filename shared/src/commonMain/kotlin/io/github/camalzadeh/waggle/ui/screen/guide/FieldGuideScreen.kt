package io.github.camalzadeh.waggle.ui.screen.guide

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.github.camalzadeh.waggle.domain.fieldguide.FieldGuide
import io.github.camalzadeh.waggle.ui.common.GuideEntryBody
import io.github.camalzadeh.waggle.ui.common.WaggleTopBar
import io.github.camalzadeh.waggle.ui.components.Bee
import io.github.camalzadeh.waggle.ui.components.BeeRole
import io.github.camalzadeh.waggle.ui.components.HoneycombBackground

@Composable
fun FieldGuideScreen(onBack: () -> Unit) {
    Box(Modifier.fillMaxSize()) {
        HoneycombBackground(Modifier.fillMaxSize())
        Scaffold(
            containerColor = Color.Transparent,
            topBar = { WaggleTopBar("Field Guide", "Every bee name in Waggle", onBack) },
        ) { padding ->
            LazyColumn(
                Modifier.padding(padding).fillMaxSize().wrapContentWidth().widthIn(max = 880.dp).padding(horizontal = 20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                items(FieldGuide.all, key = { it.id }) { entry ->
                    Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)) {
                        Row(Modifier.padding(16.dp)) {
                            Bee(roleFor(entry.id), size = 34.dp)
                            Spacer(Modifier.width(14.dp))
                            Column {
                                Text(entry.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                GuideEntryBody(entry)
                            }
                        }
                    }
                }
                item { ForagerRoster() }
            }
        }
    }
}

@Composable
private fun ForagerRoster() {
    Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Bee(BeeRole.Forager, size = 28.dp)
                Spacer(Modifier.width(10.dp))
                Text("The forager bees", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            }
            FieldGuide.foragerNames.forEach { (tool, name) ->
                Row {
                    Text(name, fontWeight = FontWeight.Bold, modifier = Modifier.width(170.dp))
                    Text(tool, fontFamily = FontFamily.Monospace, style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}

private fun roleFor(id: String) = when (id) {
    "guard-bee", "scent-check", "hive-memory", "propolis" -> BeeRole.Guard
    "robber" -> BeeRole.Robber
    "apiary", "hive", "vitality", "kit" -> BeeRole.Queen
    "foragers", "cpu", "waggle-dance" -> BeeRole.Forager
    else -> BeeRole.Worker
}
