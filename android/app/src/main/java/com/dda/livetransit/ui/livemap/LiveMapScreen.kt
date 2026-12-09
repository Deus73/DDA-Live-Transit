package com.dda.livetransit.ui.livemap

import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.widget.TextView
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Directions
import androidx.compose.material.icons.filled.DirectionsBus
import androidx.compose.material.icons.filled.DirectionsWalk
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Wallet
import androidx.compose.material3.AssistChip
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import android.content.Intent
import android.net.Uri
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.dda.livetransit.R
import com.dda.livetransit.ui.theme.DdaError
import com.dda.livetransit.ui.theme.DdaFlexPurple
import com.dda.livetransit.ui.theme.DdaGreen
import com.dda.livetransit.ui.theme.DdaLiveBadge
import androidx.compose.ui.viewinterop.AndroidView
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dda.livetransit.core.transit.model.PositionType
import com.dda.livetransit.core.transit.geo.RouteProximity
import com.dda.livetransit.core.transit.model.TransitVehicle
import org.maplibre.android.MapLibre
import org.maplibre.android.camera.CameraPosition
import org.maplibre.android.camera.CameraUpdateFactory
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.MapView
import org.maplibre.android.maps.Style
import org.maplibre.android.style.expressions.Expression
import org.maplibre.android.style.layers.CircleLayer
import org.maplibre.android.style.layers.LineLayer
import org.maplibre.android.style.layers.Property
import org.maplibre.android.style.layers.PropertyFactory
import org.maplibre.android.style.layers.SymbolLayer
import org.maplibre.android.style.sources.GeoJsonOptions
import org.maplibre.android.style.sources.GeoJsonSource
import org.maplibre.geojson.Feature
import org.maplibre.geojson.FeatureCollection
import org.maplibre.geojson.LineString
import org.maplibre.geojson.Point
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private const val OSM_RASTER_STYLE = """
{
  "version": 8,
  "name": "OSM Raster",
  "sources": {
    "osm": {
      "type": "raster",
      "tiles": ["https://tile.openstreetmap.org/{z}/{x}/{y}.png"],
      "tileSize": 256,
      "attribution": "© OpenStreetMap contributors"
    }
  },
  "layers": [
    { "id": "osm", "type": "raster", "source": "osm" }
  ]
}
"""

private const val SATELLITE_RASTER_STYLE = """
{
  "version": 8,
  "name": "Satellite",
  "sources": {
    "sat": {
      "type": "raster",
      "tiles": ["https://services.arcgisonline.com/ArcGIS/rest/services/World_Imagery/MapServer/tile/{z}/{y}/{x}"],
      "tileSize": 256,
      "attribution": "Tiles © Esri"
    }
  },
  "layers": [
    { "id": "sat", "type": "raster", "source": "sat" }
  ]
}
"""

private const val DARK_RASTER_STYLE = """
{
  "version": 8,
  "name": "Dark",
  "sources": {
    "dark": {
      "type": "raster",
      "tiles": ["https://basemaps.cartocdn.com/dark_all/{z}/{x}/{y}.png"],
      "tileSize": 256,
      "attribution": "© OpenStreetMap contributors © CARTO"
    }
  },
  "layers": [
    { "id": "dark", "type": "raster", "source": "dark" }
  ]
}
"""

private const val NIGHTVISION_RASTER_STYLE = """
{
  "version": 8,
  "name": "NightVision",
  "sources": {
    "nv-base": {
      "type": "raster",
      "tiles": ["https://basemaps.cartocdn.com/dark_all/{z}/{x}/{y}.png"],
      "tileSize": 256,
      "attribution": "© OpenStreetMap contributors © CARTO"
    },
    "nv-overlay": {
      "type": "geojson",
      "data": {"type":"Feature","geometry":{"type":"Polygon","coordinates":[[[-180,-85],[180,-85],[180,85],[-180,85],[-180,-85]]]}}
    }
  },
  "layers": [
    { "id": "nv-base", "type": "raster", "source": "nv-base", "paint": { "raster-saturation": -1, "raster-brightness-max": 0.55, "raster-contrast": 0.3 } },
    { "id": "nv-green", "type": "fill", "source": "nv-overlay", "paint": { "fill-color": "#00FF66", "fill-opacity": 0.18 } }
  ]
}
"""

private const val TERRAIN_RASTER_STYLE = """
{
  "version": 8,
  "name": "Terrain",
  "sources": {
    "terrain": {
      "type": "raster",
      "tiles": ["https://tile.opentopomap.org/{z}/{x}/{y}.png"],
      "tileSize": 256,
      "attribution": "© OpenStreetMap contributors © OpenTopoMap"
    }
  },
  "layers": [
    { "id": "terrain", "type": "raster", "source": "terrain" }
  ]
}
"""

