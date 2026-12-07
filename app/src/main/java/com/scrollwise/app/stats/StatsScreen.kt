package com.scrollwise.app.stats

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle

@Composable
fun StatsScreen(modifier: Modifier=Modifier, vm: StatsViewModel= hiltViewModel()) {
    val hourly by vm.hourly.collectAsStateWithLifecycle()
    val total by vm.count.collectAsStateWithLifecycle()
    val grouped = hourly.groupBy { it.hour }.mapValues { it.value.sumOf { r -> r.reelCount } }
    val max = (grouped.values.maxOrNull() ?: 1).coerceAtLeast(1)
    Column(modifier.fillMaxSize().padding(20.dp), verticalArrangement=Arrangement.spacedBy(18.dp)) {
        Text("Today analytics", style=MaterialTheme.typography.headlineMedium)
        Text("$total short videos", style=MaterialTheme.typography.titleLarge)
        Text("Hourly activity")
        Row(Modifier.fillMaxWidth().height(180.dp), horizontalArrangement=Arrangement.SpaceEvenly, verticalAlignment=Alignment.Bottom) {
            for (h in 0..23 step 3) {
                val n=(h until (h+3).coerceAtMost(24)).sumOf { grouped[it] ?: 0 }
                val height=(150f*(n.toFloat()/max.coerceAtLeast(n).coerceAtLeast(1))).coerceAtLeast(if(n>0) 8f else 2f)
                Column(horizontalAlignment=Alignment.CenterHorizontally) {
                    Box(Modifier.width(12.dp).height(height.dp).background(MaterialTheme.colorScheme.primary))
                    Text(h.toString(), style=MaterialTheme.typography.labelSmall)
                }
            }
        }
        Text("Counts and view duration stay on-device unless you later opt into sync.", style=MaterialTheme.typography.bodySmall)
    }
}
