package com.dda.livetransit.ui.routes

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.dda.livetransit.core.transit.staticdb.RouteEntity
import com.dda.livetransit.core.transit.staticdb.StaticDao
import com.dda.livetransit.ui.favorites.FavoritesRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class RoutesViewModel @Inject constructor(private val dao: StaticDao, private val favoritesRepository: FavoritesRepository): ViewModel() {
    private val _allRoutes = MutableStateFlow<List<RouteEntity>>(emptyList())
    private val _query = MutableStateFlow("")
    val query: StateFlow<String> = _query.asStateFlow()
    private val _activeLine = MutableStateFlow<String?>(null)
    val activeLine: StateFlow<String?> = _activeLine.asStateFlow()
    private val _msg = MutableStateFlow<String?>(null)
    val msg: StateFlow<String?> = _msg.asStateFlow()
    val favorites: StateFlow<Set<String>> = favoritesRepository.favorites.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptySet())

    private val _routes = MutableStateFlow<List<RouteEntity>>(emptyList())
    val routes: StateFlow<List<RouteEntity>> = _routes.asStateFlow()

    init { viewModelScope.launch {
        try {
            val r = dao.allRoutes().sortedWith(compareBy({ it.source }, { it.shortName?.filter { c -> c.isDigit() }?.toIntOrNull() ?: Int.MAX_VALUE }, { it.shortName ?: "" }))
            _allRoutes.value = r
            _msg.value = if (r.isEmpty()) "Geen routes gevonden. Sync eerst GTFS static in Instellingen." else null
            recompute()
        } catch (e: Exception) { _msg.value = e.message }
    }
        viewModelScope.launch { favorites.collect { recompute() } }
        viewModelScope.launch { _query.collect { recompute() } }
        viewModelScope.launch { _activeLine.collect { recompute() } }
    }

    fun setQuery(q: String) { _query.value = q }
    fun setActiveLine(line: String?) { _activeLine.value = line?.takeIf { it.isNotBlank() } }

    private fun favKey(r: RouteEntity) = "route:${r.source}:${r.routeId}:${r.shortName ?: ""}"

    private fun recompute() {
        val q = _query.value.trim().lowercase()
        val active = _activeLine.value?.trim()?.lowercase()
        val favs = favorites.value
        val filtered = _allRoutes.value.filter { r ->
            q.isBlank() || (r.shortName ?: "").lowercase().contains(q) || (r.longName ?: "").lowercase().contains(q) || r.routeId.lowercase().contains(q)
        }
        _routes.value = filtered.sortedWith(compareBy<RouteEntity> { r ->
            val sn = (r.shortName ?: "").lowercase()
            val isActive = active != null && (sn == active || sn.contains(active))
            val isSearched = q.isNotBlank() && (sn.contains(q) || (r.longName ?: "").lowercase().contains(q))
            when {
                isActive -> 0
                isSearched -> 1
                favKey(r) in favs -> 2
                else -> 3
            }
        }.thenBy { it.source }.thenBy { it.shortName?.filter { c -> c.isDigit() }?.toIntOrNull() ?: Int.MAX_VALUE }.thenBy { it.shortName ?: "" })
    }

    fun toggleFavorite(route: RouteEntity) { viewModelScope.launch { favoritesRepository.toggle(favKey(route)); recompute() } }
}