@Composable
fun LiveMapScreen(
    modifier: Modifier = Modifier,
    viewModel: LiveMapViewModel = hiltViewModel(),
    externalLineFilter: String? = null,
    onExternalLineConsumed: () -> Unit = {},
    onOpenSettings: () -> Unit = {},
) {
    val context = LocalContext.current
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var panelOpen by remember { mutableStateOf(false) }
    var planOpen by remember { mutableStateOf(false) }
    LaunchedEffect(state.followSelected, state.selectedVehicleId) {
        if (state.followSelected && state.selectedVehicleId != null) {
            panelOpen = false
            planOpen = false
            viewModel.closeNearbyPanel()
        }
    }
    var syncPromptDismissed by remember { mutableStateOf(false) }
    var localizeNonce by remember { mutableStateOf(0) }
    var nowClock by remember { mutableStateOf(java.time.ZonedDateTime.now()) }
    LaunchedEffect(Unit) {
        while (true) {
            nowClock = java.time.ZonedDateTime.now()
            kotlinx.coroutines.delay(1000)
        }
    }
    LaunchedEffect(externalLineFilter) {
        if (externalLineFilter != null) {
            viewModel.setLineFilter(externalLineFilter)
            onExternalLineConsumed()
        }
    }
    LaunchedEffect(Unit) { viewModel.loadStaticOverlay() }
    val selected = state.vehicles.firstOrNull { it.id == state.selectedVehicleId } ?: state.allVehicles.firstOrNull { it.id == state.selectedVehicleId }
    val mapVehicles = if (selected != null && state.vehicles.none { it.id == selected.id }) state.vehicles + selected else state.vehicles
    var selectedNextDeparture by remember { mutableStateOf<NextDeparture?>(null) }
    LaunchedEffect(state.lineFilter) { selectedNextDeparture = null }
    LaunchedEffect(state.selectedStop?.stopId) { if (state.selectedStop != null) selectedNextDeparture = null }

    Box(modifier.fillMaxSize()) {
        TransitMap(
            vehicles = mapVehicles,
            selectedId = state.selectedVehicleId,
            followSelected = state.followSelected,
            routeShapes = state.routeShapes,
            staticStops = state.staticStops,
            mapMode = state.mapMode,
            use3D = state.use3D,
            locationEnabled = state.locationEnabled,
            lineFilter = state.lineFilter,
            routeFocusNonce = state.routeFocusNonce,
            nextDepartures = state.nextDepartures,
            localizeNonce = localizeNonce,
            stopRouteShapes = state.stopRouteShapes,
            nearbyStops = state.nearbyStops,
            nearbyPanelOpen = state.nearbyPanelOpen,
            showBusStops = state.showBusStops,
            showBusRoutes = state.showBusRoutes,
            showTrainStops = state.showTrainStops,
            showTrainRoutes = state.showTrainRoutes,
            showHuub = state.showHuub,
            showTrails = state.showTrails,
            vehicleTrails = state.vehicleTrails,
            backendBaseUrl = state.backendBaseUrl,
            onSelect = { viewModel.selectVehicle(it); selectedNextDeparture = null },
            onUserRouteDistance = viewModel::reportUserRouteDistance,
            onSelectNextDeparture = { selectedNextDeparture = it; if (it != null) viewModel.selectStop(null) },
            onSelectStop = { viewModel.selectStop(it) },
            onBboxChanged = { a, b, c, d -> viewModel.reportVisibleBbox(a, b, c, d) },
        )

        Image(
            painter = painterResource(R.drawable.dda_logo),
            contentDescription = "DDA Logo",
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(start = 8.dp, top = 8.dp)
                .height(40.dp)
                .clickable { panelOpen = !panelOpen },
            contentScale = androidx.compose.ui.layout.ContentScale.Fit
        )

        Card(
            modifier = Modifier.align(Alignment.TopCenter).padding(top = 8.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f))
        ) {
            val fmtDate = java.time.format.DateTimeFormatter.ofPattern("EEE d MMM yyyy", java.util.Locale.getDefault())
            val fmtTime = java.time.format.DateTimeFormatter.ofPattern("HH:mm:ss")
            Column(Modifier.padding(horizontal = 14.dp, vertical = 6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(nowClock.format(fmtTime), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
                    androidx.compose.material3.Surface(color = DdaLiveBadge, shape = androidx.compose.foundation.shape.RoundedCornerShape(10.dp)) {
                        Text("LIVE", modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp), style = MaterialTheme.typography.labelSmall, color = androidx.compose.ui.graphics.Color.White)
                    }
                }
                Text(nowClock.format(fmtDate), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }

        if (panelOpen) {
            Card(
                modifier = Modifier.align(Alignment.TopStart).padding(start = 6.dp, top = 58.dp, end = 6.dp, bottom = 6.dp).fillMaxWidth(0.72f),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f))
            ) {
                Column(Modifier.padding(horizontal = 10.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("DDA Live Transit", style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                        AssistChip(onClick = { panelOpen = false }, label = { Text(stringResource(R.string.close)) })
                    }
                    Text(if (state.loading) stringResource(R.string.loading) else stringResource(R.string.vehicles_count, state.vehicles.size), style = MaterialTheme.typography.bodySmall)
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.fillMaxWidth()) {
                        FilterChip(selected = state.lineFilter.isNullOrBlank(), onClick = { viewModel.setLineFilter(null) }, label = { Text(stringResource(R.string.all), maxLines = 1) }, modifier = Modifier.weight(1f))
                        FilterChip(selected = state.mapMode == "normal", onClick = { viewModel.setMapMode("normal") }, label = { Text(stringResource(R.string.map), maxLines = 1) }, modifier = Modifier.weight(1f))
                        FilterChip(selected = state.mapMode == "satellite", onClick = { viewModel.setMapMode("satellite") }, label = { Text(stringResource(R.string.sat), maxLines = 1) }, modifier = Modifier.weight(1f))
                        FilterChip(selected = state.use3D, onClick = { viewModel.toggle3D() }, label = { Text("3D", maxLines = 1) }, modifier = Modifier.weight(1f))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.fillMaxWidth()) {
                        FilterChip(selected = state.mapMode == "dark", onClick = { viewModel.setMapMode("dark") }, label = { Text("Dark", maxLines = 1) }, modifier = Modifier.weight(1f))
                        FilterChip(selected = state.mapMode == "nightvision", onClick = { viewModel.setMapMode("nightvision") }, label = { Text(stringResource(R.string.night), maxLines = 1) }, modifier = Modifier.weight(1f))
                        FilterChip(selected = state.mapMode == "terrain", onClick = { viewModel.setMapMode("terrain") }, label = { Text(stringResource(R.string.terrain), maxLines = 1) }, modifier = Modifier.weight(1f))
                        FilterChip(selected = state.showVehicleRoutes, onClick = { viewModel.toggleShowVehicleRoutes() }, label = { Text(stringResource(R.string.routes), maxLines = 1) }, modifier = Modifier.weight(1f))
                    }
                    OutlinedTextField(
                        value = state.lineFilter ?: "",
                        onValueChange = { viewModel.setLineFilter(it.ifBlank { null }) },
                        label = { Text(stringResource(R.string.filter_line), style = MaterialTheme.typography.labelSmall) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    StatusCard(state)
                    if (!state.lineFilter.isNullOrBlank()) {
                        val dist = state.userRouteDistanceMeters
                        val proximity = when {
                            !state.locationEnabled -> "Locatie uit"
                            dist == null -> "Afstand…"
                            dist <= 120.0 -> "${dist.toInt()} m"
                            dist <= 500.0 -> "dichtbij ${dist.toInt()} m"
                            else -> "%.1f km".format(dist / 1000.0)
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                Icons.Default.DirectionsBus,
                                contentDescription = null,
                                modifier = Modifier.size(14.dp),
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                "${state.vehicles.size} • $proximity",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary,
                                maxLines = 1
                            )
                            if (state.locationEnabled && dist != null) {
                                Icon(
                                    Icons.Default.Place,
                                    contentDescription = null,
                                    modifier = Modifier.size(14.dp),
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                        if (state.vehicles.isNotEmpty()) {
                            androidx.compose.material3.Button(onClick = { viewModel.followBusForRoute(state.lineFilter) }, modifier = Modifier.fillMaxWidth()) {
                                Text(stringResource(R.string.follow_live_line, state.lineFilter ?: ""))
                            }
                        } else {
                            Text(stringResource(R.string.no_bus_active_line), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }

        Column(modifier = Modifier.align(Alignment.TopEnd).padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SmallFloatingActionButton(onClick = { viewModel.refresh() }) { Icon(Icons.Default.Refresh, "Refresh") }
            SmallFloatingActionButton(onClick = { localizeNonce++ }) { Icon(Icons.Default.MyLocation, "Mijn locatie") }
            val nearbyBlink = rememberInfiniteTransition(label = "nearbyBlink")
            val nearbyBorderAlpha by nearbyBlink.animateFloat(
                initialValue = 0.25f,
                targetValue = 1f,
                animationSpec = infiniteRepeatable(animation = tween(700), repeatMode = RepeatMode.Reverse),
                label = "nearbyBorderAlpha"
            )
            SmallFloatingActionButton(
                onClick = {
                    val lm = context.getSystemService(android.content.Context.LOCATION_SERVICE) as android.location.LocationManager
                    val fine = androidx.core.content.ContextCompat.checkSelfPermission(context, android.Manifest.permission.ACCESS_FINE_LOCATION) == android.content.pm.PackageManager.PERMISSION_GRANTED
                    val coarse = androidx.core.content.ContextCompat.checkSelfPermission(context, android.Manifest.permission.ACCESS_COARSE_LOCATION) == android.content.pm.PackageManager.PERMISSION_GRANTED
                    val loc = if (fine || coarse) listOf(android.location.LocationManager.GPS_PROVIDER, android.location.LocationManager.NETWORK_PROVIDER, android.location.LocationManager.FUSED_PROVIDER).firstNotNullOfOrNull { p -> runCatching { lm.getLastKnownLocation(p) }.getOrNull() } else null
                    if (loc != null) viewModel.openNearbyStops(loc.latitude, loc.longitude)
                },
                modifier = Modifier.border(3.dp, DdaGreen.copy(alpha = nearbyBorderAlpha), CircleShape)
            ) { Icon(Icons.Default.DirectionsBus, contentDescription = stringResource(R.string.nearby_stops), modifier = Modifier.size(22.dp)) }
        }

        SmallFloatingActionButton(onClick = {
            val intents = listOf(
                context.packageManager.getLaunchIntentForPackage("com.google.android.apps.walletnfcrel"),
                context.packageManager.getLaunchIntentForPackage("be.revolut.revo"),
                context.packageManager.getLaunchIntentForPackage("nl.ovchipkaart.ovchip"),
                context.packageManager.getLaunchIntentForPackage("nl.ns.android.activity"),
                context.packageManager.getLaunchIntentForPackage("com.bancontact.app"),
            )
            val intent = intents.firstOrNull { it != null }
            if (intent != null) runCatching { context.startActivity(intent) }
            else runCatching { context.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse("https://wallet.google/"))) }
        }, modifier = Modifier.align(Alignment.BottomStart).padding(start = 12.dp, bottom = 12.dp)) { Icon(Icons.Default.Wallet, contentDescription = stringResource(R.string.open_wallet), modifier = Modifier.size(22.dp)) }

        SmallFloatingActionButton(
            onClick = { com.dda.livetransit.ui.BeepPlayer.play(context, state.beepSoundIndex, state.beepVolume) },
            modifier = Modifier.align(Alignment.BottomEnd).padding(end = 12.dp, bottom = 132.dp)
        ) { Icon(Icons.Default.Notifications, contentDescription = stringResource(R.string.boarding_beep), modifier = Modifier.size(22.dp)) }

        val ndSel = selectedNextDeparture
        val stopSel = state.selectedStop
        if (selected != null) {
            VehicleDetailCard(
                vehicle = selected,
                follow = state.followSelected,
                alarmSet = state.alarmVehicleId == selected.id,
                onToggleFollow = viewModel::toggleFollow,
                onToggleAlarm = viewModel::toggleAlarmForSelected,
                modifier = Modifier.align(Alignment.BottomCenter).padding(12.dp)
            )
        } else if (ndSel != null) {
            Card(
                modifier = Modifier.align(Alignment.BottomCenter).padding(12.dp).fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.97f))
            ) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(stringResource(R.string.next_trip_title), style = MaterialTheme.typography.titleSmall)
                    Text(stringResource(R.string.departs_at, ndSel.departureTime), style = MaterialTheme.typography.bodyMedium)
                    Text(stringResource(R.string.from_stop, ndSel.stopName), style = MaterialTheme.typography.bodySmall)
                    ndSel.headsign?.takeIf { it.isNotBlank() }?.let { Text(stringResource(R.string.direction_to, it), style = MaterialTheme.typography.bodySmall) }
                    ndSel.routeShortName?.let { Text(stringResource(R.string.line_label, it), style = MaterialTheme.typography.bodySmall) }
                }
            }
        } else if (stopSel != null) {
            Card(
                modifier = Modifier.align(Alignment.BottomCenter).padding(12.dp).fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.97f))
            ) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                        val next = state.stopDepartures.firstOrNull()
                        Image(
                            painter = painterResource(R.drawable.bus_zeeland),
                            contentDescription = "Volg bus",
                            modifier = Modifier.width(72.dp).clickable {
                                viewModel.followBusForRoute(next?.routeShortName ?: next?.routeLongName)
                            }
                        )
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(stringResource(R.string.stop_timetable_title, stopSel.name), style = MaterialTheme.typography.titleSmall)
                            val platformTxt = if (stopSel.stopIds.size > 1) "${stopSel.stopIds.size} samengevoegde haltes • " else ""
                            Text("${platformTxt}${stringResource(R.string.departures, state.stopDepartures.size)}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            androidx.compose.material3.TextButton(onClick = { viewModel.followBusForRoute(next?.routeShortName ?: next?.routeLongName) }, contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 8.dp, vertical = 0.dp)) {
                                Text(stringResource(R.string.follow_live_bus), style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    }
                    if (state.stopDepartures.isEmpty()) {
                        Text(stringResource(R.string.no_upcoming_departures), style = MaterialTheme.typography.bodySmall)
                    } else {
                        val first = state.stopDepartures.first()
                        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)) {
                            Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(stringResource(R.string.first_next), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                                Text(
                                    "${first.departureTime}  Lijn ${first.routeShortName ?: first.routeLongName ?: "?"}",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                                Text(
                                    "→ ${first.headsign ?: "richting onbekend"}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                                Text(stringResource(R.string.tap_bus_follow), style = MaterialTheme.typography.labelSmall)
                            }
                        }
                        Text(stringResource(R.string.upcoming_departures), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                        state.stopDepartures.take(8).forEachIndexed { idx, d ->
                            val head = d.headsign?.takeIf { it.isNotBlank() }?.let { " → $it" } ?: ""
                            val line = when {
                                !d.routeShortName.isNullOrBlank() -> stringResource(R.string.line_prefix, d.routeShortName)
                                !d.routeLongName.isNullOrBlank() -> d.routeLongName
                                else -> stringResource(R.string.line_unknown)
                            }
                            val rt = if (d.realtime) " • live" else ""
                            val last = if (d.isLastOfDay) " • laatste rit" else ""
                            val tag = flexServiceTag(d.routeShortName, d.routeLongName, d.headsign)
                            val tagTxt = if (tag != null) " • $tag" else ""
                            Text(
                                stringResource(R.string.departure_row, d.departureTime, line, head) + rt + last + tagTxt,
                                style = MaterialTheme.typography.bodySmall,
                                color = when {
                                    d.isLastOfDay -> DdaError
                                    tag != null -> DdaFlexPurple
                                    d.realtime -> MaterialTheme.colorScheme.primary
                                    else -> MaterialTheme.colorScheme.onSurface
                                },
                                modifier = Modifier.fillMaxWidth().clickable {
                                    val f = d.routeShortName?.takeIf { it.isNotBlank() } ?: d.routeLongName
                                    if (!f.isNullOrBlank()) {
                                        viewModel.setLineFilter(f)
                                        viewModel.selectStop(null)
                                    }
                                }.padding(vertical = 2.dp)
                            )
                        }
                        val flexTag = state.stopDepartures.firstNotNullOfOrNull { flexServiceTag(it.routeShortName, it.routeLongName, it.headsign) }
                        if (flexTag != null) {
                            Text(flexContactInfo(flexTag), style = MaterialTheme.typography.labelSmall, color = DdaFlexPurple)
                        }
                    }
                }
            }
        } else if (state.nearbyPanelOpen) {
            Card(
                modifier = Modifier.align(Alignment.BottomCenter).padding(12.dp).fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.97f))
            ) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                Icons.Default.DirectionsBus,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Text(stringResource(R.string.nearby_stops), style = MaterialTheme.typography.titleSmall)
                        }
                        AssistChip(onClick = { viewModel.closeNearbyPanel() }, label = { Text(stringResource(R.string.close)) })
                    }
                    if (state.nearbyLoading) {
                        Text(stringResource(R.string.searching), style = MaterialTheme.typography.bodySmall)
                    } else if (state.nearbyStops.isEmpty()) {
                        Text(stringResource(R.string.no_stops_sync), style = MaterialTheme.typography.bodySmall)
                    } else {
                        state.nearbyStops.take(4).forEachIndexed { idx, ns ->
                            val walk = "${ns.walkMinutes} min (${ns.distanceMeters.toInt()} m)"
                            Card(
                                colors = CardDefaults.cardColors(containerColor = if (idx == 0) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)),
                                modifier = Modifier.fillMaxWidth().clickable { viewModel.selectStop(ns.stop) }
                            ) {
                                Column(Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            if (idx == 0) Icons.Default.Place else Icons.Default.Flag,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp),
                                            tint = if (idx == 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondary
                                        )
                                        Column(Modifier.weight(1f)) {
                                            Text(ns.stop.name, style = MaterialTheme.typography.bodyMedium)
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                                            ) {
                                                Icon(
                                                    Icons.Default.DirectionsWalk,
                                                    contentDescription = null,
                                                    modifier = Modifier.size(13.dp),
                                                    tint = MaterialTheme.colorScheme.primary
                                                )
                                                Text(walk, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                                            }
                                        }
                                        if (idx == 0) {
                                            AssistChip(onClick = {
                                                val uri = android.net.Uri.parse("google.navigation:q=${ns.stop.lat},${ns.stop.lon}&mode=w")
                                                val intent = android.content.Intent(android.content.Intent.ACTION_VIEW, uri).setPackage("com.google.android.apps.maps")
                                                runCatching { context.startActivity(intent) }.onFailure {
                                                    val web = android.net.Uri.parse("https://www.google.com/maps/dir/?api=1&destination=${ns.stop.lat},${ns.stop.lon}&travelmode=walking")
                                                    runCatching { context.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, web)) }
                                                }
                                            }, label = { Text(stringResource(R.string.nav)) })
                                        }
                                    }
                                    val deps = ns.departures.take(3)
                                    if (deps.isEmpty()) {
                                        Text(stringResource(R.string.no_departure_times), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.secondary)
                                    } else {
                                        deps.forEach { d ->
                                            val tag = flexServiceTag(d.routeShortName, d.routeLongName, d.headsign)
                                            val label = buildString {
                                                append(d.departureTime.take(5))
                                                append("  ")
                                                append(d.routeShortName ?: "?")
                                                d.headsign?.takeIf { it.isNotBlank() }?.let { append(" → $it") }
                                                if (d.realtime) append(" • live")
                                                if (d.isLastOfDay) append(" • laatste rit")
                                                if (tag != null) append(" • $tag")
                                            }
                                            Text(
                                                label,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = when {
                                                    d.isLastOfDay -> DdaError
                                                    tag != null -> DdaFlexPurple
                                                    d.realtime -> MaterialTheme.colorScheme.primary
                                                    else -> MaterialTheme.colorScheme.onSurface
                                                }
                                            )
                                        }
                                        val flexTag = ns.departures.firstNotNullOfOrNull { flexServiceTag(it.routeShortName, it.routeLongName, it.headsign) }
                                        if (flexTag != null) {
                                            Text(flexContactInfo(flexTag), style = MaterialTheme.typography.labelSmall, color = DdaFlexPurple)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        SmallFloatingActionButton(
            onClick = { planOpen = !planOpen },
            modifier = Modifier.align(Alignment.BottomStart).padding(start = 12.dp, bottom = 72.dp)
        ) { Icon(Icons.Default.Directions, contentDescription = stringResource(R.string.plan_trip), modifier = Modifier.size(22.dp)) }

        if (planOpen) {
            TripPlannerBar(
                modifier = Modifier.align(Alignment.BottomCenter).padding(start = 12.dp, end = 12.dp, bottom = 72.dp).fillMaxWidth(),
                onCalculate = { dest, time -> viewModel.planTrip(dest, time) },
                onClose = { planOpen = false },
                result = state.tripPlanResult,
                loading = state.tripPlanLoading,
                destName = state.tripPlanDestName,
                destLat = state.tripPlanDestLat,
                destLon = state.tripPlanDestLon
            )
        }

        if (!syncPromptDismissed && !state.loading && state.staticStops.isEmpty() && state.feedStatuses.isNotEmpty()) {
            androidx.compose.material3.AlertDialog(
                onDismissRequest = { syncPromptDismissed = true },
                title = { Text(stringResource(R.string.sync_needed)) },
                text = { Text(stringResource(R.string.sync_needed_text)) },
                confirmButton = {
                    androidx.compose.material3.TextButton(onClick = { syncPromptDismissed = true; onOpenSettings() }) { Text(stringResource(R.string.go_to_settings)) }
                },
                dismissButton = {
                    androidx.compose.material3.TextButton(onClick = { syncPromptDismissed = true }) { Text(stringResource(R.string.later)) }
                }
            )
        }
    }
}

