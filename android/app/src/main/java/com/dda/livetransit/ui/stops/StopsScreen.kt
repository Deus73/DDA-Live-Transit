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
import androidx.compose.ui.unit.dp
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
        Text("Haltes", style = MaterialTheme.typography.headlineMedium)
        OutlinedTextField(
            value = state.query,
            onValueChange = viewModel::setQuery,
            label = { Text("Zoek halte") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        state.message?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(state.stops, key = { "${it.source}:${it.stopId}" }) { stop ->
                val favKey = "stop:${stop.source}:${stop.stopId}:${stop.name ?: ""}"
                val isFav = favKey in favorites
                Card(modifier = Modifier.fillMaxWidth()) {
                    Row(Modifier.padding(12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Column(Modifier.weight(1f)) {
                            Text(stop.name ?: stop.stopId, style = MaterialTheme.typography.titleSmall)
                            Text("ID: ${stop.stopId}", style = MaterialTheme.typography.bodySmall)
                            Text("Locatie: ${stop.lat?.let { "%.5f".format(it) } ?: "n/b"}, ${stop.lon?.let { "%.5f".format(it) } ?: "n/b"}", style = MaterialTheme.typography.bodySmall)
                            Text("Bron: ${stop.source}", style = MaterialTheme.typography.bodySmall)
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
