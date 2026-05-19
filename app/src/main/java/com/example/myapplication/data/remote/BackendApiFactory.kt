package com.example.myapplication.data.remote

import android.util.Log
import com.example.myapplication.BuildConfig
import com.example.myapplication.data.auth.AuthSessionStore
import com.example.myapplication.data.remote.api.AuthApi
import com.example.myapplication.data.remote.api.ForecastApi
import com.example.myapplication.data.remote.api.RouteApi
import com.example.myapplication.data.remote.api.SyncApi
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.io.IOException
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
            .addNetworkDiagnostics()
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
        return builder.build()
    }

    private fun OkHttpClient.Builder.addNetworkDiagnostics(): OkHttpClient.Builder {
        if (!BuildConfig.DEBUG) return this

        return addInterceptor { chain ->
            val request = chain.request()
            try {
                Log.d(TAG, "--> ${request.method} ${request.url}")
                val response = chain.proceed(request)
                Log.d(TAG, "<-- ${response.code} ${request.method} ${request.url}")
                response
            } catch (error: IOException) {
                Log.w(
                    TAG,
                    "!! ${request.method} ${request.url} failed: ${error.javaClass.simpleName}: ${error.message}",
                    error
                )
                throw error
            }
        }
    }

    private fun normalizeBaseUrl(raw: String): String {
        return if (raw.endsWith("/")) raw else "$raw/"
    }

    private companion object {
        const val TAG = "BackendApi"
    }
}