@Composable
private fun TripPlannerBar(
    modifier: Modifier = Modifier,
    onCalculate: (String, String) -> Unit,
    onClose: () -> Unit = {},
    result: String?,
    loading: Boolean,
    destName: String? = null,
    destLat: Double? = null,
    destLon: Double? = null,
) {
    var dest by remember { mutableStateOf("") }
    var time by remember { mutableStateOf(java.time.LocalTime.now().plusMinutes(5).format(java.time.format.DateTimeFormatter.ofPattern("HH:mm"))) }
    val uriHandler = androidx.compose.ui.platform.LocalUriHandler.current
    val context = LocalContext.current
    Card(modifier = modifier, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f))) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.plan_trip), style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                AssistChip(onClick = onClose, label = { Text(stringResource(R.string.close)) })
            }
            OutlinedTextField(value = dest, onValueChange = { dest = it }, label = { Text(stringResource(R.string.destination_hint)) }, singleLine = true, modifier = Modifier.fillMaxWidth())
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(value = time, onValueChange = { time = it }, label = { Text(stringResource(R.string.departure)) }, singleLine = true, modifier = Modifier.width(96.dp))
                Button(onClick = { onCalculate(dest, time) }, enabled = !loading, modifier = Modifier.weight(1f)) { Text(if (loading) stringResource(R.string.busy) else stringResource(R.string.calculate_route)) }
            }
            if (!result.isNullOrBlank()) {
                Text(result, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
            }
            if (destLat != null && destLon != null) {
                val encodedName = java.net.URLEncoder.encode(destName ?: dest, "UTF-8")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    androidx.compose.material3.OutlinedButton(onClick = {
                        val uri = Uri.parse("https://www.google.com/maps/dir/?api=1&destination=$destLat,$destLon&travelmode=transit")
                        runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, uri)) }
                    }, modifier = Modifier.weight(1f)) { Text("Google Maps OV") }
                    androidx.compose.material3.OutlinedButton(onClick = {
                        val uri = Uri.parse("https://9292.nl/?naar=$encodedName")
                        runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, uri)) }
                    }, modifier = Modifier.weight(1f)) { Text("9292.nl") }
                }
            }
        }
    }
}

