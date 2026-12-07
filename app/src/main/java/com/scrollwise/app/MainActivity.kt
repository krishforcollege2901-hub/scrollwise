package com.scrollwise.app

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.scrollwise.app.blocking.BlocksScreen
import com.scrollwise.app.counter.diagnostics.DiagnosticsScreen
import com.scrollwise.app.friends.FriendsScreen
import com.scrollwise.app.home.HomeScreen
import com.scrollwise.app.onboarding.OnboardingScreen
import com.scrollwise.app.settings.ScrollwisePreferences
import com.scrollwise.app.settings.SettingsScreen
import com.scrollwise.app.stats.StatsScreen
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    @Inject lateinit var prefs: ScrollwisePreferences

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme {
                var setupDone by rememberSaveable { mutableStateOf(prefs.onboardingComplete) }
                if (!setupDone) {
                    OnboardingScreen(
                        onAccessibility = ::openAccessibilitySettings,
                        onOverlay = ::openOverlaySettings,
                        onUsage = ::openUsageSettings,
                        onNotifications = ::requestNotifications,
                        onFinish = { prefs.onboardingComplete = true; setupDone = true }
                    )
                } else {
                    var tab by rememberSaveable { mutableStateOf(0) }
                    val labels = listOf("Today","Stats","Blocks","Friends","Settings","Diagnostics")
                    Scaffold(bottomBar = {
                        NavigationBar {
                            labels.forEachIndexed { index, label ->
                                NavigationBarItem(selected = tab == index, onClick = { tab = index }, icon = {}, label = { Text(label) })
                            }
                        }
                    }) { padding ->
                        val modifier = Modifier.padding(padding)
                        when(tab) {
                            0 -> HomeScreen(modifier)
                            1 -> StatsScreen(modifier)
                            2 -> BlocksScreen(modifier)
                            3 -> FriendsScreen(modifier)
                            4 -> SettingsScreen(modifier, ::openAccessibilitySettings, ::openOverlaySettings, ::openUsageSettings)
                            else -> DiagnosticsScreen(modifier)
                        }
                    }
                }
            }
        }
    }

    private fun openAccessibilitySettings() = startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
    private fun openUsageSettings() = startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))
    private fun openOverlaySettings() = startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
    private fun requestNotifications() {
        if (Build.VERSION.SDK_INT >= 33) requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 900)
    }
}
