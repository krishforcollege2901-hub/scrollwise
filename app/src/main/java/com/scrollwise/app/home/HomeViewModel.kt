package com.scrollwise.app.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.scrollwise.app.core.database.DailyAppStats
import com.scrollwise.app.counter.diagnostics.DiagnosticsRepository
import com.scrollwise.app.counter.repository.ReelRepository
import com.scrollwise.app.settings.ScrollwisePreferences
import com.scrollwise.app.streak.StreakCalculator
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.map
import javax.inject.Inject

@HiltViewModel
class HomeViewModel @Inject constructor(
    repository: ReelRepository,
    diagnostics: DiagnosticsRepository,
    prefs: ScrollwisePreferences
) : ViewModel() {

    val todayCount: StateFlow<Int> = repository.observeTodayCount()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 0)

    val todayByApp: StateFlow<List<DailyAppStats>> = repository.observeTodayByApp()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val serviceConnected: StateFlow<Boolean> = diagnostics.serviceConnected

    val streak: StateFlow<Int> = repository.observeRecentDailyTotals()
        .map { StreakCalculator.current(it, prefs.dailyLimit) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 0)
}
