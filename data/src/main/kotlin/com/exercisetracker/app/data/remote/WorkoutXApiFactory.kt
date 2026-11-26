package com.exercisetracker.app.data.remote

import kotlinx.serialization.json.Json
import okhttp3.ConnectionSpec
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Response
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory
import java.util.concurrent.TimeUnit

const val API_KEY_HEADER = "X-WorkoutX-Key"

internal val WorkoutXJson: Json = Json {
    ignoreUnknownKeys = true
    isLenient = true
    coerceInputValues = true
    explicitNulls = false
}

/** Adds the API key as a header. With a blank key no header is sent (the API answers 401). */
internal class ApiKeyInterceptor(private val apiKey: String) : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val request = if (apiKey.isBlank()) {
            chain.request()
        } else {
            chain.request().newBuilder().header(API_KEY_HEADER, apiKey).build()
        }
        return chain.proceed(request)
    }
}

object WorkoutXApiFactory {

    /**
     * @param enableLogging only for debug builds. The key header is always redacted
     * and bodies are never logged.
     */
    fun create(baseUrl: String, apiKey: String, enableLogging: Boolean): WorkoutXApi =
        create(baseUrl, buildClient(apiKey, enableLogging))

    internal fun buildClient(
        apiKey: String,
        enableLogging: Boolean,
        // MODERN_TLS only: cleartext HTTP is rejected. Tests may override it.
        connectionSpecs: List<ConnectionSpec> = listOf(ConnectionSpec.MODERN_TLS),
    ): OkHttpClient {
        val builder = OkHttpClient.Builder()
            .connectionSpecs(connectionSpecs)
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .writeTimeout(15, TimeUnit.SECONDS)
            .callTimeout(20, TimeUnit.SECONDS)
            .addInterceptor(ApiKeyInterceptor(apiKey))
        if (enableLogging) {
            val logging = HttpLoggingInterceptor().apply {
                level = HttpLoggingInterceptor.Level.HEADERS
                redactHeader(API_KEY_HEADER)
            }
            builder.addInterceptor(logging)
        }
        return builder.build()
    }

    internal fun create(baseUrl: String, client: OkHttpClient): WorkoutXApi =
        Retrofit.Builder()
            .baseUrl(baseUrl)
            .client(client)
            .addConverterFactory(WorkoutXJson.asConverterFactory("application/json".toMediaType()))
            .build()
            .create(WorkoutXApi::class.java)
}
