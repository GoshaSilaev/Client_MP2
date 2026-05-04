package com.example.myapplication.data.settings

import android.content.Context
import com.example.myapplication.data.mock.MockForecastMode
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.preferencesDataStore
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.io.IOException

private val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "app_settings"
)

class DataStoreSettingsRepository(
    context: Context
) : SettingsRepository {

    private val dataStore = context.applicationContext.settingsDataStore

    override val settingsFlow: Flow<AppSettings> = dataStore.data
        .catch { error ->
            if (error is IOException) emit(androidx.datastore.preferences.core.emptyPreferences())
            else throw error
        }
        .map { preferences ->
            AppSettings(
                isFirstLaunch = preferences[IS_FIRST_LAUNCH] ?: true,
                demoDataEnabled = preferences[IS_DEMO_DATA_ENABLED] ?: false,
                useImperialUnits = preferences[USE_IMPERIAL_UNITS] ?: false,
                mockForecastMode = MockForecastMode.fromStorage(
                    preferences[MOCK_FORECAST_MODE]
                )
            )
        }

    override suspend fun getSettings(): AppSettings = settingsFlow.first()

    override suspend fun markAppLaunched() {
        dataStore.edit { preferences ->
            preferences[IS_FIRST_LAUNCH] = false
        }
    }

    override suspend fun setDemoDataEnabled(enabled: Boolean) {
        dataStore.edit { preferences ->
            preferences[IS_DEMO_DATA_ENABLED] = enabled
        }
    }

    override suspend fun setUseImperialUnits(enabled: Boolean) {
        dataStore.edit { preferences ->
            preferences[USE_IMPERIAL_UNITS] = enabled
        }
    }

    override suspend fun setMockForecastMode(mode: MockForecastMode) {
        dataStore.edit { preferences ->
            preferences[MOCK_FORECAST_MODE] = mode.storageValue
        }
    }

    private companion object {
        val IS_FIRST_LAUNCH = booleanPreferencesKey("is_first_launch")
        val IS_DEMO_DATA_ENABLED = booleanPreferencesKey("is_demo_data_enabled")
        val USE_IMPERIAL_UNITS = booleanPreferencesKey("use_imperial_units")
        val MOCK_FORECAST_MODE = stringPreferencesKey("mock_forecast_mode")
    }
}
