package com.dda.livetransit.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BrightnessAuto
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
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
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat
import com.dda.livetransit.R
import com.dda.livetransit.ui.components.SelectedLabel
import com.dda.livetransit.ui.favorites.FavoritesScreen
import com.dda.livetransit.ui.history.HistoryScreen
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import android.Manifest
import android.content.pm.PackageManager
import android.widget.Toast

@Composable
fun SettingsScreen(
    modifier: Modifier = Modifier,
    viewModel: SettingsViewModel = hiltViewModel(),
) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val syncStatus by viewModel.syncStatus.collectAsStateWithLifecycle()
    val syncProgress by viewModel.syncProgress.collectAsStateWithLifecycle()
    val updateStatus by viewModel.updateStatus.collectAsStateWithLifecycle()
    val updateUrl by viewModel.updateUrl.collectAsStateWithLifecycle()
    var backendDraft by remember(settings.backendBaseUrl) { mutableStateOf(settings.backendBaseUrl) }
    var showHistory by remember { mutableStateOf(false) }
    var showFavorites by remember { mutableStateOf(false) }
    if (showHistory) {
        Column(modifier.fillMaxSize().padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = { showHistory = false }) { Text(stringResource(R.string.back_to_settings)) }
            HistoryScreen(modifier = Modifier.fillMaxSize())
        }
        return
    }
    if (showFavorites) {
        Column(modifier.fillMaxSize().padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = { showFavorites = false }) { Text(stringResource(R.string.back_to_settings)) }
            FavoritesScreen(modifier = Modifier.fillMaxSize())
        }
        return
    }

    @Composable
    fun SectionCard(title: String, content: @Composable () -> Unit) {
        androidx.compose.material3.Card(colors = androidx.compose.material3.CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.18f)), modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
                content()
            }
        }
    }

    Column(
        modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.settings_title), style = MaterialTheme.typography.headlineMedium)
                Text("v${com.dda.livetransit.BuildConfig.VERSION_NAME} (${com.dda.livetransit.BuildConfig.VERSION_CODE}) • dda.network", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            val themeLabel = when (settings.themeMode) { "light" -> "Licht"; "dark" -> "Donker"; else -> "Auto" }
            val themeIcon = when (settings.themeMode) { "light" -> Icons.Default.LightMode; "dark" -> Icons.Default.DarkMode; else -> Icons.Default.BrightnessAuto }
            AssistChip(
                onClick = {
                    val next = when (settings.themeMode) { "system" -> "light"; "light" -> "dark"; else -> "system" }
                    viewModel.setThemeMode(next)
                },
                label = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(themeIcon, contentDescription = null, modifier = Modifier.size(16.dp))
                        Text(themeLabel)
                    }
                }
            )
        }

        SectionCard("Taal & weergave") {
            val currentLang = AppCompatDelegate.getApplicationLocales().toLanguageTags().ifBlank { java.util.Locale.getDefault().language }
            val langRows = listOf(
                listOf("nl" to "NL", "en" to "EN", "fr" to "FR", "de" to "DE", "es" to "ES"),
                listOf("pl" to "PL", "it" to "IT", "ro" to "RO", "ru" to "RU", "ar" to "AR")
            )
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                langRows.forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        row.forEach { (tag, code) ->
                            val selected = currentLang.startsWith(tag)
                            AssistChip(onClick = { AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(tag)) }, label = { SelectedLabel(selected, code) })
                        }
                    }
                }
            }
            Text(stringResource(R.string.refresh_interval), style = MaterialTheme.typography.labelMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(5, 10, 15, 30, 60).forEach { sec ->
                    AssistChip(onClick = { viewModel.setRefreshSeconds(sec) }, label = { SelectedLabel(settings.refreshSeconds == sec, "${sec}s") })
                }
            }
            Text(stringResource(R.string.history_retention), style = MaterialTheme.typography.labelMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(1, 6, 12, 24).forEach { h ->
                    AssistChip(onClick = { viewModel.setHistoryRetentionHours(h) }, label = { SelectedLabel(settings.historyRetentionHours == h, stringResource(R.string.hours_short, h)) })
                }
            }
        }

        SectionCard(stringResource(R.string.app_icon)) {
            val context = LocalContext.current
            val scope = rememberCoroutineScope()
            val currentIcon = settings.appIconId
            Text(stringResource(R.string.app_icon_subtitle), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            AppIconManager.options.forEach { opt ->
                val selected = currentIcon == opt.id
                val previewId = remember(opt.previewResName) {
                    context.resources.getIdentifier(opt.previewResName, "drawable", context.packageName)
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .border(
                            width = if (selected) 2.dp else 1.dp,
                            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.35f),
                            shape = RoundedCornerShape(12.dp)
                        )
                        .background(if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.08f) else Color.Transparent)
                        .clickable {
                            if (!selected) {
                                AppIconManager.applyIcon(context, opt.id)
                                viewModel.setAppIconId(opt.id)
                                scope.launch {
                                    AppIconManager.reportChoice(context, opt.id, settings.backendBaseUrl)
                                }
                                Toast.makeText(context, context.getString(R.string.app_icon_applied, opt.label), Toast.LENGTH_SHORT).show()
                            }
                        }
                        .padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (previewId != 0) {
                        androidx.compose.foundation.Image(
                            painter = androidx.compose.ui.res.painterResource(previewId),
                            contentDescription = opt.label,
                            modifier = Modifier.size(52.dp).clip(RoundedCornerShape(12.dp))
                        )
                    } else {
                        Box(modifier = Modifier.size(52.dp).clip(RoundedCornerShape(12.dp)).background(MaterialTheme.colorScheme.surfaceVariant))
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(opt.label, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface)
                        Text(opt.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    if (selected) {
                        Text("✓", color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.titleMedium)
                    }
                }
            }
            Text(stringResource(R.string.app_icon_apply_hint), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }

        SectionCard(stringResource(R.string.location)) {
            val context = LocalContext.current
            val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { grants ->
                val ok = grants[Manifest.permission.ACCESS_FINE_LOCATION] == true || grants[Manifest.permission.ACCESS_COARSE_LOCATION] == true
                viewModel.setLocationEnabled(ok)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.weight(1f)) { Text(stringResource(R.string.location_desc), style = MaterialTheme.typography.bodySmall) }
                Switch(checked = settings.locationEnabled, onCheckedChange = { enabled ->
                    if (enabled) {
                        val fine = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
                        val coarse = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
                        if (fine || coarse) viewModel.setLocationEnabled(true)
                        else permissionLauncher.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION))
                    } else viewModel.setLocationEnabled(false)
                })
            }
        }

        SectionCard(stringResource(R.string.map_layers)) {
            listOf(
                Triple(stringResource(R.string.show_bus_stops), settings.showBusStops, viewModel::setShowBusStops),
                Triple(stringResource(R.string.show_bus_routes), settings.showBusRoutes, viewModel::setShowBusRoutes),
                Triple(stringResource(R.string.show_train_stops), settings.showTrainStops, viewModel::setShowTrainStops),
                Triple(stringResource(R.string.show_train_routes), settings.showTrainRoutes, viewModel::setShowTrainRoutes),
                Triple(stringResource(R.string.show_huub), settings.showHuub, viewModel::setShowHuub),
                Triple(stringResource(R.string.show_trails), settings.showTrails, viewModel::setShowTrails),
            ).forEach { (label, checked, setter) ->
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    Text(label, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                    Switch(checked = checked, onCheckedChange = setter)
                }
            }
        }

        SectionCard("Backend & data") {
            OutlinedTextField(
                value = backendDraft,
                onValueChange = { backendDraft = it; viewModel.setBackendBaseUrl(it) },
                label = { Text(stringResource(R.string.backend_url_label)) },
                placeholder = { Text(stringResource(R.string.backend_url_hint)) },
                singleLine = true, modifier = Modifier.fillMaxWidth()
            )
            Text(stringResource(R.string.backend_default_note), style = MaterialTheme.typography.labelSmall)
            Button(onClick = { viewModel.syncStaticData() }, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.sync_regional_data)) }
            val progress = syncProgress
            if (progress != null) LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth())
            else if (syncStatus.startsWith("Bezig") || syncStatus.contains("lopen")) LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            Text(syncStatus, style = MaterialTheme.typography.labelSmall)
            if (syncStatus.startsWith("Bezig") || syncStatus.contains("lopen")) Text(stringResource(R.string.sync_background_note), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
        }

        SectionCard(stringResource(R.string.app_updates)) {
            val uriHandlerUpdate = LocalUriHandler.current
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = { viewModel.checkForUpdates() }, modifier = Modifier.weight(1f)) { Text(stringResource(R.string.check_updates)) }
                androidx.compose.material3.OutlinedButton(onClick = { uriHandlerUpdate.openUri("https://transit.dda.network/") }, modifier = Modifier.weight(1f)) { Text("Web App") }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                androidx.compose.material3.OutlinedButton(onClick = { uriHandlerUpdate.openUri("https://www.digitaldopeadvisors.com/") }, modifier = Modifier.weight(1f)) { Text("digitaldopeadvisors.com") }
                androidx.compose.material3.OutlinedButton(onClick = { uriHandlerUpdate.openUri("https://deus73.github.io/ask-for-help-dda/") }, modifier = Modifier.weight(1f)) { Text("ASK HELP DDA") }
            }
            if (updateStatus.isNotBlank()) Text(updateStatus, style = MaterialTheme.typography.labelSmall)
            if (!updateUrl.isNullOrBlank()) Button(onClick = { uriHandlerUpdate.openUri(updateUrl!!) }, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.download_update)) }
        }

        SectionCard(stringResource(R.string.sound)) {
            val context = LocalContext.current
            Text(stringResource(R.string.volume_beep, settings.beepVolume), style = MaterialTheme.typography.labelSmall)
            androidx.compose.material3.Slider(value = settings.beepVolume.toFloat(), onValueChange = { viewModel.setBeepVolume(it.toInt()) }, valueRange = 0f..100f, steps = 19)
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                com.dda.livetransit.ui.BeepPlayer.beeps.chunked(4).forEach { rowBeeps ->
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.fillMaxWidth()) {
                        rowBeeps.forEach { beep ->
                            val idx = com.dda.livetransit.ui.BeepPlayer.beeps.indexOf(beep)
                            val selected = settings.beepSoundIndex == idx
                            AssistChip(onClick = { viewModel.setBeepSoundIndex(idx); com.dda.livetransit.ui.BeepPlayer.play(context, idx, settings.beepVolume) }, label = { SelectedLabel(selected, beep.name) })
                        }
                    }
                }
            }
        }

        SectionCard("Bibliotheek") {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                Button(onClick = { showFavorites = true }, modifier = Modifier.weight(1f)) { Text(stringResource(R.string.favorites)) }
                Button(onClick = { showHistory = true }, modifier = Modifier.weight(1f)) { Text(stringResource(R.string.history)) }
            }
        }

        Text(stringResource(R.string.data_sources_note), style = MaterialTheme.typography.labelSmall)
        Text(stringResource(R.string.location_privacy_note), style = MaterialTheme.typography.labelSmall)
        val uriHandler = LocalUriHandler.current
        androidx.compose.material3.TextButton(onClick = { uriHandler.openUri("https://github.com/Deus73/DDA-Live-Transit/blob/master/PRIVACY_POLICY.md") }) { Text(stringResource(R.string.privacy_policy_link)) }
        Text("DDA Live Transit • dda.network • transit.dda.network", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
    }
}
