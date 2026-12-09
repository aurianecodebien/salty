package com.axelfrache.salty.core.network

import com.axelfrache.salty.BuildConfig
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Qualifier
import javax.inject.Singleton
import kotlinx.serialization.json.Json
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import retrofit2.Retrofit

@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class ApiBaseUrl

/** Kept apart from [NetworkModule] so tests can swap the URL for a local fake server. */
@Module
@InstallIn(SingletonComponent::class)
object ApiBaseUrlModule {
    @Provides
    @ApiBaseUrl
    fun apiBaseUrl(): String = BuildConfig.API_BASE_URL
}

/**
 * Shared network client. A feature exposes its API from its own module:
 *
 * ```
 * @Provides @Singleton
 * fun catalogueApi(retrofit: Retrofit): CatalogueApi = retrofit.create(CatalogueApi::class.java)
 * ```
 */
@Module
@InstallIn(SingletonComponent::class)
object NetworkModule {

    @Provides
    @Singleton
    fun json(): Json = buildJson()

    @Provides
    @Singleton
    fun okHttpClient(interceptors: Set<@JvmSuppressWildcards Interceptor>): OkHttpClient =
        buildOkHttpClient(debug = BuildConfig.DEBUG, interceptors = interceptors)

    @Provides
    @Singleton
    fun retrofit(@ApiBaseUrl baseUrl: String, client: OkHttpClient, json: Json): Retrofit =
        buildRetrofit(baseUrl, client, json)
}