@Composable
private fun StatusCard(state: LiveMapUiState) {
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.97f))) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(if (state.loading) stringResource(R.string.loading) else stringResource(R.string.vehicles_count, state.vehicles.size), style = MaterialTheme.typography.titleSmall)
            val ts = state.lastUpdateEpochSeconds
            if (ts != null) {
                val fmt = SimpleDateFormat("HH:mm:ss", Locale.getDefault())
                val age = (System.currentTimeMillis() / 1000) - ts
                Text(stringResource(R.string.update_at, fmt.format(Date(ts * 1000)), if (age > 90) stringResource(R.string.outdated) else ""), style = MaterialTheme.typography.bodySmall, color = if (age > 90) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface)
            }
            if (!state.lineFilter.isNullOrBlank() && state.vehicles.isEmpty() && !state.loading) {
                val next = state.nextDepartures.firstOrNull()
                if (next != null) {
                    Text(stringResource(R.string.no_bus_active, state.lineFilter ?: "", next.departureTime, next.stopName, next.headsign?.takeIf { it.isNotBlank() }?.let { " → $it" } ?: ""), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                } else {
                    Text(stringResource(R.string.no_bus_no_schedule, state.lineFilter ?: ""), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.secondary)
                }
            }
            if (state.feedStatuses.isNotEmpty() && state.feedStatuses.none { it.ok } && !state.loading) {
                Text(stringResource(R.string.offline_data), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
            }
            if (state.staticStops.isEmpty() && state.routeShapes.isEmpty() && !state.loading) {
                Text(stringResource(R.string.sync_needed), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.secondary)
            }
            val feedErrors = state.feedStatuses.filter { !it.ok || it.lastError != null }
            if (feedErrors.isNotEmpty()) {
                feedErrors.take(2).forEach { s ->
                    val err = s.lastError
                    val msg = when {
                        err == null -> stringResource(R.string.feed_status_err, s.source)
                        err.contains("429") -> "${s.source}: ${stringResource(R.string.rate_limited)}"
                        err.contains("401") || err.contains("403") -> "${s.source}: ${stringResource(R.string.access_denied)}"
                        err.startsWith("Cache:") -> "${s.source}: cache"
                        else -> "${s.source}: ${err.take(48)}"
                    }
                    Text(msg, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error, maxLines = 1)
                }
            }
            if (state.alerts.isNotEmpty()) {
                Text(stringResource(R.string.alerts_count, state.alerts.size), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.secondary, maxLines = 1)
            }
        }
    }
}

@Composable
private fun VehicleDetailCard(vehicle: TransitVehicle, follow: Boolean, alarmSet: Boolean, onToggleFollow: () -> Unit, onToggleAlarm: () -> Unit, modifier: Modifier = Modifier) {
    Card(modifier = modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f))) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(stringResource(R.string.vehicle_line_operator, vehicle.lineNumber ?: "?", vehicle.operator), style = MaterialTheme.typography.titleMedium)
            Text(stringResource(R.string.vehicle_id_label, vehicle.id.substringAfter(':', vehicle.id)))
            Text(stringResource(R.string.trip_route_label, vehicle.tripId ?: vehicle.routeId ?: "n/b"))
            Text(stringResource(R.string.direction_label, vehicle.directionId?.let { if (it == 0) "Heen (0)" else "Terug (1)" } ?: vehicle.bearing?.let { "%.0f°".format(it) } ?: "n/b"))
            Text(stringResource(R.string.position_label, vehicle.latitude?.let { "%.5f".format(it) } ?: "n/b", vehicle.longitude?.let { "%.5f".format(it) } ?: "n/b"))
            Text(stringResource(R.string.speed_label, vehicle.speedKmh?.let { "%.1f km/u".format(it) } ?: "n/b"))
            Text(stringResource(R.string.last_update_label, vehicle.lastUpdateEpochSeconds?.let { SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date(it * 1000)) } ?: "n/b"))
            Text(stringResource(R.string.data_quality_label, vehicle.positionType.toString()), color = when (vehicle.positionType) {
                PositionType.LIVE_GPS -> MaterialTheme.colorScheme.tertiary
                PositionType.ESTIMATED -> MaterialTheme.colorScheme.secondary
                PositionType.STALE -> MaterialTheme.colorScheme.outline
                else -> MaterialTheme.colorScheme.error
            })
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 8.dp)) {
                Button(onClick = onToggleFollow) { Text(if (follow) "Stop volgen" else "Volg voertuig") }
                Button(onClick = onToggleAlarm) { Text(if (alarmSet) "Alarm uit" else "Busalarm") }
            }
        }
    }
}

