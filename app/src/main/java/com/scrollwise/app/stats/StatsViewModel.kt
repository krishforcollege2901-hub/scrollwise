package com.scrollwise.app.stats

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.scrollwise.app.core.database.HourlyAppStats
import com.scrollwise.app.counter.repository.ReelRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

@HiltViewModel
class StatsViewModel @Inject constructor(repository: ReelRepository): ViewModel() {
    val hourly: StateFlow<List<HourlyAppStats>> = repository.observeTodayHourly()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val count = repository.observeTodayCount()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000),0)
}
