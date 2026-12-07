package com.scrollwise.app.onboarding

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

@Composable
fun OnboardingScreen(onAccessibility:()->Unit,onOverlay:()->Unit,onUsage:()->Unit,onNotifications:()->Unit,onFinish:()->Unit){
    var step by remember { mutableIntStateOf(0) }
    val pages=listOf(
        "Welcome" to "Scrollwise counts short-form videos, shows a live brain mascot, and can block the next Reel after your limit.",
        "Exact counting" to "Accessibility reads supported apps' UI structure to identify Reels/Shorts. Raw screen text is not stored.",
        "Floating counter" to "Allow display over other apps for the live brain counter.",
        "Fallback" to "Usage Access plus media playback can provide approximate counting if Accessibility stops. Muted playback may be missed.",
        "Notifications" to "Optional health and limit alerts help you notice when counting stops.",
        "Ready" to "Choose a daily limit in Settings. You can change every option later."
    )
    Column(Modifier.fillMaxSize().padding(28.dp),verticalArrangement=Arrangement.Center){
        Text(pages[step].first,style=MaterialTheme.typography.headlineLarge); Text(pages[step].second,modifier=Modifier.padding(vertical=18.dp))
        when(step){1->OutlinedButton(onClick=onAccessibility){Text("Open Accessibility")};2->OutlinedButton(onClick=onOverlay){Text("Allow overlay")};3->OutlinedButton(onClick=onUsage){Text("Open Usage Access")};4->OutlinedButton(onClick=onNotifications){Text("Allow notifications")}}
        Button(onClick={if(step<pages.lastIndex) step++ else onFinish()},modifier=Modifier.padding(top=18.dp)){Text(if(step==pages.lastIndex)"Finish setup" else "Continue")}
    }
}
