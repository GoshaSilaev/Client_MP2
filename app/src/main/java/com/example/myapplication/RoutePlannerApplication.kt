package com.example.myapplication

import android.app.Application
import com.example.myapplication.core.di.AppContainer

class RoutePlannerApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        AppContainer.init(this)
    }
}
