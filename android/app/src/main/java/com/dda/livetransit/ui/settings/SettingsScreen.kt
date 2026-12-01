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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat
import com.dda.livetransit.R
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
    val updateStatus by viewModel.updateStatus.collectAsStateWithLifecycle()
    var backendDraft by remember(settings.backendBaseUrl) { mutableStateOf(settings.backendBaseUrl) }

    Column(
        modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(stringResource(R.string.settings_title), style = MaterialTheme.typography.headlineMedium)
        Text(stringResource(R.string.language_follows_system), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
        val currentLang = AppCompatDelegate.getApplicationLocales().toLanguageTags().ifBlank { java.util.Locale.getDefault().language }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf("nl" to "NL", "en" to "EN", "fr" to "FR", "de" to "DE", "es" to "ES", "pl" to "PL").forEach { (tag, label) ->
                val selected = currentLang.startsWith(tag)
                AssistChip(onClick = { AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(tag)) }, label = { Text(if (selected) "$label ✓" else label) })
            }
        }
        Text(stringResource(R.string.refresh_interval), style = MaterialTheme.typography.titleSmall)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(5, 10, 15, 30, 60).forEach { sec ->
                AssistChip(
                    onClick = { viewModel.setRefreshSeconds(sec) },
                    label = { Text("${sec}s${if (settings.refreshSeconds == sec) " ✓" else ""}") }
                )
            }
        }
        Text(stringResource(R.string.history_retention), style = MaterialTheme.typography.titleSmall)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(1, 6, 12, 24).forEach { h ->
                AssistChip(onClick = { viewModel.setHistoryRetentionHours(h) }, label = { Text("${stringResource(R.string.hours_short, h)}${if (settings.historyRetentionHours == h) " ✓" else ""}") })
            }
        }
        val context = LocalContext.current
        val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { grants ->
            val ok = grants[Manifest.permission.ACCESS_FINE_LOCATION] == true || grants[Manifest.permission.ACCESS_COARSE_LOCATION] == true
            viewModel.setLocationEnabled(ok)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.location), style = MaterialTheme.typography.titleSmall)
                Text(stringResource(R.string.location_desc), style = MaterialTheme.typography.bodySmall)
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
        Text(stringResource(R.string.map_layers), style = MaterialTheme.typography.titleSmall)
        listOf(
            Triple(stringResource(R.string.show_bus_stops), settings.showBusStops, viewModel::setShowBusStops),
            Triple(stringResource(R.string.show_bus_routes), settings.showBusRoutes, viewModel::setShowBusRoutes),
            Triple(stringResource(R.string.show_train_stops), settings.showTrainStops, viewModel::setShowTrainStops),
            Triple(stringResource(R.string.show_train_routes), settings.showTrainRoutes, viewModel::setShowTrainRoutes),
            Triple(stringResource(R.string.show_huub), settings.showHuub, viewModel::setShowHuub),
            Triple(stringResource(R.string.show_trails), settings.showTrails, viewModel::setShowTrails),
        ).forEach { (label, checked, setter) ->
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                Text(label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                Switch(checked = checked, onCheckedChange = setter)
            }
        }
        Text(stringResource(R.string.huub_info), style = MaterialTheme.typography.bodySmall)

        OutlinedTextField(
            value = backendDraft,
            onValueChange = {
                backendDraft = it
                viewModel.setBackendBaseUrl(it)
            },
            label = { Text(stringResource(R.string.backend_url_label)) },
            placeholder = { Text(stringResource(R.string.backend_url_hint)) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        Text(stringResource(R.string.backend_default_note), style = MaterialTheme.typography.bodySmall)

        Text(stringResource(R.string.gtfs_static_title), style = MaterialTheme.typography.titleSmall)
        Button(onClick = { viewModel.syncStaticData() }) { Text(stringResource(R.string.sync_regional_data)) }
        val progress = syncProgress
        if (progress != null) {
            LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth())
        } else if (syncStatus.startsWith("Bezig")) {
            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
        }
        Text(syncStatus, style = MaterialTheme.typography.bodySmall)

        Text(stringResource(R.string.app_updates), style = MaterialTheme.typography.titleSmall)
        Text("v${com.dda.livetransit.BuildConfig.VERSION_NAME} (${com.dda.livetransit.BuildConfig.VERSION_CODE})", style = MaterialTheme.typography.bodySmall)
        val uriHandlerUpdate = LocalUriHandler.current
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = { viewModel.checkForUpdates { url -> uriHandlerUpdate.openUri(url) } }) { Text(stringResource(R.string.check_updates)) }
            androidx.compose.material3.TextButton(onClick = { uriHandlerUpdate.openUri("https://transit.dda.network/app/") }) { Text(stringResource(R.string.dda_app_store)) }
        }
        if (updateStatus.isNotBlank()) Text(updateStatus, style = MaterialTheme.typography.bodySmall)

        Text(stringResource(R.string.sound), style = MaterialTheme.typography.titleSmall)
        Button(onClick = {
            runCatching {
                val tg = android.media.ToneGenerator(android.media.AudioManager.STREAM_MUSIC, 100)
                tg.startTone(android.media.ToneGenerator.TONE_PROP_ACK, 150)
                android.os.Handler(android.os.Looper.getMainLooper()).postDelayed({
                    runCatching { tg.startTone(android.media.ToneGenerator.TONE_PROP_BEEP, 120) }
                }, 160)
                android.os.Handler(android.os.Looper.getMainLooper()).postDelayed({ runCatching { tg.release() } }, 400)
            }
        }) { Text(stringResource(R.string.boarding_beep)) }

        Text(stringResource(R.string.data_sources_note), style = MaterialTheme.typography.bodySmall)
        Text(stringResource(R.string.location_privacy_note), style = MaterialTheme.typography.bodySmall)
        val uriHandler = LocalUriHandler.current
        androidx.compose.material3.TextButton(onClick = { uriHandler.openUri("https://github.com/Deus73/DDA-Live-Transit/blob/master/PRIVACY_POLICY.md") }) {
            Text("Privacybeleid / Privacy Policy")
        }
        Text("DDA Live Transit • dda.network • transit.dda.network", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
    }
}
