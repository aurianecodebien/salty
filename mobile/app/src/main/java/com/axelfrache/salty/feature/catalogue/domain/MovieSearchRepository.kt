package com.axelfrache.salty.feature.catalogue.domain

import com.axelfrache.salty.core.model.Movie

data class MovieFilter(
    val query: String = "",
    val genreId: Int? = null,
    val year: Int? = null,
    /** Minimum average rating, 0 to 10. */
    val minRating: Double? = null,
) {
    /** No text and no filter: nothing to search, the catalogue lists are shown instead. */
    val isEmpty: Boolean
        get() = query.isBlank() && genreId == null && year == null && minRating == null
}

data class Genre(val id: Int, val name: String)

data class SearchPage(
    val movies: List<Movie>,
    val page: Int,
    val totalPages: Int,
) {
    val hasMore: Boolean get() = page < totalPages
}

/** Search needs the network: results are not cached locally. */
interface MovieSearchRepository {

    /** Throws on network or HTTP failure. */
    suspend fun search(filter: MovieFilter, language: String, page: Int = 1): SearchPage

    /** Genre names in [language]; kept in memory once loaded. Throws on failure. */
    suspend fun genres(language: String): List<Genre>
}
