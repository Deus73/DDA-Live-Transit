package com.dda.livetransit.ui.history

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun HistoryScreen(modifier: Modifier = Modifier, vm: HistoryViewModel = hiltViewModel()) {
    val points by vm.points.collectAsStateWithLifecycle()
    Column(modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("Historie", style = MaterialTheme.typography.headlineMedium)
            Button(onClick = { vm.load() }) { Text("Ververs") }
        }
        Text("Lokaal opgeslagen posities (max 5000). Playback/tijdlijn kan hierop worden uitgebreid.", style = MaterialTheme.typography.bodySmall)
        if (points.isEmpty()) Text("Nog geen historie. Posities worden opgeslagen tijdens live refresh.", style = MaterialTheme.typography.bodySmall)
        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(points) { p ->
                Card(Modifier.fillMaxWidth()) { Column(Modifier.padding(12.dp)) {
                    Text("Lijn ${p.line ?: "?"} • ${p.source}", style = MaterialTheme.typography.titleSmall)
                    Text(SimpleDateFormat("dd-MM HH:mm:ss", Locale.getDefault()).format(Date(p.ts * 1000)), style = MaterialTheme.typography.bodySmall)
                    Text("${"%.5f".format(p.lat)}, ${"%.5f".format(p.lon)} • ${p.vehicleId.substringAfter(':', p.vehicleId)}", style = MaterialTheme.typography.bodySmall)
                } }
            }
        }
    }
}
