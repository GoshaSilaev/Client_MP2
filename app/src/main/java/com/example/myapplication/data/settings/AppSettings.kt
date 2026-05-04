package com.example.myapplication.data.settings

import com.example.myapplication.data.mock.MockForecastMode

data class AppSettings(
    val isFirstLaunch: Boolean = true,
    val demoDataEnabled: Boolean = false,
    val useImperialUnits: Boolean = false,
    val mockForecastMode: MockForecastMode = MockForecastMode.AUTO
)
