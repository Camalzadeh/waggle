package io.github.camalzadeh.waggle.ui.common

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.github.camalzadeh.waggle.domain.fieldguide.GuideEntry
import io.github.camalzadeh.waggle.ui.components.Bee
import io.github.camalzadeh.waggle.ui.components.BeeRole

/** Shows a Field Guide entry: the bee meaning first, then what it means for the server. */
@Composable
fun GuideDialog(entry: GuideEntry, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = { TextButton(onClick = onDismiss) { Text("Got it") } },
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Bee(BeeRole.Worker, size = 28.dp)
                Spacer(Modifier.width(10.dp))
                Text(entry.name, fontWeight = FontWeight.Bold)
            }
        },
        text = { GuideEntryBody(entry) },
    )
}

@Composable
fun GuideEntryBody(entry: GuideEntry, modifier: Modifier = Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("IN THE HIVE", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
        Text(entry.inTheHive, style = MaterialTheme.typography.bodyMedium)
        Text("ON YOUR SERVER", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.tertiary)
        Text(entry.onYourServer, style = MaterialTheme.typography.bodyMedium)
    }
}
