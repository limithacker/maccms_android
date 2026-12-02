package com.biubiu.vodcms.data.repo

import com.biubiu.vodcms.data.model.Settings
import com.biubiu.vodcms.data.store.AppStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn

class SettingsRepo(
    private val store: AppStore,
    scope: CoroutineScope,
) {
    val state: StateFlow<Settings> = store.settings
        .stateIn(scope, SharingStarted.Eagerly, Settings())

    suspend fun update(transform: (Settings) -> Settings) = store.editSettings(transform)

    suspend fun setCoverRatio(value: String) = update { it.copy(coverRatio = value) }
    suspend fun setSpeed(value: Float) = update { it.copy(speed = value) }
    suspend fun setFullscreen(value: String) = update { it.copy(fullscreen = value) }
    suspend fun setKidMode(value: Boolean) = update { it.copy(kidMode = value) }
    suspend fun setWifiOnly(value: Boolean) = update { it.copy(wifiOnly = value) }
}
