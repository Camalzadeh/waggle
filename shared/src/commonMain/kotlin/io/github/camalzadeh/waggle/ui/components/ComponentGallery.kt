package io.github.camalzadeh.waggle.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.github.camalzadeh.waggle.domain.monitor.HealthLevel
import io.github.camalzadeh.waggle.ui.theme.levelColor

/** Every Waggle graphic on one scrolling page, for design review. */
@Composable
fun ComponentGallery() {
    var robbers by remember { mutableIntStateOf(1) }
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Box(Modifier.fillMaxSize()) {
            HoneycombBackground()
            Column(
                Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(20.dp),
            ) {
                Text("Waggle field guide", style = MaterialTheme.typography.headlineMedium)

                Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    BeeRole.entries.forEach { role ->
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Bee(role, size = 56.dp)
                            Text(role.name, style = MaterialTheme.typography.labelMedium)
                        }
                    }
                    InfoBadge("Guard Bee", "Guard bees stand at the entrance and smell every visitor. In Waggle, Guard Bee screens every log line before the AI sees it.")
                }

                val cells = listOf(
                    Triple("Nectar Flow", "CPU", 0.42f to HealthLevel.Calm),
                    Triple("Honey Stores", "Memory", 0.85f to HealthLevel.Busy),
                    Triple("Comb Space", "Disk /", 0.91f to HealthLevel.Stressed),
                    Triple("Hive Buzz", "Load", 0.97f to HealthLevel.Critical),
                    Triple("Sick Bees", "Failed units", 0.33f to HealthLevel.Stressed),
                    Triple("Brood Frames", "Containers", 0.5f to HealthLevel.Calm),
                    Triple("Overflow", "Swap", 0.1f to HealthLevel.Calm),
                )
                HoneycombGrid(count = cells.size, cellSize = 150.dp, modifier = Modifier.fillMaxWidth()) { index ->
                    val (name, metric, value) = cells[index]
                    HoneyCell(fill = value.first, color = levelColor(value.second), selected = index == 2) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("${(value.first * 100).toInt()}%", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.ExtraBold)
                            Text(name, style = MaterialTheme.typography.labelLarge)
                            Text(metric, style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(24.dp), verticalAlignment = Alignment.CenterVertically) {
                    VitalityRing(92)
                    VitalityRing(61)
                    VitalityRing(18, size = 120.dp)
                    WaggleDance(active = true)
                }

                ForagerFlight(active = true, label = "service_status nginx.service")
                ForagerFlight(active = false, label = "resting")

                RobberBlocked(trigger = robbers)
                Button(onClick = { robbers++ }) { Text("Send a robber") }

                Text("Capped comb (fold record)", style = MaterialTheme.typography.titleMedium)
                CappedComb(capped = 9, open = 4)
            }
        }
    }
}
