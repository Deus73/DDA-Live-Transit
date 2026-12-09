package com.dda.livetransit.ui

import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ConfirmationNumber
import androidx.compose.material.icons.filled.DirectionsBus
import androidx.compose.material.icons.filled.LocalTaxi
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.sp
import com.dda.livetransit.BuildConfig
import com.dda.livetransit.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.URL
import com.dda.livetransit.ui.history.HistoryScreen
import com.dda.livetransit.ui.livemap.LiveMapScreen
import com.dda.livetransit.ui.profile.ProfileScreen
import com.dda.livetransit.ui.routes.RoutesScreen
import com.dda.livetransit.ui.settings.SettingsScreen
import com.dda.livetransit.ui.stops.StopsScreen
import com.dda.livetransit.ui.taxi.TaxiScreen
import com.dda.livetransit.ui.tickets.TicketsScreen

@Composable
fun DdaApp() {
    var selectedTab by remember { mutableIntStateOf(0) }
    var pendingLineFilter by remember { mutableStateOf<String?>(null) }
    var updateVersion by remember { mutableStateOf<String?>(null) }
    var updateUrl by remember { mutableStateOf<String?>(null) }
    var updateNotes by remember { mutableStateOf("") }
    val uriHandler = LocalUriHandler.current
    LaunchedEffect(Unit) {
        runCatching {
            val result = withContext(Dispatchers.IO) {
                val txt = URL("https://transit.dda.network/app/version.json?t=${System.currentTimeMillis()}").readText()
                JSONObject(txt)
            }
            val latestCode = result.optInt("versionCode", 0)
            if (latestCode > BuildConfig.VERSION_CODE) {
                updateVersion = result.optString("version", "")
                updateUrl = result.optString("apkUrl", "https://transit.dda.network/app/dda-live-transit.apk")
                updateNotes = result.optString("releaseNotes", "")
            }
        }
    }
    if (updateVersion != null) {
        AlertDialog(
            onDismissRequest = { updateVersion = null },
            title = { Text(stringResource(R.string.update_available)) },
            text = { Text(stringResource(R.string.update_available_text, updateVersion ?: "", updateNotes).trim()) },
            confirmButton = {
                TextButton(onClick = { updateUrl?.let { uriHandler.openUri(it) }; updateVersion = null }) { Text(stringResource(R.string.download)) }
            },
            dismissButton = {
                TextButton(onClick = { updateVersion = null }) { Text(stringResource(R.string.later)) }
            }
        )
    }
    val tabs = listOf(
        stringResource(R.string.tab_live_map),
        stringResource(R.string.tab_lines),
        stringResource(R.string.tab_stops),
        stringResource(R.string.tab_taxi),
        stringResource(R.string.tab_tickets),
        stringResource(R.string.tab_profile),
        stringResource(R.string.tab_settings),
    )
    val icons = listOf(Icons.Default.Map, Icons.Default.DirectionsBus, Icons.Default.Place, Icons.Default.LocalTaxi, Icons.Default.ConfirmationNumber, Icons.Default.Person, Icons.Default.Settings)

    Scaffold(
        bottomBar = {
            NavigationBar {
                tabs.forEachIndexed { index, label ->
                    NavigationBarItem(
                        selected = selectedTab == index,
                        onClick = { selectedTab = index },
                        icon = { Icon(icons[index], contentDescription = label) },
                        label = { Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis, softWrap = false, style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp)) }
                    )
                }
            }
        }
    ) { padding ->
        when (selectedTab) {
            0 -> LiveMapScreen(modifier = Modifier.padding(padding), externalLineFilter = pendingLineFilter, onExternalLineConsumed = { pendingLineFilter = null }, onOpenSettings = { selectedTab = 6 })
            1 -> RoutesScreen(modifier = Modifier.padding(padding), activeLine = pendingLineFilter, onRouteSelected = { line -> pendingLineFilter = line; selectedTab = 0 })
            2 -> StopsScreen(modifier = Modifier.padding(padding))
            3 -> TaxiScreen(modifier = Modifier.padding(padding))
            4 -> TicketsScreen(modifier = Modifier.padding(padding))
            5 -> ProfileScreen(modifier = Modifier.padding(padding))
            6 -> SettingsScreen(modifier = Modifier.padding(padding))
        }
    }
}
