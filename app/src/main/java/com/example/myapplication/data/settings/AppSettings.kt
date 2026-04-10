package com.example.myapplication.data.settings

data class AppSettings(
    val isFirstLaunch: Boolean = true,
    val demoDataEnabled: Boolean = true,
    val useImperialUnits: Boolean = false
)
