package com.dda.livetransit.ui.taxi

import android.annotation.SuppressLint
import android.content.Context
import android.location.LocationManager
import androidx.lifecycle.ViewModel
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import kotlin.math.*

data class TaxiUiState(
    val userMunicipality: String? = null,
    val userRegion: String? = null,
    val userWaterGroup: String? = null,
    val expanded: Boolean = false,
    val taxis: List<TaxiCompany> = emptyList(),
    val allMunicipalities: List<String> = TaxiData.municipalities,
    val selectedMunicipality: String? = null,
    val note: String? = null,
)

@HiltViewModel
class TaxiViewModel @Inject constructor(@ApplicationContext private val context: Context) : ViewModel() {
    private val _ui = MutableStateFlow(TaxiUiState())
    val ui: StateFlow<TaxiUiState> = _ui.asStateFlow()

    private data class MunCenter(val name: String, val lat: Double, val lon: Double, val region: String, val waterGroup: String)
    private val MUNICIPALITY_CENTERS = listOf(
        MunCenter("Middelburg", 51.4988, 3.6109, "Walcheren", "NOORD"),
        MunCenter("Vlissingen", 51.4423, 3.5730, "Walcheren", "NOORD"),
        MunCenter("Veere", 51.5483, 3.6670, "Walcheren", "NOORD"),
        MunCenter("Noord-Beveland", 51.5850, 3.7600, "Noord-Beveland", "NOORD"),
        MunCenter("Goes", 51.5047, 3.8888, "Zuid-Beveland", "NOORD"),
        MunCenter("Kapelle", 51.4860, 3.9580, "Zuid-Beveland", "NOORD"),
        MunCenter("Borsele", 51.4260, 3.7350, "Zuid-Beveland", "NOORD"),
        MunCenter("Reimerswaal", 51.4510, 4.0200, "Zuid-Beveland", "NOORD"),
        MunCenter("Tholen", 51.5317, 4.2200, "Tholen", "NOORD"),
        MunCenter("Schouwen-Duiveland", 51.6500, 3.9200, "Schouwen-Duiveland", "NOORD"),
        MunCenter("Terneuzen", 51.3358, 3.8278, "Zeeuws-Vlaanderen", "ZUID"),
        MunCenter("Hulst", 51.2800, 4.0540, "Zeeuws-Vlaanderen", "ZUID"),
        MunCenter("Sluis", 51.3090, 3.3860, "Zeeuws-Vlaanderen", "ZUID"),
    )

    init { refresh() }

    fun refresh() {
        val loc = lastLocation()
        val (mun, reg, wg) = if (loc != null) nearestMunicipality(loc.first, loc.second) else Triple(null, null, null)
        selectMunicipality(mun, userMun = mun, userReg = reg, userWg = wg)
    }

    fun selectMunicipality(municipality: String?, userMun: String? = _ui.value.userMunicipality, userReg: String? = _ui.value.userRegion, userWg: String? = _ui.value.userWaterGroup) {
        val base = TaxiData.all
        val wg = userWg
        val (finalList, expanded, note) = when {
            municipality != null -> {
                val local = base.filter { it.municipality == municipality && (wg == null || it.waterGroup == wg || it.waterGroup == waterGroupForMunicipality(municipality)) }
                val extras = base.filter { municipality in it.extraMunicipalities && it.municipality != municipality }
                val withExtras = if (local.size <= 2 && extras.isNotEmpty()) (local + extras).distinct() else local
                val expandedArea = withExtras.isEmpty() && wg != null
                val list = if (expandedArea) base.filter { it.waterGroup == wg } else withExtras
                val note = when {
                    expandedArea -> "Geen directe hits in $municipality; uitgebreid binnen ${if (wg == "ZUID") "Zeeuws-Vlaanderen" else "Zeeland noordelijk van de Westerschelde"}."
                    local.size <= 2 && extras.isNotEmpty() -> "Weinig hits in $municipality; ook grens-taxi's uit Knokke/Brugge worden getoond."
                    else -> "Taxi's voor $municipality."
                }
                Triple(list, expandedArea, note)
            }
            wg != null -> {
                val list = base.filter { it.waterGroup == wg }
                val note = if (wg == "ZUID") "Zeeuws-Vlaanderen: taxi's boven de Westerschelde worden niet getoond (waterbarrière)." else "Taxi's in Zeeuws-Vlaanderen worden apart gehouden (Westerschelde/waterbarrière)."
                Triple(list, false, note)
            }
            else -> Triple(base, false, "Locatie onbekend: alle Zeeuwse taxi's per gemeente.")
        }
        _ui.value = _ui.value.copy(
            userMunicipality = userMun, userRegion = userReg, userWaterGroup = userWg,
            selectedMunicipality = municipality, taxis = finalList.sortedWith(compareBy({ it.municipality }, { it.name })),
            expanded = expanded, note = note
        )
    }

    fun showAllInWaterGroup() {
        val wg = _ui.value.userWaterGroup ?: return
        val list = TaxiData.all.filter { it.waterGroup == wg }.sortedWith(compareBy({ it.municipality }, { it.name }))
        _ui.value = _ui.value.copy(selectedMunicipality = null, taxis = list, expanded = true, note = "Alle taxi's binnen dezelfde waterzijde.")
    }

    @SuppressLint("MissingPermission")
    private fun lastLocation(): Pair<Double, Double>? {
        val lm = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager ?: return null
        val providers = listOf(LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER, LocationManager.FUSED_PROVIDER)
        val loc = providers.firstNotNullOfOrNull { p -> runCatching { lm.getLastKnownLocation(p) }.getOrNull() }
        return loc?.let { it.latitude to it.longitude }
    }

    private fun nearestMunicipality(lat: Double, lon: Double): Triple<String, String, String> {
        var best = MUNICIPALITY_CENTERS.first()
        var bestD = Double.MAX_VALUE
        for (m in MUNICIPALITY_CENTERS) {
            val d = hypot(lat - m.lat, (lon - m.lon) * cos(Math.toRadians(lat)))
            if (d < bestD) { bestD = d; best = m }
        }
        return Triple(best.name, best.region, best.waterGroup)
    }

    private fun waterGroupForMunicipality(m: String): String = MUNICIPALITY_CENTERS.firstOrNull { it.name == m }?.waterGroup ?: "NOORD"
}
