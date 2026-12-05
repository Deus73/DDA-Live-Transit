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
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.dda.livetransit.R
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle

@Composable
fun TaxiScreen(modifier: Modifier = Modifier, vm: TaxiViewModel = hiltViewModel()) {
    val state by vm.ui.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var q by remember { mutableStateOf("") }
    val filteredTaxis = remember(state.taxis, q) {
        val needle = q.trim().lowercase()
        if (needle.isBlank()) state.taxis else state.taxis.filter {
            it.name.lowercase().contains(needle) || it.place.lowercase().contains(needle) || it.municipality.lowercase().contains(needle)
        }
    }

    var contactName by remember { mutableStateOf("") }
    var contactCompany by remember { mutableStateOf("") }
    var contactPhone by remember { mutableStateOf("") }
    var contactKvk by remember { mutableStateOf("") }
    var contactMunicipality by remember { mutableStateOf("") }
    var contactType by remember { mutableStateOf("aanmelden") }
    var contactMessage by remember { mutableStateOf("") }

    fun dial(number: String) {
        val tel = number.filter { it.isDigit() || it == '+' }
        runCatching { context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:$tel"))) }
    }

    LazyColumn(modifier.fillMaxSize().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item { Text("Taxi's & Regiotaxi", style = MaterialTheme.typography.headlineSmall) }

        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.25f)), modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Zeeuwse Huub / Regiotaxi reserveren", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
                    Text("Telefonisch boeken, 7 dagen per week 07:00–23:00 (GV Zeeland).", style = MaterialTheme.typography.bodySmall)
                    ReservationRow("Regiotaxi Walcheren", "088 235 8050") { dial("0882358050") }
                    ReservationRow("Regiotaxi Oosterschelde", "0113 74 50 50") { dial("0113745050") }
                    ReservationRow("Regiotaxi Hulst/Sluis/Terneuzen", "088 235 8010") { dial("0882358010") }
                }
            }
        }

        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.22f)), modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Huub / buurtbus informatie", style = MaterialTheme.typography.titleSmall)
                    Text("Huub/De Lijn (Vlaanderen): bel 088 1539 777.", style = MaterialTheme.typography.bodySmall)
                    Text("Buurtbus/Regiotaxi Zeeland: gebruik de reserveringsnummers hierboven of check de vervoerder in je regio.", style = MaterialTheme.typography.bodySmall)
                    Text("Huub/buurtbus ritten en haltes worden op de kaart getoond wanneer de laag is ingeschakeld in Instellingen.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }

        item {
            Text(
                state.note ?: "Taxi's worden getoond per gebied.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.primary
            )
        }
        item {
            OutlinedTextField(value = q, onValueChange = { q = it }, label = { Text("Zoek taxi, plaats of gemeente") }, singleLine = true, modifier = Modifier.fillMaxWidth(), trailingIcon = { if (q.isNotBlank()) TextButton(onClick = { q = "" }) { Text("Wis") } })
        }
        item { Text("${filteredTaxis.size} taxi's", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        item { Text("⚠️ Boven water kun je geen taxi bellen om onder water rond te rijden: Zeeuws-Vlaanderen en de rest van Zeeland blijven gescheiden.", style = MaterialTheme.typography.labelSmall) }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                AssistChip(onClick = { vm.refresh() }, label = { Text(stringResource(R.string.my_area)) })
                AssistChip(onClick = { vm.showAllInWaterGroup() }, label = { Text(stringResource(R.string.whole_area)) })
            }
        }
        item { Text("Gemeenten", style = MaterialTheme.typography.labelLarge) }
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

        val grouped = filteredTaxis.groupBy { it.municipality }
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
                            Button(onClick = { dial(taxi.phone) }, modifier = Modifier.fillMaxWidth()) { Text("📞 Bel ${taxi.phone}") }
                        } else {
                            OutlinedButton(onClick = {}, enabled = false, modifier = Modifier.fillMaxWidth()) { Text("Geen nummer bekend") }
                        }
                    }
                }
            }
        }
        if (filteredTaxis.isEmpty()) {
            item { Text("Geen taxi's gevonden. Probeer een andere gemeente of breid het gebied uit.", style = MaterialTheme.typography.bodySmall) }
        }

        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.18f)), modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Taxi aanmelden / verwijderen", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
                    Text("Wil je als taxi op de lijst komen, of wil je verwijderd worden? Vul het formulier in; we openen je e-mailapp met het verzoek.", style = MaterialTheme.typography.bodySmall)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        AssistChip(onClick = { contactType = "aanmelden" }, label = { Text(if (contactType == "aanmelden") "✓ Aanmelden" else "Aanmelden") })
                        AssistChip(onClick = { contactType = "verwijderen" }, label = { Text(if (contactType == "verwijderen") "✓ Verwijderen" else "Verwijderen") })
                    }
                    OutlinedTextField(contactName, { contactName = it }, label = { Text("Naam") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(contactCompany, { contactCompany = it }, label = { Text("Bedrijfsnaam") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(contactPhone, { contactPhone = it }, label = { Text("Telefoonnummer") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(contactKvk, { contactKvk = it }, label = { Text("KvK / BTW (voor verificatie)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(contactMunicipality, { contactMunicipality = it }, label = { Text("Gemeente / werkgebied") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(contactMessage, { contactMessage = it }, label = { Text("Toelichting") }, minLines = 2, modifier = Modifier.fillMaxWidth())
                    Button(onClick = {
                        val subject = Uri.encode("DDA Live Transit - Taxi ${if (contactType == "aanmelden") "aanmelden" else "verwijderen"}")
                        val body = Uri.encode(
                            "Verzoek: $contactType\nNaam: $contactName\nBedrijf: $contactCompany\nTelefoon: $contactPhone\nKvK/BTW: $contactKvk\nGemeente/werkgebied: $contactMunicipality\n\nToelichting:\n$contactMessage\n\nVerzonden via DDA Live Transit app"
                        )
                        val intent = Intent(Intent.ACTION_SENDTO).apply {
                            data = Uri.parse("mailto:info@digitaldopeadvisors.com?subject=$subject&body=$body")
                        }
                        runCatching { context.startActivity(intent) }
                    }, modifier = Modifier.fillMaxWidth()) {
                        Text(stringResource(R.string.open_email_request))
                    }
                    Text("We controleren KvK/BTW voordat een taxi wordt toegevoegd. Verwijderverzoeken worden na controle verwerkt.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

@Composable
private fun ReservationRow(label: String, number: String, onDial: () -> Unit) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Column(Modifier.weight(1f)) {
            Text(label, style = MaterialTheme.typography.bodyMedium)
            Text(number, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        OutlinedButton(onClick = onDial) { Text(stringResource(R.string.call)) }
    }
}
