package com.axelfrache.salty.feature.catalogue.domain

import com.axelfrache.salty.core.model.Movie
import kotlinx.coroutines.flow.Flow

enum class MovieList(val key: String) {
    Trending("trending"),
    Popular("popular"),
}

interface MovieRepository {

    /** Cached movies of [list], in API order; emits again after each refresh. Works offline. */
    fun observe(list: MovieList): Flow<List<Movie>>

    /**
     * Fetches the first page of [list] and replaces the cache with it.
     * Throws on network or HTTP failure; the cache is then left untouched.
     *
     * @param language API language tag, e.g. "fr-FR".
     */
    suspend fun refresh(list: MovieList, language: String)
}