@android.annotation.SuppressLint("MissingPermission")
@Composable
private fun TransitMap(
    vehicles: List<TransitVehicle>,
    selectedId: String?,
    followSelected: Boolean,
    routeShapes: List<List<Pair<Double, Double>>>,
    staticStops: List<StaticStop>,
    mapMode: String,
    use3D: Boolean,
    locationEnabled: Boolean,
    lineFilter: String?,
    routeFocusNonce: Int,
    nextDepartures: List<NextDeparture>,
    localizeNonce: Int,
    stopRouteShapes: List<List<Pair<Double, Double>>>,
    nearbyStops: List<NearbyStop>,
    nearbyPanelOpen: Boolean,
    showBusStops: Boolean,
    showBusRoutes: Boolean,
    showTrainStops: Boolean,
    showTrainRoutes: Boolean,
    showHuub: Boolean,
    showTrails: Boolean,
    vehicleTrails: List<List<Pair<Double, Double>>>,
    backendBaseUrl: String,
    onSelect: (String?) -> Unit,
    onUserRouteDistance: (Double?) -> Unit,
    onSelectNextDeparture: (NextDeparture?) -> Unit,
    onSelectStop: (StaticStop?) -> Unit,
    onBboxChanged: (Double, Double, Double, Double) -> Unit = { _, _, _, _ -> },
) {
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    var mapLibreMap by remember { mutableStateOf<MapLibreMap?>(null) }
    var styleReady by remember { mutableStateOf(false) }
    var zoomedToUser by remember { mutableStateOf(false) }
    var lastFocusedNonce by remember { mutableStateOf(-1) }
    var userLocation by remember { mutableStateOf<Pair<Double, Double>?>(null) }
    val latestNextDepartures by rememberUpdatedState(nextDepartures)
    val latestOnSelectNextDeparture by rememberUpdatedState(onSelectNextDeparture)
    val latestOnSelect by rememberUpdatedState(onSelect)
    val latestStaticStops by rememberUpdatedState(staticStops)
    val latestOnSelectStop by rememberUpdatedState(onSelectStop)
    val latestNearbyStops by rememberUpdatedState(nearbyStops)
    val latestOnBboxChanged by rememberUpdatedState(onBboxChanged)

    val mapView = remember {
        MapLibre.getInstance(context)
        MapView(context).apply {
            getMapAsync { map ->
                map.uiSettings.isLogoEnabled = false
                map.uiSettings.isAttributionEnabled = true
                map.uiSettings.isCompassEnabled = true
                map.uiSettings.isRotateGesturesEnabled = true
                map.uiSettings.compassGravity = android.view.Gravity.TOP or android.view.Gravity.END
                @Suppress("DEPRECATION")
                map.uiSettings.setCompassMargins(0, 120, 24, 0)
                map.addOnCameraIdleListener {
                    val b = map.projection.visibleRegion.latLngBounds
                    latestOnBboxChanged(b.latitudeSouth, b.longitudeWest, b.latitudeNorth, b.longitudeEast)
                }
                map.addOnMapClickListener { point ->
                    runCatching {
                        val screen = map.projection.toScreenLocation(point)
                        val nearbyHits = map.queryRenderedFeatures(screen, "nearby-stops-circle-layer", "nearby-stops-label-layer")
                        val nearbyHit = nearbyHits.firstOrNull()
                        if (nearbyHit != null) {
                            val sid = runCatching { nearbyHit.getStringProperty("stopId") }.getOrNull()
                            val ns = sid?.let { id -> latestNearbyStops.firstOrNull { it.stop.stopId == id } }
                            if (ns != null) {
                                latestOnSelectNextDeparture(null)
                                latestOnSelect(null)
                                latestOnSelectStop(ns.stop)
                                return@addOnMapClickListener true
                            }
                        }
                        val ndHits = map.queryRenderedFeatures(screen, "next-departures-circle-layer", "next-departures-symbol-layer")
                        val ndHit = ndHits.firstOrNull()
                        if (ndHit != null) {
                            val ndid = runCatching { ndHit.getStringProperty("ndid") }.getOrNull()
                            val nd = ndid?.let { id -> latestNextDepartures.firstOrNull { idxNd -> "${latestNextDepartures.indexOf(idxNd)}_${idxNd.departureTime}_${idxNd.stopName}" == id } }
                            latestOnSelectNextDeparture(nd)
                            latestOnSelectStop(null)
                            latestOnSelect(null)
                            return@addOnMapClickListener true
                        }
                        val vehicleHits = map.queryRenderedFeatures(screen, "vehicles-unclustered-layer", "vehicles-cluster-layer")
                        val hit = vehicleHits.firstOrNull()
                        if (hit != null) {
                            val cluster = runCatching { hit.getBooleanProperty("cluster") }.getOrDefault(false)
                            if (cluster) {
                                val src = map.style?.getSourceAs<GeoJsonSource>("vehicles-source")
                                val nextZoom = (src?.getClusterExpansionZoom(hit)?.toDouble() ?: (map.cameraPosition.zoom + 2.0))
                                val geom = hit.geometry() as? Point
                                val target = if (geom != null) LatLng(geom.latitude(), geom.longitude()) else point
                                map.animateCamera(CameraUpdateFactory.newLatLngZoom(target, nextZoom))
                            } else {
                                val vid = runCatching { if (hit.hasProperty("id")) hit.getStringProperty("id") else null }.getOrNull()
                                latestOnSelectNextDeparture(null)
                                latestOnSelectStop(null)
                                latestOnSelect(vid)
                            }
                        } else {
                            val stopHits = map.queryRenderedFeatures(screen, "stops-layer", "stations-layer")
                            val stopHit = stopHits.firstOrNull()
                            if (stopHit != null) {
                                val sid = runCatching { stopHit.getStringProperty("stopId") }.getOrNull()
                                val st = sid?.let { id -> latestStaticStops.firstOrNull { it.stopId == id } }
                                latestOnSelectNextDeparture(null)
                                latestOnSelect(null)
                                latestOnSelectStop(st)
                            } else {
                                latestOnSelectNextDeparture(null)
                                latestOnSelectStop(null)
                                latestOnSelect(null)
                            }
                        }
                    }
                    true
                }
                mapLibreMap = map
            }
        }
    }

    DisposableEffect(lifecycle, mapView) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> mapView.onStart()
                Lifecycle.Event.ON_RESUME -> mapView.onResume()
                Lifecycle.Event.ON_PAUSE -> mapView.onPause()
                Lifecycle.Event.ON_STOP -> mapView.onStop()
                Lifecycle.Event.ON_DESTROY -> { }
                else -> Unit
            }
        }
        lifecycle.addObserver(observer)
        onDispose {
            lifecycle.removeObserver(observer)
            mapView.onDestroy()
        }
    }

    LaunchedEffect(mapMode, use3D, backendBaseUrl, mapLibreMap) {
        val map = mapLibreMap ?: return@LaunchedEffect
        styleReady = false
        applyStyle(map, context, mapMode, use3D, backendBaseUrl) { styleReady = true }
    }

    LaunchedEffect(routeShapes, staticStops, vehicleTrails, styleReady, mapLibreMap) {
        val map = mapLibreMap ?: return@LaunchedEffect
        if (!styleReady) return@LaunchedEffect
        val style = map.style ?: return@LaunchedEffect
        val routeFeatures = routeShapes.mapNotNull { pts ->
            if (pts.size < 2) null else Feature.fromGeometry(LineString.fromLngLats(pts.map { (lat, lon) -> Point.fromLngLat(lon, lat) }))
        }
        style.getSourceAs<GeoJsonSource>("routes-source")?.setGeoJson(FeatureCollection.fromFeatures(routeFeatures))
        val stopFeatures = staticStops.map { s ->
            Feature.fromGeometry(Point.fromLngLat(s.lon, s.lat)).apply {
                addStringProperty("stopId", s.stopId)
                addStringProperty("name", s.name)
                addStringProperty("kind", s.kind)
                addNumberProperty("routeCount", s.routeCount)
                addBooleanProperty("multi", s.routeCount > 1 || s.stopIds.size > 1)
            }
        }
        style.getSourceAs<GeoJsonSource>("stops-source")?.setGeoJson(FeatureCollection.fromFeatures(stopFeatures))
        val trailFeatures = vehicleTrails.mapNotNull { pts ->
            if (pts.size < 2) null else Feature.fromGeometry(LineString.fromLngLats(pts.map { (lat, lon) -> Point.fromLngLat(lon, lat) }))
        }
        style.getSourceAs<GeoJsonSource>("trails-source")?.setGeoJson(FeatureCollection.fromFeatures(trailFeatures))
    }

    LaunchedEffect(routeFocusNonce, routeShapes, styleReady, mapLibreMap, lineFilter) {
        val map = mapLibreMap ?: return@LaunchedEffect
        if (!styleReady || lineFilter.isNullOrBlank() || routeShapes.isEmpty()) return@LaunchedEffect
        if (routeFocusNonce == lastFocusedNonce) return@LaunchedEffect
        val points = routeShapes.flatten()
        if (points.isEmpty()) return@LaunchedEffect
        val builder = org.maplibre.android.geometry.LatLngBounds.Builder()
        points.forEach { (lat, lon) -> builder.include(LatLng(lat, lon)) }
        runCatching {
            map.animateCamera(CameraUpdateFactory.newLatLngBounds(builder.build(), 80))
            lastFocusedNonce = routeFocusNonce
        }
    }

    LaunchedEffect(lineFilter, routeShapes, userLocation) {
        val loc = userLocation
        if (lineFilter.isNullOrBlank() || routeShapes.isEmpty() || loc == null) {
            onUserRouteDistance(null)
            return@LaunchedEffect
        }
        val dist = RouteProximity.minDistanceMetersToRoute(loc.first, loc.second, routeShapes)
        onUserRouteDistance(dist)
    }

    LaunchedEffect(lineFilter, styleReady, mapLibreMap) {
        val map = mapLibreMap ?: return@LaunchedEffect
        if (!styleReady) return@LaunchedEffect
        val style = map.style ?: return@LaunchedEffect
        applyLineSelectionStyle(style, !lineFilter.isNullOrBlank())
    }

    LaunchedEffect(showBusStops, showBusRoutes, showTrainStops, showTrainRoutes, styleReady, mapLibreMap) {
        val map = mapLibreMap ?: return@LaunchedEffect
        if (!styleReady) return@LaunchedEffect
        val style = map.style ?: return@LaunchedEffect
        // Both branches are MapLibre's own visibility constants; inlining the choice at
        // each call keeps the value visible to lint's WrongConstant check (it cannot
        // resolve a helper call to a constant).
        style.getLayer("stops-layer")?.setProperties(PropertyFactory.visibility(if (showBusStops) Property.VISIBLE else Property.NONE))
        style.getLayer("stations-layer")?.setProperties(PropertyFactory.visibility(if (showTrainStops) Property.VISIBLE else Property.NONE))
        style.getLayer("routes-layer")?.setProperties(PropertyFactory.visibility(if (showBusRoutes) Property.VISIBLE else Property.NONE))
        style.getLayer("stop-routes-layer")?.setProperties(PropertyFactory.visibility(if (showTrainRoutes || showBusRoutes) Property.VISIBLE else Property.NONE))
    }

    LaunchedEffect(stopRouteShapes, styleReady, mapLibreMap) {
        val map = mapLibreMap ?: return@LaunchedEffect
        if (!styleReady) return@LaunchedEffect
        val style = map.style ?: return@LaunchedEffect
        val feats = stopRouteShapes.mapNotNull { pts ->
            if (pts.size < 2) null else Feature.fromGeometry(LineString.fromLngLats(pts.map { (lat, lon) -> Point.fromLngLat(lon, lat) }))
        }
        style.getSourceAs<GeoJsonSource>("stop-routes-source")?.setGeoJson(FeatureCollection.fromFeatures(feats))
    }

    LaunchedEffect(nearbyStops, nearbyPanelOpen, styleReady, mapLibreMap) {
        val map = mapLibreMap ?: return@LaunchedEffect
        if (!styleReady) return@LaunchedEffect
        val style = map.style ?: return@LaunchedEffect
        val feats = if (nearbyPanelOpen) nearbyStops.mapIndexed { idx, ns ->
            Feature.fromGeometry(Point.fromLngLat(ns.stop.lon, ns.stop.lat)).apply {
                addStringProperty("stopId", ns.stop.stopId)
                addStringProperty("name", ns.stop.name)
                addStringProperty("walk", "${ns.walkMinutes} min")
                addBooleanProperty("nearest", idx == 0)
            }
        } else emptyList()
        style.getSourceAs<GeoJsonSource>("nearby-stops-source")?.setGeoJson(FeatureCollection.fromFeatures(feats))
        val route = if (nearbyPanelOpen) nearbyStops.firstOrNull()?.walkRoute.orEmpty() else emptyList()
        val routeFeat = if (route.size >= 2) arrayOf(Feature.fromGeometry(LineString.fromLngLats(route.map { (lat, lon) -> Point.fromLngLat(lon, lat) }))) else emptyArray()
        style.getSourceAs<GeoJsonSource>("walk-route-source")?.setGeoJson(FeatureCollection.fromFeatures(routeFeat))
        if (nearbyPanelOpen && route.size >= 2) {
            val b = org.maplibre.android.geometry.LatLngBounds.Builder()
            route.forEach { (lat, lon) -> b.include(LatLng(lat, lon)) }
            runCatching { map.animateCamera(CameraUpdateFactory.newLatLngBounds(b.build(), 120)) }
        }
    }

    val selectedVehicle = vehicles.firstOrNull { it.id == selectedId }
    LaunchedEffect(vehicles, selectedId, followSelected, selectedVehicle?.latitude, selectedVehicle?.longitude, styleReady, mapLibreMap) {
        val map = mapLibreMap ?: return@LaunchedEffect
        if (!styleReady) return@LaunchedEffect
        val style = map.style ?: return@LaunchedEffect
        val features = vehicles.mapNotNull { v ->
            val lat = v.latitude ?: return@mapNotNull null
            val lon = v.longitude ?: return@mapNotNull null
            Feature.fromGeometry(Point.fromLngLat(lon, lat)).apply {
                addStringProperty("id", v.id)
                addStringProperty("line", v.lineNumber ?: "?")
                addStringProperty("operator", v.operator)
                addStringProperty("status", v.positionType.name)
                addBooleanProperty("selected", v.id == selectedId)
                v.bearing?.let { addNumberProperty("bearing", it.toDouble()) }
                val vt = when {
                    v.operator.contains("NS", ignoreCase = true) || v.operator.contains("train", ignoreCase = true) -> "TRAIN"
                    v.operator.contains("NMBS", ignoreCase = true) || v.operator.contains("SNCB", ignoreCase = true) -> "TRAIN"
                    (v.lineNumber ?: "").let { it.startsWith("SPR", true) || it.startsWith("IC", true) || it.startsWith("S", true) && it.length <= 4 } -> "TRAIN"
                    (v.routeId ?: "").contains("IFF:", true) || (v.tripId ?: "").contains("IFF:", true) -> "TRAIN"
                    else -> "BUS"
                }
                addStringProperty("vehicleType", vt)
                routeIconKey(context, v.operator, v.lineNumber, v.destination, vt)?.let { addStringProperty("iconKey", it) }
            }
        }
        style.getSourceAs<GeoJsonSource>("vehicles-source")?.setGeoJson(FeatureCollection.fromFeatures(features))
        if (followSelected && selectedVehicle?.latitude != null && selectedVehicle.longitude != null) {
            map.animateCamera(CameraUpdateFactory.newLatLngZoom(LatLng(selectedVehicle.latitude!!, selectedVehicle.longitude!!), 14.0))
        }
    }

    LaunchedEffect(nextDepartures, styleReady, mapLibreMap) {
        val map = mapLibreMap ?: return@LaunchedEffect
        if (!styleReady) return@LaunchedEffect
        val style = map.style ?: return@LaunchedEffect
        val features = nextDepartures.mapIndexedNotNull { idx, nd ->
            val lat = nd.lat ?: return@mapIndexedNotNull null
            val lon = nd.lon ?: return@mapIndexedNotNull null
            Feature.fromGeometry(Point.fromLngLat(lon, lat)).apply {
                addStringProperty("ndid", "${idx}_${nd.departureTime}_${nd.stopName}")
                addStringProperty("time", nd.departureTime)
                addStringProperty("stop", nd.stopName)
                addStringProperty("headsign", nd.headsign ?: "")
                addStringProperty("route", nd.routeShortName ?: "")
            }
        }
        style.getSourceAs<GeoJsonSource>("next-departures-source")?.setGeoJson(FeatureCollection.fromFeatures(features))
    }

    DisposableEffect(locationEnabled, styleReady, mapLibreMap) {
        val map = mapLibreMap
        val fine = androidx.core.content.ContextCompat.checkSelfPermission(context, android.Manifest.permission.ACCESS_FINE_LOCATION) == android.content.pm.PackageManager.PERMISSION_GRANTED
        val coarse = androidx.core.content.ContextCompat.checkSelfPermission(context, android.Manifest.permission.ACCESS_COARSE_LOCATION) == android.content.pm.PackageManager.PERMISSION_GRANTED
        if (map == null || !locationEnabled || !(fine || coarse)) {
            userLocation = null
            zoomedToUser = false
            onDispose { }
        } else if (!styleReady) {
            onDispose { }
        } else {
            val lm = context.getSystemService(android.content.Context.LOCATION_SERVICE) as android.location.LocationManager
            val listener = object : android.location.LocationListener {
                override fun onLocationChanged(loc: android.location.Location) {
                    userLocation = loc.latitude to loc.longitude
                    if (!zoomedToUser) {
                        map.animateCamera(CameraUpdateFactory.newLatLngZoom(LatLng(loc.latitude, loc.longitude), 15.0))
                        zoomedToUser = true
                    }
                }
            }
            val providers = listOf(android.location.LocationManager.GPS_PROVIDER, android.location.LocationManager.NETWORK_PROVIDER, android.location.LocationManager.FUSED_PROVIDER)
                .filter { runCatching { lm.isProviderEnabled(it) }.getOrDefault(false) }
            runCatching {
                val last = providers.firstNotNullOfOrNull { p -> runCatching { lm.getLastKnownLocation(p) }.getOrNull() }
                if (last != null) {
                    userLocation = last.latitude to last.longitude
                    if (!zoomedToUser) {
                        map.animateCamera(CameraUpdateFactory.newLatLngZoom(LatLng(last.latitude, last.longitude), 15.0))
                        zoomedToUser = true
                    }
                }
            }
            providers.forEach { p ->
                runCatching { lm.requestLocationUpdates(p, 5_000L, 5f, listener, android.os.Looper.getMainLooper()) }
            }
            onDispose { runCatching { lm.removeUpdates(listener) } }
        }
    }

    LaunchedEffect(userLocation, styleReady, mapLibreMap) {
        val map = mapLibreMap ?: return@LaunchedEffect
        if (!styleReady) return@LaunchedEffect
        val style = map.style ?: return@LaunchedEffect
        val loc = userLocation
        val feature = if (loc != null) Feature.fromGeometry(Point.fromLngLat(loc.second, loc.first)) else null
        val collection = if (feature != null) FeatureCollection.fromFeature(feature) else FeatureCollection.fromFeatures(emptyArray<Feature>())
        style.getSourceAs<GeoJsonSource>("user-location-source")?.setGeoJson(collection)
    }

    LaunchedEffect(localizeNonce, mapLibreMap) {
        val map = mapLibreMap ?: return@LaunchedEffect
        val loc = userLocation ?: return@LaunchedEffect
        if (localizeNonce > 0) {
            map.animateCamera(CameraUpdateFactory.newLatLngZoom(LatLng(loc.first, loc.second), 15.5))
        }
    }

    AndroidView(factory = { mapView }, modifier = Modifier.fillMaxSize())
}

