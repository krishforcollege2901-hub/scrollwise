package com.scrollwise.app.counter.diagnostics

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle

private val OkGreen = Color(0xFF2E7D32)
private val ErrorRed = Color(0xFFC62828)

@Composable
private fun StatusBanner(text: String, ok: Boolean) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(if (ok) OkGreen else ErrorRed)
            .padding(8.dp)
    ) {
        Text(text, color = Color.White, style = MaterialTheme.typography.titleSmall)
    }
}

/** Detector tuning screen. Shows hashes and flags only; raw UI text is never displayed or stored. */
@Composable
fun DiagnosticsScreen(
    modifier: Modifier = Modifier,
    viewModel: DiagnosticsViewModel = hiltViewModel()
) {
    val entries by viewModel.entries.collectAsStateWithLifecycle()
    val status by viewModel.detectorStatus.collectAsStateWithLifecycle()
    val connected by viewModel.serviceConnected.collectAsStateWithLifecycle()
    val health by viewModel.health.collectAsStateWithLifecycle()
    val clipboard = LocalClipboardManager.current

    Column(
        modifier = modifier.fillMaxSize().padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        StatusBanner(if (connected) "ACCESSIBILITY CONNECTED" else "ACCESSIBILITY NOT CONNECTED", ok = connected)
        // CURRENT HEALTH reflects only the most recent pass, so a recovered detector turns green again.
        when (health.lastPassOk) {
            true -> StatusBanner("CURRENT HEALTH: OK (last pass succeeded)", ok = true)
            false -> StatusBanner("DETECTOR ERROR: last pass failed", ok = false)
            null -> Text("CURRENT HEALTH: no evaluations yet", style = MaterialTheme.typography.titleSmall)
        }
        // TOTAL FAILURES is cumulative history; it never hides a recovery and is reset only by Clear.
        Text(
            "TOTAL FAILURES: ${health.totalFailures}  (last failure at ${health.lastFailureWallMs ?: "never"})",
            style = MaterialTheme.typography.bodySmall
        )

        status.values.forEach {
            Text(
                "${it.detectorId} v${it.version}  failures=${it.failureCount}  lastOk=${it.lastSuccessWallMs ?: "never"}",
                style = MaterialTheme.typography.bodySmall
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = { clipboard.setText(AnnotatedString(viewModel.exportText())) }) { Text("Copy log") }
            OutlinedButton(onClick = viewModel::clear) { Text("Clear") }
        }
        LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            items(entries) { e ->
                Text(
                    "${e.packageName.substringAfterLast('.')} ${e.detector} v${e.detectorVersion}  " +
                        "short=${e.inShortForm} supp=${e.suppressed} ad=${e.isAd}\n" +
                        "${e.classification}  dwell=${e.dwellMs}ms  counted=${e.counted}  " +
                        "key=${e.keyHash?.take(14) ?: "-"}\n${e.reason}  x${e.repeats}",
                    fontFamily = FontFamily.Monospace,
                    fontSize = 11.sp
                )
            }
        }
    }
}
