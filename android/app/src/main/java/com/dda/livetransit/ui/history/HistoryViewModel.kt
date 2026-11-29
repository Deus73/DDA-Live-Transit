package com.dda.livetransit.ui.history

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

data class HistoryUiState(
    val points: List<HistoryPoint> = emptyList(),
    val playing: Boolean = false,
    val playbackIndex: Int = 0,
    val speed: Int = 1,
)

@HiltViewModel
class HistoryViewModel @Inject constructor(private val repo: HistoryRepository): ViewModel() {
    private val _uiState = MutableStateFlow(HistoryUiState())
    val uiState: StateFlow<HistoryUiState> = _uiState.asStateFlow()
    private var playJob: Job? = null

    init { load() }

    fun load() { viewModelScope.launch { _uiState.value = _uiState.value.copy(points = repo.recent(300), playbackIndex = 0, playing = false); playJob?.cancel() } }

    fun togglePlay() {
        val s = _uiState.value
        if (s.playing) { playJob?.cancel(); _uiState.value = s.copy(playing = false); return }
        if (s.points.isEmpty()) return
        _uiState.value = s.copy(playing = true)
        playJob = viewModelScope.launch {
            var idx = _uiState.value.playbackIndex
            val pts = _uiState.value.points.asReversed() // oldest first for playback
            while (idx < pts.size - 1) {
                delay((1000L / _uiState.value.speed.coerceAtLeast(1)).coerceAtLeast(50))
                idx++
                _uiState.value = _uiState.value.copy(playbackIndex = idx)
            }
            _uiState.value = _uiState.value.copy(playing = false)
        }
    }

    fun setSpeed(speed: Int) { _uiState.value = _uiState.value.copy(speed = speed.coerceIn(1, 30)) }
    fun step(delta: Int) {
        val s = _uiState.value
        val pts = s.points.asReversed()
        if (pts.isEmpty()) return
        val next = (s.playbackIndex + delta).coerceIn(0, pts.lastIndex)
        _uiState.value = s.copy(playbackIndex = next, playing = false)
        playJob?.cancel()
    }
}
