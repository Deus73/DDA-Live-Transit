package com.dda.livetransit.ui.stops

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.dda.livetransit.R
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle

@Composable
fun StopsScreen(
    modifier: Modifier = Modifier,
    viewModel: StopsViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val favorites by viewModel.favorites.collectAsStateWithLifecycle()
    Column(modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(stringResource(R.string.stops_title), style = MaterialTheme.typography.headlineMedium)
        OutlinedTextField(
            value = state.query,
            onValueChange = viewModel::setQuery,
            label = { Text(stringResource(R.string.search_stop)) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
            trailingIcon = { if (state.query.isNotBlank()) androidx.compose.material3.TextButton(onClick = { viewModel.setQuery("") }) { Text(stringResource(R.string.clear)) } }
        )
        if (state.loading) Text(stringResource(R.string.loading), style = MaterialTheme.typography.bodySmall)
        if (!state.loading) Text(stringResource(R.string.stops_count, state.stops.size), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        state.selectedStop?.let { stop ->
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(stringResource(R.string.departures_for, stop.name ?: stop.stopId), style = MaterialTheme.typography.titleMedium)
                    if (state.departuresLoading) Text(stringResource(R.string.loading))
                    state.departuresMessage?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
                    state.departures.take(8).forEach { d ->
                        val t = d.expectedTime?.takeLast(8)?.take(5) ?: d.plannedTime?.takeLast(8)?.take(5) ?: "?"
                        val delay = d.delaySeconds?.let { if (it > 60) " +${it / 60}m" else if (it < -60) " ${it / 60}m" else "" } ?: ""
                        val status = if (d.cancelled) " GEANNULEERD" else delay
                        Text(stringResource(R.string.departure_line, d.line, d.destination, t, status), style = MaterialTheme.typography.bodySmall)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        androidx.compose.material3.TextButton(onClick = { viewModel.loadDepartures(stop) }) { Text(stringResource(R.string.refresh_btn)) }
                        androidx.compose.material3.TextButton(onClick = { viewModel.selectStop(null) }) { Text(stringResource(R.string.close)) }
                    }
                }
            }
        }
        state.message?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary) }
        if (state.stops.isEmpty() && !state.loading && state.message == null) {
            Text(if (state.query.isBlank()) "Geen haltes geladen. Sync GTFS in Instellingen." else "Geen haltes gevonden voor \"${state.query}\".", style = MaterialTheme.typography.bodySmall)
        }
        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(state.stops, key = { "${it.source}:${it.stopId}" }) { stop ->
                val favKey = "stop:${stop.source}:${stop.stopId}:${stop.name ?: ""}"
                val isFav = favKey in favorites
                Card(modifier = Modifier.fillMaxWidth(), onClick = { viewModel.selectStop(stop) }) {
                    Row(Modifier.padding(12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Column(Modifier.weight(1f)) {
                            Text(stop.name ?: stop.stopId, style = MaterialTheme.typography.titleSmall)
                            Text(stringResource(R.string.stop_id_label, stop.stopId), style = MaterialTheme.typography.bodySmall)
                            Text(stringResource(R.string.stop_location_label, stop.lat?.let { "%.5f".format(it) } ?: "n/b", stop.lon?.let { "%.5f".format(it) } ?: "n/b"), style = MaterialTheme.typography.bodySmall)
                            Text(stringResource(R.string.stop_source_label, stop.source), style = MaterialTheme.typography.bodySmall)
                        }
                        IconButton(onClick = { viewModel.toggleFavorite(stop) }) {
                            Icon(if (isFav) Icons.Filled.Star else Icons.Outlined.StarBorder, contentDescription = "Favoriet")
                        }
                    }
                }
            }
        }
    }
}
