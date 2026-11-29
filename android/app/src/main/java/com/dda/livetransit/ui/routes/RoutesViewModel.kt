package com.dda.livetransit.ui.routes

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.dda.livetransit.core.transit.staticdb.RouteEntity
import com.dda.livetransit.core.transit.staticdb.StaticDao
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class RoutesViewModel @Inject constructor(private val dao: StaticDao): ViewModel() {
    private val _routes = MutableStateFlow<List<RouteEntity>>(emptyList())
    val routes: StateFlow<List<RouteEntity>> = _routes.asStateFlow()
    private val _msg = MutableStateFlow<String?>(null)
    val msg: StateFlow<String?> = _msg.asStateFlow()
    init { viewModelScope.launch {
        try {
            val r = dao.routesByShortName("42")
            _routes.value = r
            _msg.value = if (r.isEmpty()) "Geen routes gevonden. Sync eerst GTFS static in Instellingen." else null
        } catch (e: Exception) { _msg.value = e.message }
    } }
}
