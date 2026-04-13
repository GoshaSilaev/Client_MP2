package com.example.myapplication.data.settings

import com.example.myapplication.data.mock.MockForecastMode
import kotlinx.coroutines.flow.Flow

interface SettingsRepository {
    val settingsFlow: Flow<AppSettings>

    suspend fun getSettings(): AppSettings
    suspend fun markAppLaunched()
    suspend fun setDemoDataEnabled(enabled: Boolean)
    suspend fun setUseImperialUnits(enabled: Boolean)
    suspend fun setMockForecastMode(mode: MockForecastMode)
}
