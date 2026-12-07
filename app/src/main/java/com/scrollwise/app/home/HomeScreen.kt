package com.scrollwise.app.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.scrollwise.app.brain.BrainMascot
import com.scrollwise.app.brain.BrainStateMapper

@Composable
fun HomeScreen(modifier:Modifier=Modifier, viewModel:HomeViewModel= hiltViewModel()){
    val count by viewModel.todayCount.collectAsStateWithLifecycle(); val byApp by viewModel.todayByApp.collectAsStateWithLifecycle(); val connected by viewModel.serviceConnected.collectAsStateWithLifecycle(); val streak by viewModel.streak.collectAsStateWithLifecycle()
    val state=BrainStateMapper.fromCount(count); val next=BrainStateMapper.nextBoundary(count)
    Column(modifier.fillMaxSize().padding(20.dp),verticalArrangement=Arrangement.spacedBy(14.dp),horizontalAlignment=Alignment.CenterHorizontally){
        Text("Today",style=MaterialTheme.typography.headlineMedium)
        BrainMascot(state)
        Text(state.name.lowercase().replaceFirstChar{it.titlecase()},style=MaterialTheme.typography.titleMedium)
        Text(count.toString(),style=MaterialTheme.typography.displayLarge); Text("short videos counted")
        if(next!=null){ LinearProgressIndicator(progress={count.toFloat()/next.toFloat()},modifier=Modifier.fillMaxWidth()); Text("${next-count} until the next brain state",style=MaterialTheme.typography.bodySmall) }
        Text("🔥 $streak day within-limit streak", style=MaterialTheme.typography.titleMedium)
        Card(Modifier.fillMaxWidth()){Column(Modifier.padding(16.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
            Text(if(connected)"Exact counting connected" else "Exact counting is not connected",style=MaterialTheme.typography.titleMedium)
            byApp.forEach{row->Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){Text(row.displayName);Text("${row.reelCount} · ${row.viewDurationMs/1000}s")}}
            if(byApp.isEmpty()) Text("No counted reels yet. Open a supported short-form feed to begin.")
        }}
    }
}