@android.annotation.SuppressLint("MissingPermission")
private fun applyLineSelectionStyle(style: Style, lineSelected: Boolean) {
    style.getLayerAs<LineLayer>("routes-layer")?.setProperties(
        PropertyFactory.lineColor(if (lineSelected) "#0D47A1" else "#1976D2"),
        PropertyFactory.lineWidth(if (lineSelected) 6f else 3f),
        PropertyFactory.lineOpacity(if (lineSelected) 0.95f else 0.8f),
    )
    val stopsLayer = style.getLayer("stops-layer")
    stopsLayer?.minZoom = 0f
    style.getLayerAs<SymbolLayer>("stops-layer")?.setProperties(
        PropertyFactory.iconSize(Expression.interpolate(Expression.linear(), Expression.zoom(),
            Expression.stop(5, if (lineSelected) 0.26f else 0.22f),
            Expression.stop(8, if (lineSelected) 0.46f else 0.40f),
            Expression.stop(11, if (lineSelected) 0.62f else 0.55f),
            Expression.stop(14, if (lineSelected) 0.78f else 0.72f))),
        PropertyFactory.iconOpacity(if (lineSelected) 1f else 0.95f),
    )
    style.getLayerAs<CircleLayer>("vehicles-cluster-layer")?.setProperties(
        PropertyFactory.circleColor(if (lineSelected) "#00695C" else "#6A1B9A"),
    )
    style.getLayerAs<SymbolLayer>("vehicles-unclustered-layer")?.setProperties(
        PropertyFactory.iconSize(Expression.interpolate(Expression.linear(), Expression.zoom(),
            Expression.stop(8, if (lineSelected) 0.08f else 0.07f),
            Expression.stop(11, if (lineSelected) 0.12f else 0.10f),
            Expression.stop(13, if (lineSelected) 0.16f else 0.14f),
            Expression.stop(15, if (lineSelected) 0.20f else 0.18f),
            Expression.stop(18, if (lineSelected) 0.26f else 0.24f))),
        PropertyFactory.iconOpacity(Expression.switchCase(Expression.get("selected"), Expression.literal(1f), Expression.literal(if (lineSelected) 1f else 0.93f))),
    )
    style.getLayerAs<SymbolLayer>("vehicles-label-layer")?.setProperties(
        PropertyFactory.textSize(Expression.switchCase(Expression.get("selected"), Expression.literal(13f), Expression.literal(if (lineSelected) 12f else 11f))),
        PropertyFactory.textHaloWidth(if (lineSelected) 1.6f else 1.4f),
    )
}

private fun flexServiceTag(routeShort: String?, routeLong: String?, headsign: String?): String? {
    val hay = listOfNotNull(routeShort, routeLong, headsign).joinToString(" ").lowercase()
    return when {
        "huub" in hay -> "HUUB"
        "belbus" in hay -> "Belbus"
        "buurtbus" in hay -> "Buurtbus"
        "halte-taxi" in hay || "haltetaxi" in hay || "haltex" in hay -> "Halte-taxi"
        "flex" in hay || "vraagafhankelijk" in hay || "op afroep" in hay -> "Flex"
        else -> null
    }
}

private fun flexContactInfo(tag: String): String = when (tag) {
    "HUUB" -> "HUUB (De Lijn): 051 23 16 00 • delijn.be/huub"
    "Belbus" -> "Belbus (De Lijn): 015 40 88 88 • delijn.be/belbus"
    "Buurtbus" -> "Buurtbus: check lokale vervoerder/OV-info"
    "Halte-taxi" -> "Halte-taxi: check lokale vervoerder/OV-info"
    "Flex" -> "Flexvervoer: check lokale vervoerder/OV-info"
    else -> "Flexvervoer: check lokale vervoerder"
}

