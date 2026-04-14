package com.example.myapplication

import android.app.Application
import com.example.myapplication.core.di.AppContainer
import com.example.myapplication.core.util.Logger

class RoutePlannerApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        Logger.isDebug = BuildConfig.DEBUG
        AppContainer.init(this)
    }
}
