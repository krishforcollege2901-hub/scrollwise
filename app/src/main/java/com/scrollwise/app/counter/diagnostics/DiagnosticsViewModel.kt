package com.scrollwise.app.counter.diagnostics

import androidx.lifecycle.ViewModel
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.StateFlow
import javax.inject.Inject

@HiltViewModel
class DiagnosticsViewModel @Inject constructor(
    private val repository: DiagnosticsRepository
) : ViewModel() {
    val entries: StateFlow<List<DiagnosticEntry>> = repository.entries
    val detectorStatus: StateFlow<Map<String, DetectorStatus>> = repository.detectorStatus
    val serviceConnected: StateFlow<Boolean> = repository.serviceConnected
    val health: StateFlow<HealthSnapshot> = repository.health

    fun exportText(): String = repository.exportText()
    fun clear() = repository.clear()
}