private fun routeIconKey(context: android.content.Context, operator: String, line: String?, destination: String?, vehicleType: String): String? {
    val op = operator.lowercase()
    val ln = (line ?: "").trim().lowercase()
    val dest = (destination ?: "").lowercase()
    fun slug(s: String) = s.lowercase().replace(Regex("[^a-z0-9]+"), "_").trim('_')
    fun exists(name: String): Boolean = context.resources.getIdentifier(name, "drawable", context.packageName) != 0

    // Specific known mappings
    if (vehicleType == "TRAIN" && "ns" in op && ("ic" in ln || "intercity" in dest) && "rotterdam" in dest) return "train-ns-ic-rotterdam"
    if (vehicleType == "TRAIN" && "ns" in op && ("spr" in ln || "sprinter" in dest) && "middelburg" in dest) return "train-ns-spr-middelburg"
    if (vehicleType == "TRAIN" && "arriva" in op && "roosendaal" in dest) return "train-arriva-roosendaal"
    if ("huub" in ln || "huub" in dest || "buurtbus" in ln || "buh" in ln) return "buurtbus-huub"

    val opSlug = when {
        "delijn" in op || "de lijn" in op -> "delijn"
        "zeeland" in op || "connexxion" in op -> "zeeland"
        "ns" in op -> "ns"
        "arriva" in op -> "arriva"
        vehicleType == "TRAIN" -> "train"
        else -> "zeeland"
    }
    val lineSlug = slug(ln)
    val destWords = dest.split(Regex("[^a-z0-9]+")).filter { it.length >= 3 }

    // Try exact: bus_delijn_42_brugge
    for (dw in destWords) {
        val cand = if (vehicleType == "TRAIN") "train_${opSlug}_${lineSlug}_${dw}" else "bus_${opSlug}_${lineSlug}_${dw}"
        if (exists(cand)) return cand.replace('_', '-')
    }
    // Try line+dest without operator variant
    for (dw in destWords) {
        val cand = if (vehicleType == "TRAIN") "train_${lineSlug}_${dw}" else "bus_${lineSlug}_${dw}"
        if (exists(cand)) return cand.replace('_', '-')
    }
    // Try operator+line
    val candLine = if (vehicleType == "TRAIN") "train_${opSlug}_${lineSlug}" else "bus_${opSlug}_${lineSlug}"
    if (lineSlug.isNotBlank() && exists(candLine)) return candLine.replace('_', '-')
    // Try buurtbus line
    if (lineSlug.isNotBlank()) {
        val b = "buurtbus_${lineSlug}"
        if (exists(b)) return b.replace('_', '-')
    }
    return null
}

private fun cartoTileUrl(backendBaseUrl: String, style: String): String {
    val base = backendBaseUrl.trim().trimEnd('/')
    return if (base.isNotBlank()) "$base/api/v1/tiles/carto/$style/{z}/{x}/{y}.png"
    else "https://basemaps.cartocdn.com/$style/{z}/{x}/{y}.png"
}

private fun darkStyleJson(@Suppress("UNUSED_PARAMETER") backendBaseUrl: String): String = """
{
  "version": 8,
  "name": "Dark",
  "sources": {
    "dark": {
      "type": "raster",
      "tiles": ["https://services.arcgisonline.com/ArcGIS/rest/services/Canvas/World_Dark_Gray_Base/MapServer/tile/{z}/{y}/{x}"],
      "tileSize": 256,
      "attribution": "© Esri, HERE, Garmin, OpenStreetMap contributors"
    }
  },
  "layers": [
    { "id": "dark", "type": "raster", "source": "dark" }
  ]
}
""".trimIndent()

private fun nightVisionStyleJson(@Suppress("UNUSED_PARAMETER") backendBaseUrl: String): String = """
{
  "version": 8,
  "name": "NightVision",
  "sources": {
    "nv-base": {
      "type": "raster",
      "tiles": ["https://services.arcgisonline.com/ArcGIS/rest/services/Canvas/World_Dark_Gray_Base/MapServer/tile/{z}/{y}/{x}"],
      "tileSize": 256,
      "attribution": "© Esri, HERE, Garmin, OpenStreetMap contributors"
    },
    "nv-overlay": {
      "type": "geojson",
      "data": {"type":"Feature","geometry":{"type":"Polygon","coordinates":[[[-180,-85],[180,-85],[180,85],[-180,85],[-180,-85]]]}}
    }
  },
  "layers": [
    { "id": "nv-base", "type": "raster", "source": "nv-base", "paint": { "raster-saturation": -1, "raster-brightness-max": 0.55, "raster-contrast": 0.3 } },
    { "id": "nv-green", "type": "fill", "source": "nv-overlay", "paint": { "fill-color": "#00FF66", "fill-opacity": 0.18 } }
  ]
}
""".trimIndent()

