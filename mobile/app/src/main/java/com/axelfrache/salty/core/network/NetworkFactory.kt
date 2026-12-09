package com.axelfrache.salty.core.network

import java.util.concurrent.TimeUnit
import kotlinx.serialization.json.Json
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory

/** JSON settings shared by every API call: unknown fields from the API are ignored. */
fun buildJson(): Json = Json {
    ignoreUnknownKeys = true
    explicitNulls = false
}

fun buildOkHttpClient(debug: Boolean, interceptors: Collection<Interceptor> = emptyList()): OkHttpClient =
    OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .writeTimeout(20, TimeUnit.SECONDS)
        .apply {
            interceptors.forEach(::addInterceptor)
            if (debug) {
                // BASIC: method, URL and status only, never headers or bodies.
                addInterceptor(HttpLoggingInterceptor().setLevel(HttpLoggingInterceptor.Level.BASIC))
            }
        }
        .build()

/** [baseUrl] must end with a slash. */
fun buildRetrofit(baseUrl: String, client: OkHttpClient, json: Json): Retrofit =
    Retrofit.Builder()
        .baseUrl(baseUrl)
        .client(client)
        .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
        .build()
