package com.dda.livetransit.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import android.Manifest
import android.content.pm.PackageManager

@Composable
fun SettingsScreen(
    modifier: Modifier = Modifier,
    viewModel: SettingsViewModel = hiltViewModel(),
) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val syncStatus by viewModel.syncStatus.collectAsStateWithLifecycle()
    val syncProgress by viewModel.syncProgress.collectAsStateWithLifecycle()
    var backendDraft by remember(settings.backendBaseUrl) { mutableStateOf(settings.backendBaseUrl) }

    Column(
        modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("Instellingen", style = MaterialTheme.typography.headlineMedium)
        Text("Verversingsinterval", style = MaterialTheme.typography.titleSmall)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(5, 10, 15, 30, 60).forEach { sec ->
                AssistChip(
                    onClick = { viewModel.setRefreshSeconds(sec) },
                    label = { Text("${sec}s${if (settings.refreshSeconds == sec) " ✓" else ""}") }
                )
            }
        }
        Text("Historie-retentie", style = MaterialTheme.typography.titleSmall)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(1, 6, 12, 24).forEach { h ->
                AssistChip(onClick = { viewModel.setHistoryRetentionHours(h) }, label = { Text("${h}u${if (settings.historyRetentionHours == h) " ✓" else ""}") })
            }
        }
        val context = LocalContext.current
        val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { grants ->
            val ok = grants[Manifest.permission.ACCESS_FINE_LOCATION] == true || grants[Manifest.permission.ACCESS_COARSE_LOCATION] == true
            viewModel.setLocationEnabled(ok)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Column(Modifier.weight(1f)) {
                Text("Locatie", style = MaterialTheme.typography.titleSmall)
                Text("Toon mijn locatie op de kaart (optioneel).", style = MaterialTheme.typography.bodySmall)
            }
            Switch(checked = settings.locationEnabled, onCheckedChange = { enabled ->
                if (enabled) {
                    val fine = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
                    val coarse = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
                    if (fine || coarse) viewModel.setLocationEnabled(true)
                    else permissionLauncher.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION))
                } else {
                    viewModel.setLocationEnabled(false)
                }
            })
        }
        OutlinedTextField(
            value = backendDraft,
            onValueChange = {
                backendDraft = it
                viewModel.setBackendBaseUrl(it)
            },
            label = { Text("Backend base URL (optioneel)") },
            placeholder = { Text("http://10.0.2.2:3000") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        Text(
            "Als de backend URL is ingesteld, haalt de app De Lijn-voertuigen via /api/v1/feeds/delijn/vehicle-positions. De API-key blijft op de backend.",
            style = MaterialTheme.typography.bodySmall
        )

        Text("GTFS Static (Chunk 2)", style = MaterialTheme.typography.titleSmall)
        Button(onClick = { viewModel.syncLine42Static() }) { Text("Sync lijn 42 static data") }
        val progress = syncProgress
        if (progress != null) {
            LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth())
        } else if (syncStatus.startsWith("Bezig")) {
            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
        }
        Text(syncStatus, style = MaterialTheme.typography.bodySmall)

        Text("Databronnen: OVapi NL realtime actief; De Lijn via backend-proxy wanneer geconfigureerd.", style = MaterialTheme.typography.bodySmall)
        Text("Locatie is optioneel. Geen advertenties/tracking.", style = MaterialTheme.typography.bodySmall)
    }
}
