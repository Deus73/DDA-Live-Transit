package com.dda.livetransit.ui.history

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class HistoryViewModel @Inject constructor(private val repo: HistoryRepository): ViewModel() {
    private val _points = MutableStateFlow<List<HistoryPoint>>(emptyList())
    val points: StateFlow<List<HistoryPoint>> = _points.asStateFlow()
    init { load() }
    fun load() { viewModelScope.launch { _points.value = repo.recent(200) } }
}
