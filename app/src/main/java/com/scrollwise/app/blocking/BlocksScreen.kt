package com.scrollwise.app.blocking

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.scrollwise.app.settings.SettingsViewModel

@Composable
fun BlocksScreen(modifier:Modifier=Modifier,vm:SettingsViewModel= hiltViewModel()){
    val enabled by vm.enabled.collectAsStateWithLifecycle(); val limit by vm.limit.collectAsStateWithLifecycle(); val strict by vm.strict.collectAsStateWithLifecycle()
    Column(modifier.fillMaxSize().padding(20.dp),verticalArrangement=Arrangement.spacedBy(16.dp)){
        Text("Blocks",style=MaterialTheme.typography.headlineMedium)
        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween,verticalAlignment=Alignment.CenterVertically){Text("Daily Reel limit");Switch(enabled,onCheckedChange=vm::setEnabled)}
        Text("Allow $limit counted reels, then block the next new Reel/Short.")
        Slider(value=limit.toFloat(),onValueChange={vm.setLimit(it.toInt())},valueRange=5f..200f,steps=38)
        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween,verticalAlignment=Alignment.CenterVertically){Text("Strict lock");Switch(strict,onCheckedChange=vm::setStrict)}
        Text("Blocking currently targets Instagram Reels and YouTube Shorts so the rest of each app remains usable.",style=MaterialTheme.typography.bodySmall)
        Button(onClick={ vm.setEnabled(true) }){Text("Enable today's limit")}
    }
}
