package com.axelfrache.salty.feature.catalogue.data

import com.axelfrache.salty.core.database.SaltyDatabase
import com.axelfrache.salty.feature.catalogue.data.local.CatalogueDao
import com.axelfrache.salty.feature.catalogue.data.remote.CatalogueApi
import com.axelfrache.salty.feature.catalogue.domain.MovieRepository
import com.axelfrache.salty.feature.catalogue.domain.MovieSearchRepository
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton
import retrofit2.Retrofit

@Module
@InstallIn(SingletonComponent::class)
abstract class CatalogueModule {

    @Binds
    abstract fun movieRepository(impl: DefaultMovieRepository): MovieRepository

    @Binds
    abstract fun movieSearchRepository(impl: DefaultMovieSearchRepository): MovieSearchRepository

    companion object {
        @Provides
        @Singleton
        fun catalogueApi(retrofit: Retrofit): CatalogueApi = retrofit.create(CatalogueApi::class.java)

        @Provides
        fun catalogueDao(database: SaltyDatabase): CatalogueDao = database.catalogueDao()
    }
}
