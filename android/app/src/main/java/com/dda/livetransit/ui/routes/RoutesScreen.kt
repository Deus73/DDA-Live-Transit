package com.dda.livetransit.ui.routes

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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.dda.livetransit.R
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle

@Composable
fun RoutesScreen(modifier: Modifier = Modifier, viewModel: RoutesViewModel = hiltViewModel(), activeLine: String? = null, onRouteSelected: (String) -> Unit = {}) {
    val routes by viewModel.routes.collectAsStateWithLifecycle()
    val msg by viewModel.msg.collectAsStateWithLifecycle()
    val favorites by viewModel.favorites.collectAsStateWithLifecycle()
    val query by viewModel.query.collectAsStateWithLifecycle()
    LaunchedEffect(activeLine) { viewModel.setActiveLine(activeLine) }
    Column(modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(stringResource(R.string.routes_title), style = MaterialTheme.typography.headlineMedium)
        OutlinedTextField(
            value = query, onValueChange = viewModel::setQuery,
            label = { Text(stringResource(R.string.search_line_dest)) },
            singleLine = true, modifier = Modifier.fillMaxWidth(),
            trailingIcon = { if (query.isNotBlank()) androidx.compose.material3.TextButton(onClick = { viewModel.setQuery("") }) { Text(stringResource(R.string.clear)) } }
        )
        msg?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary) }
        if (routes.isNotEmpty()) Text(stringResource(R.string.lines_count, routes.size), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (routes.isEmpty() && msg == null) {
            Text(if (query.isBlank()) "Geen lijnen geladen. Sync GTFS in Instellingen." else "Geen lijnen gevonden voor \"$query\".", style = MaterialTheme.typography.bodySmall)
        }
        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(routes, key={ "${it.source}:${it.routeId}" }) { r ->
                val favKey = "route:${r.source}:${r.routeId}:${r.shortName ?: ""}"
                val isFav = favKey in favorites
                val isActive = activeLine != null && (r.shortName ?: "").equals(activeLine, ignoreCase = true)
                Card(
                    onClick = { r.shortName?.let(onRouteSelected) },
                    modifier = Modifier.fillMaxWidth(),
                    colors = androidx.compose.material3.CardDefaults.cardColors(
                        containerColor = if (isActive) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.22f)
                    )
                ) { Row(Modifier.padding(12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            (if (isActive) "▶ " else "") + stringResource(R.string.route_line_title, r.shortName ?: "?", r.longName ?: ""),
                            style = MaterialTheme.typography.titleSmall,
                            color = if (isActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                        )
                        Text(stringResource(R.string.route_agency_source, r.agencyId ?: "n/b", r.source), style = MaterialTheme.typography.bodySmall)
                    }
                    IconButton(onClick = { viewModel.toggleFavorite(r) }) { Icon(if (isFav) Icons.Filled.Star else Icons.Outlined.StarBorder, contentDescription = "Favoriet", tint = if (isFav) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant) }
                } }
            }
        }
    }
}
