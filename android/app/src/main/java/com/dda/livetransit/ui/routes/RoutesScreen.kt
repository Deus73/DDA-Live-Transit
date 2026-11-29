package com.dda.livetransit.ui.routes

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle

@Composable
fun RoutesScreen(modifier: Modifier = Modifier, viewModel: RoutesViewModel = hiltViewModel()) {
    val routes by viewModel.routes.collectAsStateWithLifecycle()
    val msg by viewModel.msg.collectAsStateWithLifecycle()
    Column(modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Lijnen / Routes", style = MaterialTheme.typography.headlineMedium)
        msg?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(routes, key={it.routeId}) { r ->
                Card(Modifier.fillMaxWidth()) { Column(Modifier.padding(12.dp)) {
                    Text("Lijn ${r.shortName ?: "?"} - ${r.longName ?: ""}", style = MaterialTheme.typography.titleSmall)
                    Text("Route ID: ${r.routeId}", style = MaterialTheme.typography.bodySmall)
                    Text("Agency: ${r.agencyId ?: "n/b"} | Bron: ${r.source}", style = MaterialTheme.typography.bodySmall)
                } }
            }
        }
    }
}
