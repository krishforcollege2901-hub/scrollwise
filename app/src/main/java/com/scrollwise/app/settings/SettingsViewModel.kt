package com.scrollwise.app.settings

import androidx.lifecycle.ViewModel
import com.scrollwise.app.core.model.SupportedApps
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import javax.inject.Inject

@HiltViewModel
class SettingsViewModel @Inject constructor(private val prefs: ScrollwisePreferences): ViewModel() {
    private val _limit = MutableStateFlow(prefs.dailyLimit)
    val limit: StateFlow<Int> = _limit
    private val _enabled = MutableStateFlow(prefs.dailyLimitEnabled)
    val enabled: StateFlow<Boolean> = _enabled
    private val _overlay = MutableStateFlow(prefs.overlayEnabled)
    val overlay: StateFlow<Boolean> = _overlay
    private val _fallback = MutableStateFlow(prefs.fallbackEnabled)
    val fallback: StateFlow<Boolean> = _fallback
    private val _strict = MutableStateFlow(prefs.strictLock)
    val strict: StateFlow<Boolean> = _strict
    private val _apps = MutableStateFlow(mapOf(
        SupportedApps.INSTAGRAM to prefs.isAppEnabled(SupportedApps.INSTAGRAM),
        SupportedApps.YOUTUBE to prefs.isAppEnabled(SupportedApps.YOUTUBE),
        SupportedApps.FACEBOOK to prefs.isAppEnabled(SupportedApps.FACEBOOK),
        SupportedApps.SNAPCHAT to prefs.isAppEnabled(SupportedApps.SNAPCHAT),
        SupportedApps.TIKTOK.first() to prefs.isAppEnabled(SupportedApps.TIKTOK.first())
    ))
    val apps: StateFlow<Map<String, Boolean>> = _apps

    fun setLimit(v:Int){ _limit.value=v; prefs.dailyLimit=v }
    fun setEnabled(v:Boolean){ _enabled.value=v; prefs.dailyLimitEnabled=v }
    fun setOverlay(v:Boolean){ _overlay.value=v; prefs.overlayEnabled=v }
    fun setFallback(v:Boolean){ _fallback.value=v; prefs.fallbackEnabled=v }
    fun setStrict(v:Boolean){ _strict.value=v; prefs.strictLock=v }
    fun setApp(packageName:String, enabled:Boolean){
        prefs.setAppEnabled(packageName, enabled)
        _apps.value = _apps.value.toMutableMap().apply { put(packageName, enabled) }
    }
}
