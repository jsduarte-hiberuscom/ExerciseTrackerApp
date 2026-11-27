package com.exercisetracker.app.data.remote

import kotlinx.serialization.json.Json
import okhttp3.ConnectionSpec
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory
import java.util.concurrent.TimeUnit

internal val FreeExerciseDbJson: Json = Json {
    ignoreUnknownKeys = true
    isLenient = true
    coerceInputValues = true
    explicitNulls = false
}

object FreeExerciseDbApiFactory {

    const val BASE_URL = "https://raw.githubusercontent.com/"

    /** @param enableLogging only for debug builds. Only headers are logged, never bodies. */
    fun create(enableLogging: Boolean, baseUrl: String = BASE_URL): FreeExerciseDbApi =
        create(baseUrl, buildClient(enableLogging))

    internal fun buildClient(
        enableLogging: Boolean,
        // MODERN_TLS only: cleartext HTTP is rejected. Tests may override it.
        connectionSpecs: List<ConnectionSpec> = listOf(ConnectionSpec.MODERN_TLS),
    ): OkHttpClient {
        // The catalog is ~1 MB, so the timeouts are more generous than for small JSON calls.
        val builder = OkHttpClient.Builder()
            .connectionSpecs(connectionSpecs)
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .writeTimeout(15, TimeUnit.SECONDS)
            .callTimeout(30, TimeUnit.SECONDS)
        if (enableLogging) {
            builder.addInterceptor(HttpLoggingInterceptor().apply { level = HttpLoggingInterceptor.Level.HEADERS })
        }
        return builder.build()
    }

    internal fun create(baseUrl: String, client: OkHttpClient): FreeExerciseDbApi =
        Retrofit.Builder()
            .baseUrl(baseUrl)
            .client(client)
            .addConverterFactory(FreeExerciseDbJson.asConverterFactory("application/json".toMediaType()))
            .build()
            .create(FreeExerciseDbApi::class.java)
}
