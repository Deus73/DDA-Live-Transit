package com.dda.livetransit.ui.history

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.dda.livetransit.R
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun HistoryScreen(modifier: Modifier = Modifier, vm: HistoryViewModel = hiltViewModel()) {
    val state by vm.uiState.collectAsStateWithLifecycle()
    val chrono = state.points.asReversed()
    val current = chrono.getOrNull(state.playbackIndex)
    Column(modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(stringResource(R.string.history_title), style = MaterialTheme.typography.headlineMedium)
            Button(onClick = { vm.load() }) { Text(stringResource(R.string.refresh)) }
        }
        Text(stringResource(R.string.history_subtitle, state.speed), style = MaterialTheme.typography.bodySmall)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = { vm.togglePlay() }) { Text(if (state.playing) "Pauze" else "Play") }
            OutlinedButton(onClick = { vm.step(-1) }) { Text("-1") }
            OutlinedButton(onClick = { vm.step(1) }) { Text("+1") }
            OutlinedButton(onClick = { vm.setSpeed(if (state.speed >= 30) 1 else state.speed * 2) }) { Text("${state.speed}x") }
        }
        current?.let { p ->
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer), modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(12.dp)) {
                    Text(stringResource(R.string.playback_line, p.line ?: "?", p.source), style = MaterialTheme.typography.titleSmall)
                    Text(SimpleDateFormat("dd-MM HH:mm:ss", Locale.getDefault()).format(Date(p.ts * 1000)), style = MaterialTheme.typography.bodySmall)
                    Text("${"%.5f".format(p.lat)}, ${"%.5f".format(p.lon)} • ${p.vehicleId.substringAfter(':', p.vehicleId)}", style = MaterialTheme.typography.bodySmall)
                }
            }
        }
        if (chrono.isEmpty()) Text(stringResource(R.string.no_history), style = MaterialTheme.typography.bodySmall)
        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            itemsIndexed(chrono) { idx, p ->
                val selected = idx == state.playbackIndex
                Card(Modifier.fillMaxWidth(), colors = if (selected) CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer) else CardDefaults.cardColors()) {
                    Column(Modifier.padding(12.dp)) {
                        Text(stringResource(R.string.history_line, p.line ?: "?", p.source), style = MaterialTheme.typography.titleSmall)
                        Text(SimpleDateFormat("dd-MM HH:mm:ss", Locale.getDefault()).format(Date(p.ts * 1000)), style = MaterialTheme.typography.bodySmall)
                        Text("${"%.5f".format(p.lat)}, ${"%.5f".format(p.lon)}", style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
    }
}
