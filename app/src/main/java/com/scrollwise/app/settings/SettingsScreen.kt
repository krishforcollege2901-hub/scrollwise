package com.scrollwise.app.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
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
import com.scrollwise.app.core.model.SupportedApps

@Composable
fun SettingsScreen(
    modifier: Modifier=Modifier,
    onAccessibility:()->Unit,
    onOverlay:()->Unit,
    onUsage:()->Unit,
    vm: SettingsViewModel= hiltViewModel()
){
    val limit by vm.limit.collectAsStateWithLifecycle(); val enabled by vm.enabled.collectAsStateWithLifecycle()
    val overlay by vm.overlay.collectAsStateWithLifecycle(); val fallback by vm.fallback.collectAsStateWithLifecycle(); val strict by vm.strict.collectAsStateWithLifecycle(); val apps by vm.apps.collectAsStateWithLifecycle()
    Column(modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp), verticalArrangement=Arrangement.spacedBy(16.dp)) {
        Text("Settings", style=MaterialTheme.typography.headlineMedium)
        ToggleRow("Daily limit",enabled,vm::setEnabled)
        Text("$limit reels/day")
        Slider(value=limit.toFloat(),onValueChange={vm.setLimit(it.toInt())},valueRange=5f..200f,steps=38)
        ToggleRow("Floating brain counter",overlay,vm::setOverlay)
        ToggleRow("Usage/audio fallback",fallback,vm::setFallback)
        ToggleRow("Strict lock (no pause button)",strict,vm::setStrict)
        Text("Count in", style=MaterialTheme.typography.titleMedium)
        ToggleRow("Instagram Reels", apps[SupportedApps.INSTAGRAM] != false) { vm.setApp(SupportedApps.INSTAGRAM, it) }
        ToggleRow("YouTube Shorts", apps[SupportedApps.YOUTUBE] != false) { vm.setApp(SupportedApps.YOUTUBE, it) }
        ToggleRow("Facebook Reels", apps[SupportedApps.FACEBOOK] != false) { vm.setApp(SupportedApps.FACEBOOK, it) }
        ToggleRow("Snapchat Spotlight", apps[SupportedApps.SNAPCHAT] != false) { vm.setApp(SupportedApps.SNAPCHAT, it) }
        ToggleRow("TikTok (experimental)", apps[SupportedApps.TIKTOK.first()] != false) { vm.setApp(SupportedApps.TIKTOK.first(), it) }
        Button(onClick=onAccessibility){Text("Accessibility permission")}
        Button(onClick=onOverlay){Text("Overlay permission")}
        Button(onClick=onUsage){Text("Usage access")}
        Text("Privacy: detector identities are hashed. Raw captions/usernames are not stored.",style=MaterialTheme.typography.bodySmall)
    }
}

@Composable private fun ToggleRow(label:String,checked:Boolean,on:(Boolean)->Unit){
    Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.SpaceBetween){ Text(label); Switch(checked,onCheckedChange=on) }
}
