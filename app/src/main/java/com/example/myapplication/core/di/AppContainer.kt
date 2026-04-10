package com.example.myapplication.core.di

import com.example.myapplication.data.auth.AuthRepository
import com.example.myapplication.data.auth.FakeAuthRepository
import com.example.myapplication.data.routes.FakeRoutesRepository
import com.example.myapplication.data.routes.RoutesRepository

object AppContainer {
    val authRepository: AuthRepository by lazy { FakeAuthRepository() }
    val routesRepository: RoutesRepository by lazy { FakeRoutesRepository() }
}
