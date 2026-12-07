package com.scrollwise.app.blocking

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.scrollwise.app.settings.ScrollwisePreferences
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class BlockReelsOverlayActivity : ComponentActivity() {
    @Inject lateinit var prefs: ScrollwisePreferences

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme {
                val pausedUntil = remember { mutableLongStateOf(prefs.pauseUntilMs) }
                Column(
                    modifier = Modifier.fillMaxSize().padding(32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Text("Today's short-form limit is complete", style = MaterialTheme.typography.headlineMedium)
                    Spacer(Modifier.height(12.dp))
                    Text("Your current Reel can finish. The next Reel is blocked so the rest of the app stays usable.")
                    Spacer(Modifier.height(24.dp))
                    Button(onClick = {
                        val home = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        startActivity(home)
                        finish()
                    }) { Text("Exit Reels") }
                    if (!prefs.strictLock) {
                        Spacer(Modifier.height(12.dp))
                        OutlinedButton(onClick = {
                            val until = System.currentTimeMillis() + 10 * 60_000L
                            prefs.pauseUntilMs = until
                            pausedUntil.longValue = until
                            finish()
                        }) { Text("Pause limit for 10 minutes") }
                    }
                    if (pausedUntil.longValue > System.currentTimeMillis()) {
                        Spacer(Modifier.height(12.dp))
                        Text("Limit pause active")
                    }
                }
            }
        }
    }

    companion object { const val EXTRA_PACKAGE = "package_name" }
}
