package com.dda.livetransit.ui.livemap

import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.widget.TextView
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FloatingActionButton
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dda.livetransit.core.transit.model.PositionType
import com.dda.livetransit.core.transit.model.TransitVehicle
import org.maplibre.android.MapLibre
import org.maplibre.android.annotations.IconFactory
import org.maplibre.android.annotations.Marker
import org.maplibre.android.annotations.MarkerOptions
import org.maplibre.android.annotations.Polyline
import org.maplibre.android.annotations.PolylineOptions
import org.maplibre.android.camera.CameraPosition
import org.maplibre.android.camera.CameraUpdateFactory
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.MapView
import org.maplibre.android.maps.Style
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

@Composable
fun LiveMapScreen(
    modifier: Modifier = Modifier,
    viewModel: LiveMapViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val selected = state.vehicles.firstOrNull { it.id == state.selectedVehicleId }

    Box(modifier.fillMaxSize()) {
        TransitMap(
            vehicles = state.vehicles,
            selectedId = state.selectedVehicleId,
            followSelected = state.followSelected,
            routeShapes = state.routeShapes,
            staticStops = state.staticStops,
            useSatellite = state.useSatellite,
            use3D = state.use3D,
            onSelect = viewModel::selectVehicle,
        )

        Column(Modifier.align(Alignment.TopStart).padding(12.dp).fillMaxWidth(0.72f)) {
            StatusCard(state)
            Spacer(Modifier.padding(top = 8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AssistChip(
                    onClick = { viewModel.setLineFilter(if (state.lineFilter == "42") null else "42") },
                    label = { Text(if (state.lineFilter == "42") "Lijn 42" else "Alle") }
                )
                AssistChip(onClick = { viewModel.toggleSatellite() }, label = { Text(if (state.useSatellite) "Sat ✓" else "Sat") })
                AssistChip(onClick = { viewModel.toggle3D() }, label = { Text(if (state.use3D) "3D ✓" else "3D") })
            }
            OutlinedTextField(
                value = state.lineFilter ?: "",
                onValueChange = { viewModel.setLineFilter(it.ifBlank { null }) },
                label = { Text("Lijnfilter") },
                singleLine = true,
                modifier = Modifier.padding(top = 4.dp)
            )
        }

        FloatingActionButton(
            onClick = { viewModel.refresh() },
            modifier = Modifier.align(Alignment.TopEnd).padding(12.dp)
        ) { Icon(Icons.Default.Refresh, "Refresh") }

        if (selected != null) {
            VehicleDetailCard(
                vehicle = selected,
                follow = state.followSelected,
                alarmSet = state.alarmVehicleId == selected.id,
                onToggleFollow = viewModel::toggleFollow,
                onToggleAlarm = viewModel::toggleAlarmForSelected,
                modifier = Modifier.align(Alignment.BottomCenter).padding(12.dp)
            )
        }
    }
}

@Composable
private fun StatusCard(state: LiveMapUiState) {
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f))) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(if (state.loading) "Laden..." else "Voertuigen: ${state.vehicles.size}", style = MaterialTheme.typography.titleSmall)
            val ts = state.lastUpdateEpochSeconds
            if (ts != null) {
                val fmt = SimpleDateFormat("HH:mm:ss", Locale.getDefault())
                val age = (System.currentTimeMillis() / 1000) - ts
                Text("Update: ${fmt.format(Date(ts * 1000))}${if (age > 90) " (verouderd)" else ""}", style = MaterialTheme.typography.bodySmall, color = if (age > 90) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface)
            }
            if (state.feedStatuses.isNotEmpty() && state.feedStatuses.none { it.ok } && !state.loading) {
                Text("Geen actuele verbinding - data kan verouderd zijn.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
            }
            state.feedStatuses.forEach { s ->
                Text("${s.source}: ${if (s.ok) "✓ ${s.vehicleCount}" else "✗"}", style = MaterialTheme.typography.bodySmall)
                s.lastError?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error, maxLines = 1) }
            }
            if (state.alerts.isNotEmpty()) {
                Text("Meldingen: ${state.alerts.size}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.secondary)
                state.alerts.take(2).forEach { a ->
                    Text("• ${a.title}", style = MaterialTheme.typography.bodySmall, maxLines = 1)
                }
            }
        }
    }
}

