package com.example.myapplication.data.remote

import android.util.Log
import com.example.myapplication.BuildConfig
import com.example.myapplication.data.auth.AuthSessionStore
import com.example.myapplication.data.remote.api.AuthApi
import com.example.myapplication.data.remote.api.ForecastApi
import com.example.myapplication.data.remote.api.RouteApi
import com.example.myapplication.data.remote.api.SyncApi
import java.io.IOException
import java.net.ConnectException
import java.net.NoRouteToHostException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.util.concurrent.TimeUnit
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.Response
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory

class BackendApiFactory(
    private val sessionStore: AuthSessionStore,
    private val baseUrl: String = BuildConfig.BACKEND_BASE_URL,
    private val fallbackBaseUrls: String = BuildConfig.BACKEND_FALLBACK_BASE_URLS
) {
    private val baseUrls: List<HttpUrl> by lazy {
        backendBaseUrlCandidates(
            primaryBaseUrl = baseUrl,
            fallbackBaseUrls = fallbackBaseUrls
        ).map { url -> url.toHttpUrl() }
    }

    private val retrofit: Retrofit by lazy {
        Retrofit.Builder()
            .baseUrl(baseUrls.first())
            .client(createHttpClient())
            .addConverterFactory(GsonConverterFactory.create())
            .build()
    }

    val authApi: AuthApi by lazy { retrofit.create(AuthApi::class.java) }
    val routeApi: RouteApi by lazy { retrofit.create(RouteApi::class.java) }
    val forecastApi: ForecastApi by lazy { retrofit.create(ForecastApi::class.java) }
    val syncApi: SyncApi by lazy { retrofit.create(SyncApi::class.java) }

    private fun createHttpClient(): OkHttpClient {
        val hasFallbackBaseUrls = baseUrls.size > 1
        val builder = OkHttpClient.Builder()
            .connectTimeout(if (hasFallbackBaseUrls) 3 else 10, TimeUnit.SECONDS)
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

        if (hasFallbackBaseUrls) {
            builder.retryOnConnectionFailure(false)
            builder.addInterceptor(BackendBaseUrlFallbackInterceptor(baseUrls))
        }

        return builder
            .addNetworkDiagnostics()
            .build()
    }
}

internal fun backendBaseUrlCandidates(
    primaryBaseUrl: String,
    fallbackBaseUrls: String
): List<String> {
    val candidates = buildList {
        add(primaryBaseUrl)
        fallbackBaseUrls.split(',')
            .map { url -> url.trim() }
            .filter { url -> url.isNotEmpty() }
            .forEach(::add)
    }
    return candidates
        .map(::normalizeBaseUrl)
        .filter { url -> url.toHttpUrlOrNull() != null }
        .distinct()
        .ifEmpty { listOf(normalizeBaseUrl(primaryBaseUrl)) }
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
    val normalized = raw.trim()
    return if (normalized.endsWith("/")) normalized else "$normalized/"
}

private class BackendBaseUrlFallbackInterceptor(
    baseUrls: List<HttpUrl>
) : Interceptor {
    private val baseUrls: List<HttpUrl> = baseUrls.distinct()
    private val originalBaseUrl: HttpUrl = this.baseUrls.first()

    @Volatile
    private var preferredBaseUrl: HttpUrl = this.baseUrls.first()

    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request()
        val orderedBaseUrls = orderedBaseUrls()
        var firstFailure: IOException? = null

        orderedBaseUrls.forEach { candidateBaseUrl ->
            val candidateRequest = request.newBuilder()
                .url(request.url.rewriteFromBase(originalBaseUrl, candidateBaseUrl))
                .build()
            try {
                val response = chain.proceed(candidateRequest)
                preferredBaseUrl = candidateBaseUrl
                return response
            } catch (error: IOException) {
                if (!error.isRetryableConnectionFailure(candidateRequest.method)) throw error
                if (firstFailure == null) firstFailure = error
            }
        }

        throw firstFailure ?: IOException("Backend base URL candidates are unavailable")
    }

    private fun orderedBaseUrls(): List<HttpUrl> {
        val preferred = preferredBaseUrl
        return buildList {
            add(preferred)
            baseUrls.filterTo(this) { baseUrl -> baseUrl != preferred }
        }
    }
}

private fun HttpUrl.rewriteFromBase(
    fromBaseUrl: HttpUrl,
    toBaseUrl: HttpUrl
): HttpUrl {
    val requestUrl = toString()
    val fromBase = fromBaseUrl.toString()
    val relativeUrl = if (requestUrl.startsWith(fromBase)) {
        requestUrl.removePrefix(fromBase)
    } else {
        encodedPath.trimStart('/') + encodedQuery?.let { query -> "?$query" }.orEmpty()
    }
    return toBaseUrl.resolve(relativeUrl)
        ?: newBuilder()
            .scheme(toBaseUrl.scheme)
            .host(toBaseUrl.host)
            .port(toBaseUrl.port)
            .build()
}

private fun IOException.isRetryableConnectionFailure(method: String): Boolean {
    return this is ConnectException ||
        this is NoRouteToHostException ||
        this is UnknownHostException ||
        (this is SocketTimeoutException && method.isSafeRetryMethod())
}

private fun String.isSafeRetryMethod(): Boolean {
    return equals("GET", ignoreCase = true) || equals("HEAD", ignoreCase = true)
}

private const val TAG = "BackendApi"
