package com.axelfrache.salty.core.network

import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import org.koin.dsl.module
import retrofit2.Retrofit

/**
 * Shared network client. A feature declares its API in its own module:
 *
 * ```
 * single { get<Retrofit>().create(CatalogueApi::class.java) }
 * ```
 */
fun networkModule(baseUrl: String, debug: Boolean) = module {
    single<Json> { buildJson() }
    single<OkHttpClient> { buildOkHttpClient(debug) }
    single<Retrofit> { buildRetrofit(baseUrl, get(), get()) }
}
