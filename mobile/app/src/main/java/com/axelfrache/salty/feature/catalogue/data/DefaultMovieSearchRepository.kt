package com.axelfrache.salty.feature.catalogue.data

import com.axelfrache.salty.core.model.Movie
import com.axelfrache.salty.feature.catalogue.data.remote.CatalogueApi
import com.axelfrache.salty.feature.catalogue.data.remote.MovieDto
import com.axelfrache.salty.feature.catalogue.domain.Genre
import com.axelfrache.salty.feature.catalogue.domain.MovieFilter
import com.axelfrache.salty.feature.catalogue.domain.MovieSearchRepository
import com.axelfrache.salty.feature.catalogue.domain.SearchPage
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class DefaultMovieSearchRepository @Inject constructor(
    private val api: CatalogueApi,
) : MovieSearchRepository {

    private val genresByLanguage = ConcurrentHashMap<String, List<Genre>>()

    override suspend fun search(filter: MovieFilter, language: String, page: Int): SearchPage {
        val result = api.search(
            language = language,
            query = filter.query.trim().ifEmpty { null },
            genreId = filter.genreId,
            year = filter.year,
            minRating = filter.minRating,
            page = page,
        )
        return SearchPage(
            movies = result.results.map { it.toMovie() },
            page = result.page,
            totalPages = result.totalPages,
        )
    }

    override suspend fun genres(language: String): List<Genre> =
        genresByLanguage[language]
            ?: api.genres(language).genres
                .map { Genre(it.id, it.name) }
                .also { genresByLanguage[language] = it }
}

private fun MovieDto.toMovie() = Movie(
    id = id,
    title = title,
    overview = overview,
    releaseDate = releaseDate,
    posterUrl = posterUrl,
    backdropUrl = backdropUrl,
    voteAverage = voteAverage,
    voteCount = voteCount,
)