private fun applyStyle(map: MapLibreMap, context: android.content.Context, mapMode: String, use3D: Boolean, backendBaseUrl: String, onReady: () -> Unit) {
    val currentZoom = map.cameraPosition.zoom
    val styleJson = when (mapMode) {
        "satellite" -> SATELLITE_RASTER_STYLE
        "dark" -> darkStyleJson(backendBaseUrl)
        "nightvision" -> nightVisionStyleJson(backendBaseUrl)
        "terrain" -> TERRAIN_RASTER_STYLE
        else -> OSM_RASTER_STYLE
    }
    map.setStyle(Style.Builder().fromJson(styleJson)) { style ->
        runCatching {
            R.drawable::class.java.fields
                .filter { f -> f.name.startsWith("bus_") || f.name.startsWith("train_") || f.name.startsWith("buurtbus_") || f.name.startsWith("station_") }
                .forEach { f ->
                    runCatching {
                        val resId = f.getInt(null)
                        val bmp = android.graphics.BitmapFactory.decodeResource(context.resources, resId) ?: return@runCatching
                        val key = f.name.replace('_', '-') // style image key uses hyphens
                        style.addImage(key, bmp)
                    }
                }
        }
        runCatching { style.addImage("stop-multi-flag", makeStopFlagBitmap()) }
        val routes = GeoJsonSource("routes-source", FeatureCollection.fromFeatures(emptyArray<Feature>()))
        val stopRoutes = GeoJsonSource("stop-routes-source", FeatureCollection.fromFeatures(emptyArray<Feature>()))
        val walkRoute = GeoJsonSource("walk-route-source", FeatureCollection.fromFeatures(emptyArray<Feature>()))
        val trails = GeoJsonSource("trails-source", FeatureCollection.fromFeatures(emptyArray<Feature>()))
        val stops = GeoJsonSource("stops-source", FeatureCollection.fromFeatures(emptyArray<Feature>()))
        val vehicles = GeoJsonSource("vehicles-source", FeatureCollection.fromFeatures(emptyArray<Feature>()),
            GeoJsonOptions().withCluster(true).withClusterRadius(30).withClusterMaxZoom(10)
        )
        val userLocation = GeoJsonSource("user-location-source", FeatureCollection.fromFeatures(emptyArray<Feature>()))
        val nextDepartures = GeoJsonSource("next-departures-source", FeatureCollection.fromFeatures(emptyArray<Feature>()))
        val nearbyStops = GeoJsonSource("nearby-stops-source", FeatureCollection.fromFeatures(emptyArray<Feature>()))
        style.addSource(routes)
        style.addSource(stopRoutes)
        style.addSource(walkRoute)
        style.addSource(trails)
        style.addSource(stops)
        style.addSource(vehicles)
        style.addSource(userLocation)
        style.addSource(nextDepartures)
        style.addSource(nearbyStops)

        style.addLayer(LineLayer("routes-layer", "routes-source").withProperties(
            PropertyFactory.lineColor("#1976D2"),
            PropertyFactory.lineWidth(3f),
            PropertyFactory.lineOpacity(0.8f)
        ))
        style.addLayer(LineLayer("stop-routes-layer", "stop-routes-source").withProperties(
            PropertyFactory.lineColor("#00897B"),
            PropertyFactory.lineWidth(4f),
            PropertyFactory.lineOpacity(0.75f)
        ))
        style.addLayer(LineLayer("walk-route-layer", "walk-route-source").withProperties(
            PropertyFactory.lineColor("#1565C0"),
            PropertyFactory.lineWidth(5f),
            PropertyFactory.lineOpacity(0.9f),
            PropertyFactory.lineDasharray(arrayOf(1.5f, 1.2f))
        ))
        style.addLayer(LineLayer("trails-layer", "trails-source").withProperties(
            PropertyFactory.lineColor("#7B1FA2"),
            PropertyFactory.lineWidth(3f),
            PropertyFactory.lineOpacity(0.55f)
        ))
        style.addLayer(SymbolLayer("stops-layer", "stops-source").withProperties(
            PropertyFactory.iconImage("stop-multi-flag"),
            PropertyFactory.iconSize(Expression.interpolate(Expression.linear(), Expression.zoom(),
                Expression.stop(5, 0.22f), Expression.stop(8, 0.40f), Expression.stop(11, 0.55f), Expression.stop(14, 0.72f))),
            PropertyFactory.iconAllowOverlap(true),
            PropertyFactory.iconIgnorePlacement(true),
            PropertyFactory.iconAnchor("bottom"),
            PropertyFactory.textField(Expression.get("name")),
            PropertyFactory.textSize(Expression.interpolate(Expression.linear(), Expression.zoom(),
                Expression.stop(10, 0f), Expression.stop(11, 9f), Expression.stop(14, 11f))),
            PropertyFactory.textOffset(arrayOf(0f, 0.5f)),
            PropertyFactory.textColor("#FFFFFF"),
            PropertyFactory.textHaloColor("#263238"),
            PropertyFactory.textHaloWidth(1.1f),
            PropertyFactory.textOptional(true)
        ).withFilter(Expression.neq(Expression.get("kind"), Expression.literal("train"))))
        style.addLayer(SymbolLayer("stations-layer", "stops-source").withProperties(
            PropertyFactory.iconImage(Expression.switchCase(
                Expression.eq(Expression.get("kind"), Expression.literal("train")), Expression.literal("station-major"),
                Expression.literal("station-minor")
            )),
            PropertyFactory.iconSize(Expression.interpolate(Expression.linear(), Expression.zoom(),
                Expression.stop(6, 0.08f), Expression.stop(10, 0.14f), Expression.stop(14, 0.22f))),
            PropertyFactory.iconAllowOverlap(true),
            PropertyFactory.iconIgnorePlacement(true),
            PropertyFactory.textField(Expression.get("name")),
            PropertyFactory.textSize(10f),
            PropertyFactory.textOffset(arrayOf(0f, 1.6f)),
            PropertyFactory.textColor("#FFFFFF"),
            PropertyFactory.textHaloColor("#263238"),
            PropertyFactory.textHaloWidth(1.1f),
            PropertyFactory.textOptional(true)
        ).withFilter(Expression.eq(Expression.get("kind"), Expression.literal("train"))))
        style.addLayer(CircleLayer("vehicles-cluster-layer", "vehicles-source").withProperties(
            PropertyFactory.circleColor("#6A1B9A"),
            PropertyFactory.circleRadius(18f),
            PropertyFactory.circleOpacity(0.85f)
        ).withFilter(Expression.has("point_count")))
        style.addLayer(SymbolLayer("vehicles-cluster-count-layer", "vehicles-source").withProperties(
            PropertyFactory.textField(Expression.get("point_count_abbreviated")),
            PropertyFactory.textSize(12f),
            PropertyFactory.textColor("#FFFFFF"),
            PropertyFactory.textIgnorePlacement(true),
            PropertyFactory.textAllowOverlap(true)
        ).withFilter(Expression.has("point_count")))
        style.addLayer(SymbolLayer("vehicles-unclustered-layer", "vehicles-source").withProperties(
            PropertyFactory.iconImage(Expression.switchCase(
                Expression.has("iconKey"), Expression.get("iconKey"),
                Expression.any(
                    Expression.eq(Expression.get("vehicleType"), Expression.literal("TRAIN")),
                    Expression.eq(Expression.get("operator"), Expression.literal("NS"))
                ), Expression.switchCase(
                    Expression.`in`(Expression.literal("SPR"), Expression.toString(Expression.get("line"))), Expression.literal("train-ns-sprinter"),
                    Expression.`in`(Expression.literal("IC"), Expression.toString(Expression.get("line"))), Expression.literal("train-ns-intercity"),
                    Expression.eq(Expression.get("operator"), Expression.literal("Arriva")), Expression.literal("train-arriva"),
                    Expression.literal("train-generic")
                ),
                Expression.eq(Expression.get("operator"), Expression.literal("DeLijn")), Expression.literal("bus-delijn"),
                Expression.literal("bus-zeeland")
            )),
            PropertyFactory.iconSize(Expression.interpolate(Expression.linear(), Expression.zoom(),
                Expression.stop(8, 0.07f), Expression.stop(11, 0.10f), Expression.stop(13, 0.14f), Expression.stop(15, 0.18f), Expression.stop(18, 0.24f))),
            PropertyFactory.iconRotate(Expression.coalesce(Expression.get("bearing"), Expression.literal(0f))),
            PropertyFactory.iconRotationAlignment("map"),
            PropertyFactory.iconAllowOverlap(true),
            PropertyFactory.iconIgnorePlacement(true),
            PropertyFactory.iconOpacity(Expression.switchCase(Expression.get("selected"), Expression.literal(1f), Expression.literal(0.93f))),
        ).withFilter(Expression.not(Expression.has("point_count"))))
        style.addLayer(SymbolLayer("vehicles-label-layer", "vehicles-source").withProperties(
            PropertyFactory.textField(Expression.get("line")),
            PropertyFactory.textSize(Expression.switchCase(Expression.get("selected"), Expression.literal(13f), Expression.literal(11f))),
            PropertyFactory.textColor("#FFFFFF"),
            PropertyFactory.textHaloColor(Expression.switchCase(
                Expression.eq(Expression.get("operator"), Expression.literal("DeLijn")), Expression.literal("#7A5A00"),
                Expression.literal("#1B5E20")
            )),
            PropertyFactory.textHaloWidth(1.4f),
            PropertyFactory.textOffset(arrayOf(0f, 2.2f)),
            PropertyFactory.textIgnorePlacement(true),
            PropertyFactory.textAllowOverlap(true)
        ).withFilter(Expression.not(Expression.has("point_count"))))

        style.addLayer(CircleLayer("next-departures-circle-layer", "next-departures-source").withProperties(
            PropertyFactory.circleColor("#FF9800"),
            PropertyFactory.circleRadius(12f),
            PropertyFactory.circleOpacity(0.95f),
            PropertyFactory.circleStrokeColor("#FFFFFF"),
            PropertyFactory.circleStrokeWidth(2f)
        ))
        style.addLayer(SymbolLayer("next-departures-symbol-layer", "next-departures-source").withProperties(
            PropertyFactory.textField(Expression.get("time")),
            PropertyFactory.textSize(11f),
            PropertyFactory.textColor("#FFFFFF"),
            PropertyFactory.textHaloColor("#E65100"),
            PropertyFactory.textHaloWidth(1.0f),
            PropertyFactory.textOffset(arrayOf(0f, 1.8f)),
            PropertyFactory.textIgnorePlacement(true),
            PropertyFactory.textAllowOverlap(true)
        ))
        style.addLayer(CircleLayer("nearby-stops-circle-layer", "nearby-stops-source").withProperties(
            PropertyFactory.circleColor(Expression.switchCase(
                Expression.get("nearest"), Expression.literal("#1565C0"),
                Expression.literal("#F57C00")
            )),
            PropertyFactory.circleRadius(Expression.switchCase(Expression.get("nearest"), Expression.literal(12f), Expression.literal(9f))),
            PropertyFactory.circleOpacity(0.95f),
            PropertyFactory.circleStrokeColor("#FFFFFF"),
            PropertyFactory.circleStrokeWidth(2f)
        ))
        style.addLayer(SymbolLayer("nearby-stops-label-layer", "nearby-stops-source").withProperties(
            PropertyFactory.textField(Expression.get("walk")),
            PropertyFactory.textSize(11f),
            PropertyFactory.textColor("#FFFFFF"),
            PropertyFactory.textHaloColor("#263238"),
            PropertyFactory.textHaloWidth(1.2f),
            PropertyFactory.textOffset(arrayOf(0f, 1.9f)),
            PropertyFactory.textIgnorePlacement(true),
            PropertyFactory.textAllowOverlap(true)
        ))

        style.addLayer(CircleLayer("user-location-halo-layer", "user-location-source").withProperties(
            PropertyFactory.circleColor("#2196F3"),
            PropertyFactory.circleRadius(14f),
            PropertyFactory.circleOpacity(0.2f),
            PropertyFactory.circleStrokeWidth(0f)
        ))
        style.addLayer(CircleLayer("user-location-layer", "user-location-source").withProperties(
            PropertyFactory.circleColor("#2196F3"),
            PropertyFactory.circleRadius(7f),
            PropertyFactory.circleOpacity(1f),
            PropertyFactory.circleStrokeColor("#FFFFFF"),
            PropertyFactory.circleStrokeWidth(2.5f)
        ))

        android.os.Handler(android.os.Looper.getMainLooper()).postDelayed({
            if (map.style?.isFullyLoaded == true) onReady()
        }, 400)
    }
    val targetZoom = if (currentZoom < 4.0) 10.0 else currentZoom
    val targetCenter = if (currentZoom < 4.0) LatLng(51.25, 3.55) else map.cameraPosition.target ?: LatLng(51.25, 3.55)
    map.cameraPosition = CameraPosition.Builder()
        .target(targetCenter)
        .zoom(targetZoom)
        .tilt(if (use3D) 45.0 else 0.0)
        .build()
}

private fun makeStopFlagBitmap(): android.graphics.Bitmap {
    val w = 64
    val h = 80
    val bmp = android.graphics.Bitmap.createBitmap(w, h, android.graphics.Bitmap.Config.ARGB_8888)
    val c = android.graphics.Canvas(bmp)
    val p = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG)
    // pole
    p.color = android.graphics.Color.WHITE
    p.style = android.graphics.Paint.Style.STROKE
    p.strokeWidth = 4f
    c.drawLine(32f, 28f, 32f, 74f, p)
    // balloon
    p.style = android.graphics.Paint.Style.FILL
    p.color = android.graphics.Color.parseColor("#FF6D00")
    c.drawCircle(32f, 22f, 18f, p)
    p.style = android.graphics.Paint.Style.STROKE
    p.color = android.graphics.Color.WHITE
    p.strokeWidth = 3f
    c.drawCircle(32f, 22f, 18f, p)
    // white flag
    p.style = android.graphics.Paint.Style.FILL
    p.color = android.graphics.Color.WHITE
    val flag = android.graphics.Path().apply {
        moveTo(34f, 10f); lineTo(54f, 16f); lineTo(34f, 22f); close()
    }
    c.drawPath(flag, p)
    // inner dot
    p.color = android.graphics.Color.WHITE
    c.drawCircle(32f, 22f, 5f, p)
    return bmp
}
