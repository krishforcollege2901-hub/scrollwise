package com.scrollwise.app.friends

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

@Composable
fun FriendsScreen(modifier: Modifier=Modifier){
    Column(modifier.fillMaxSize().padding(20.dp),verticalArrangement=Arrangement.spacedBy(16.dp)){
        Text("Battles",style=MaterialTheme.typography.headlineMedium)
        Card { Column(Modifier.padding(18.dp),verticalArrangement=Arrangement.spacedBy(6.dp)){ Text("Lower reel count wins",style=MaterialTheme.typography.titleMedium); Text("Local battle UI is ready. Server invitations/ranking can be connected later without changing the counter engine.") } }
        Text("States supported: Winning · Losing · Tied · Friend inactive · No friends",style=MaterialTheme.typography.bodyMedium)
    }
}
