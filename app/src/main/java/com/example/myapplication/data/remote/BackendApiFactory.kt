package com.example.myapplication.data.remote

import com.example.myapplication.BuildConfig
import com.example.myapplication.data.auth.AuthSessionStore
import com.example.myapplication.data.remote.api.AuthApi
import com.example.myapplication.data.remote.api.ForecastApi
import com.example.myapplication.data.remote.api.RouteApi
import com.example.myapplication.data.remote.api.SyncApi
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.util.concurrent.TimeUnit

class BackendApiFactory(
    private val sessionStore: AuthSessionStore,
    private val baseUrl: String = BuildConfig.BACKEND_BASE_URL
) {
    private val retrofit: Retrofit by lazy {
        Retrofit.Builder()
            .baseUrl(normalizeBaseUrl(baseUrl))
            .client(createHttpClient())
            .addConverterFactory(GsonConverterFactory.create())
            .build()
    }

    val authApi: AuthApi by lazy { retrofit.create(AuthApi::class.java) }
    val routeApi: RouteApi by lazy { retrofit.create(RouteApi::class.java) }
    val forecastApi: ForecastApi by lazy { retrofit.create(ForecastApi::class.java) }
    val syncApi: SyncApi by lazy { retrofit.create(SyncApi::class.java) }

    private fun createHttpClient(): OkHttpClient {
        val builder = OkHttpClient.Builder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .writeTimeout(15, TimeUnit.SECONDS)
            .addInterceptor { chain ->
                val token = sessionStore.getToken()
                val request = if (token.isNullOrBlank()) {
                    chain.request()
                } else {
                    chain.request().newBuilder()
                        .header("Authorization", "Bearer $token")
                        .build()
                }
                chain.proceed(request)
            }

        if (BuildConfig.DEBUG) {
            builder.addInterceptor(
                HttpLoggingInterceptor().apply {
                    level = HttpLoggingInterceptor.Level.BASIC
                }
            )
        }

        return builder.build()
    }

    private fun normalizeBaseUrl(raw: String): String {
        return if (raw.endsWith("/")) raw else "$raw/"
    }
}
