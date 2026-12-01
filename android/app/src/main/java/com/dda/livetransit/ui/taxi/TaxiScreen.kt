package com.dda.livetransit.ui.taxi

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle

@Composable
fun TaxiScreen(modifier: Modifier = Modifier, vm: TaxiViewModel = hiltViewModel()) {
    val state by vm.ui.collectAsStateWithLifecycle()
    val context = LocalContext.current
    Column(modifier.fillMaxSize().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Taxi's Zeeland", style = MaterialTheme.typography.headlineSmall)
        Text(
            state.note ?: "Taxi's worden getoond per gebied.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.primary
        )
        Text("⚠️ Boven water kun je geen taxi bellen om onder water rond te rijden: Zeeuws-Vlaanderen en de rest van Zeeland blijven gescheiden.", style = MaterialTheme.typography.labelSmall)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            AssistChip(onClick = { vm.refresh() }, label = { Text("Mijn gebied") })
            AssistChip(onClick = { vm.showAllInWaterGroup() }, label = { Text("Heel gebied") })
        }
        LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.weight(1f)) {
            item {
                Text("Gemeenten", style = MaterialTheme.typography.labelLarge)
            }
            item {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    state.allMunicipalities.chunked(3).forEach { row ->
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            row.forEach { m ->
                                val selected = state.selectedMunicipality == m
                                AssistChip(onClick = { vm.selectMunicipality(m) }, label = { Text(if (selected) "$m ✓" else m) })
                            }
                        }
                    }
                }
            }
            val grouped = state.taxis.groupBy { it.municipality }
            grouped.forEach { (mun, taxis) ->
                item {
                    Text(
                        "📍 $mun",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(top = 6.dp, bottom = 2.dp)
                    )
                }
                items(taxis, key = { it.name + it.phone + it.place + it.municipality }) { taxi ->
                    Card(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(taxi.name, style = MaterialTheme.typography.titleSmall)
                            Text("${taxi.place} • ${taxi.region}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            if (taxi.services.isNotEmpty()) {
                                Text(taxi.services.joinToString(" • "), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
                            }
                            if (taxi.phone.isNotBlank()) {
                                Button(onClick = {
                                    val tel = taxi.phone.filter { it.isDigit() || it == '+' }
                                    context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:$tel")))
                                }, modifier = Modifier.fillMaxWidth()) { Text("📞 Bel ${taxi.phone}") }
                            } else {
                                OutlinedButton(onClick = {}, enabled = false, modifier = Modifier.fillMaxWidth()) { Text("Geen nummer bekend") }
                            }
                        }
                    }
                }
            }
            if (state.taxis.isEmpty()) {
                item { Text("Geen taxi's gevonden. Probeer een andere gemeente of breid het gebied uit.", style = MaterialTheme.typography.bodySmall) }
            }
        }
    }
}