@Composable
private fun VehicleDetailCard(vehicle: TransitVehicle, follow: Boolean, alarmSet: Boolean, onToggleFollow: () -> Unit, onToggleAlarm: () -> Unit, modifier: Modifier = Modifier) {
    Card(modifier = modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f))) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text("Lijn ${vehicle.lineNumber ?: "?"} • ${vehicle.operator}", style = MaterialTheme.typography.titleMedium)
            Text("Voertuig: ${vehicle.id.substringAfter(':', vehicle.id)}")
            Text("Rit/route: ${vehicle.tripId ?: vehicle.routeId ?: "n/b"}")
            Text("Richting: ${vehicle.directionId?.let { if (it == 0) "Heen (0)" else "Terug (1)" } ?: vehicle.bearing?.let { "%.0f°".format(it) } ?: "n/b"}")
            Text("Positie: ${vehicle.latitude?.let { "%.5f".format(it) } ?: "n/b"}, ${vehicle.longitude?.let { "%.5f".format(it) } ?: "n/b"}")
            Text("Snelheid: ${vehicle.speedKmh?.let { "%.1f km/u".format(it) } ?: "n/b"}")
            Text("Laatste update: ${vehicle.lastUpdateEpochSeconds?.let { SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date(it * 1000)) } ?: "n/b"}")
            Text("Datakwaliteit: ${vehicle.positionType}", color = when (vehicle.positionType) {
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

@Composable
private fun TransitMap(
    vehicles: List<TransitVehicle>,
    selectedId: String?,
    followSelected: Boolean,
    routeShapes: List<List<Pair<Double, Double>>>,
    staticStops: List<StaticStop>,
    useSatellite: Boolean,
    use3D: Boolean,
    onSelect: (String?) -> Unit,
) {
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    var mapLibreMap by remember { mutableStateOf<MapLibreMap?>(null) }
    val markers = remember { mutableMapOf<String, Marker>() }
    val shapeLines = remember { mutableListOf<Polyline>() }
    val stopMarkers = remember { mutableListOf<Marker>() }
    var styleGen by remember { mutableStateOf(0) }

    val mapView = remember {
        MapLibre.getInstance(context)
        MapView(context).apply {
            getMapAsync { map ->
                map.setStyle(Style.Builder().fromJson(OSM_RASTER_STYLE)) {
                    map.cameraPosition = CameraPosition.Builder()
                        .target(LatLng(51.2093, 3.2247))
                        .zoom(10.5)
                        .build()
                    map.setOnMarkerClickListener { marker ->
                        val snip = marker.snippet
                        if (snip != null && snip.startsWith("cluster:")) {
                            map.animateCamera(CameraUpdateFactory.newLatLngZoom(marker.position, (map.cameraPosition.zoom + 2.0).coerceAtMost(16.0)))
                        } else {
                            onSelect(snip)
                        }
                        true
                    }
                    map.addOnMapClickListener { onSelect(null); true }
                    mapLibreMap = map
                }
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
                Lifecycle.Event.ON_DESTROY -> { /* handled by onDispose */ }
                else -> Unit
            }
        }
        lifecycle.addObserver(observer)
        onDispose {
            lifecycle.removeObserver(observer)
            mapView.onDestroy()
        }
    }

    LaunchedEffect(useSatellite, use3D, mapLibreMap) {
        val map = mapLibreMap ?: return@LaunchedEffect
        map.setStyle(Style.Builder().fromJson(if (useSatellite) SATELLITE_RASTER_STYLE else OSM_RASTER_STYLE)) {
            markers.clear(); shapeLines.clear(); stopMarkers.clear()
            styleGen++
        }
        map.cameraPosition = CameraPosition.Builder(map.cameraPosition).tilt(if (use3D) 45.0 else 0.0).build()
    }

    LaunchedEffect(routeShapes, staticStops, mapLibreMap, styleGen) {
        val map = mapLibreMap ?: return@LaunchedEffect
        shapeLines.forEach { map.removePolyline(it) }
        shapeLines.clear()
        stopMarkers.forEach { map.removeMarker(it) }
        stopMarkers.clear()
        val iconFactory = IconFactory.getInstance(context)
        routeShapes.forEach { pts ->
            val opts = PolylineOptions().width(4f).color(Color.parseColor("#1976D2"))
            pts.forEach { (lat, lon) -> opts.add(LatLng(lat, lon)) }
            map.addPolyline(opts)?.let { shapeLines.add(it) }
        }
        staticStops.take(120).forEach { s ->
            val icon = iconFactory.fromBitmap(markerBitmap(context, "•", Color.parseColor("#455A64")))
            val m = map.addMarker(MarkerOptions().position(LatLng(s.lat, s.lon)).title(s.name).icon(icon))
            stopMarkers.add(m)
        }
    }

    val selectedVehicle = vehicles.firstOrNull { it.id == selectedId }
    LaunchedEffect(vehicles, selectedId, followSelected, selectedVehicle?.latitude, selectedVehicle?.longitude, mapLibreMap, styleGen) {
        val map = mapLibreMap ?: return@LaunchedEffect
        markers.values.toList().forEach { map.removeMarker(it) }
        markers.clear()
        val iconFactory = IconFactory.getInstance(context)
        val zoom = map.cameraPosition.zoom
        val clusterGrid = when {
            zoom < 10.5 -> 0.04
            zoom < 12.0 -> 0.02
            zoom < 13.5 -> 0.01
            else -> 0.0
        }
        val selected = vehicles.firstOrNull { it.id == selectedId }
        val toRender = vehicles.filter { it.latitude != null && it.longitude != null }
        if (clusterGrid > 0.0 && toRender.size > 20) {
            data class Cell(val gx: Int, val gy: Int)
            val grouped = toRender.groupBy { v -> Cell(((v.latitude!! / clusterGrid)).toInt(), ((v.longitude!! / clusterGrid)).toInt()) }
            grouped.forEach { (cell, group) ->
                val selInGroup = group.firstOrNull { it.id == selectedId }
                if (selInGroup != null) {
                    // render selected individually, cluster rest
                    val rest = group.filter { it.id != selectedId }
                    if (rest.size == 1) rest.forEach { v -> addVehicleMarker(map, iconFactory, context, v, selectedId, markers) }
                    else if (rest.isNotEmpty()) addClusterMarker(map, iconFactory, context, rest, cell, markers)
                    addVehicleMarker(map, iconFactory, context, selInGroup, selectedId, markers)
                } else if (group.size == 1) {
                    addVehicleMarker(map, iconFactory, context, group.first(), selectedId, markers)
                } else {
                    addClusterMarker(map, iconFactory, context, group, cell, markers)
                }
            }
        } else {
            toRender.forEach { v -> addVehicleMarker(map, iconFactory, context, v, selectedId, markers) }
        }
        selectedId?.let { id ->
            vehicles.firstOrNull { it.id == id }?.let { v ->
                val lat = v.latitude
                val lon = v.longitude
                if (lat != null && lon != null) {
                    map.animateCamera(CameraUpdateFactory.newLatLngZoom(LatLng(lat, lon), 13.5))
                }
            }
        }
    }

    AndroidView(factory = { mapView }, modifier = Modifier.fillMaxSize())
}

private fun addVehicleMarker(map: MapLibreMap, iconFactory: IconFactory, context: android.content.Context, v: TransitVehicle, selectedId: String?, markers: MutableMap<String, Marker>) {
    val lat = v.latitude ?: return
    val lon = v.longitude ?: return
    val color = when {
        v.id == selectedId -> Color.parseColor("#00E676")
        v.positionType == PositionType.STALE -> Color.parseColor("#9E9E9E")
        v.positionType == PositionType.ESTIMATED -> Color.parseColor("#FFB300")
        else -> Color.parseColor("#1E88E5")
    }
    val icon = iconFactory.fromBitmap(markerBitmap(context, v.lineNumber ?: "?", color))
    val marker = map.addMarker(MarkerOptions().position(LatLng(lat, lon)).title("Lijn ${v.lineNumber ?: "?"}").snippet(v.id).icon(icon))
    markers[v.id] = marker
}

private fun addClusterMarker(map: MapLibreMap, iconFactory: IconFactory, context: android.content.Context, group: List<TransitVehicle>, cell: Any, markers: MutableMap<String, Marker>) {
    val lat = group.mapNotNull { it.latitude }.average()
    val lon = group.mapNotNull { it.longitude }.average()
    val label = "${group.size}"
    val icon = iconFactory.fromBitmap(markerBitmap(context, label, Color.parseColor("#6A1B9A")))
    val id = "cluster:${lat}:${lon}:${group.size}"
    val marker = map.addMarker(MarkerOptions().position(LatLng(lat, lon)).title("$label voertuigen").snippet(id).icon(icon))
    markers[id] = marker
}

private fun markerBitmap(context: android.content.Context, label: String, color: Int): android.graphics.Bitmap {
    val tv = TextView(context).apply {
        text = label
        setTextColor(Color.WHITE)
        textSize = 12f
        setPadding(24, 12, 24, 12)
        gravity = Gravity.CENTER
        background = GradientDrawable().apply {
            cornerRadius = 24f
            setColor(color)
            setStroke(3, Color.WHITE)
        }
    }
    tv.measure(
        android.view.View.MeasureSpec.makeMeasureSpec(0, android.view.View.MeasureSpec.UNSPECIFIED),
        android.view.View.MeasureSpec.makeMeasureSpec(0, android.view.View.MeasureSpec.UNSPECIFIED)
    )
    tv.layout(0, 0, tv.measuredWidth, tv.measuredHeight)
    val bmp = android.graphics.Bitmap.createBitmap(tv.measuredWidth, tv.measuredHeight, android.graphics.Bitmap.Config.ARGB_8888)
    val canvas = android.graphics.Canvas(bmp)
    tv.draw(canvas)
    return bmp
}
