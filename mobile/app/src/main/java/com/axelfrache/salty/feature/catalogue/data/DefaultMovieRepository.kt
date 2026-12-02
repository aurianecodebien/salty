package com.axelfrache.salty.feature.catalogue.data

import com.axelfrache.salty.core.model.Movie
import com.axelfrache.salty.feature.catalogue.data.local.CachedMovieEntity
import com.axelfrache.salty.feature.catalogue.data.local.CatalogueDao
import com.axelfrache.salty.feature.catalogue.data.remote.CatalogueApi
import com.axelfrache.salty.feature.catalogue.data.remote.MovieDto
import com.axelfrache.salty.feature.catalogue.domain.MovieList
import com.axelfrache.salty.feature.catalogue.domain.MovieRepository
import java.time.Instant
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/** Room is the source of truth: the UI only reads the cache, [refresh] fills it from the API. */
class DefaultMovieRepository @Inject constructor(
    private val api: CatalogueApi,
    private val dao: CatalogueDao,
) : MovieRepository {

    override fun observe(list: MovieList): Flow<List<Movie>> =
        dao.observe(list.key).map { movies -> movies.map { it.toMovie() } }

    override suspend fun refresh(list: MovieList, language: String) {
        val page = when (list) {
            MovieList.Trending -> api.trending(language)
            MovieList.Popular -> api.popular(language)
        }
        val now = Instant.now()
        dao.replaceList(
            list.key,
            page.results.mapIndexed { position, dto -> dto.toEntity(list, position, now) },
        )
    }
}

private fun MovieDto.toEntity(list: MovieList, position: Int, cachedAt: Instant) = CachedMovieEntity(
    list = list.key,
    position = position,
    movieId = id,
    title = title,
    overview = overview,
    releaseDate = releaseDate,
    posterUrl = posterUrl,
    backdropUrl = backdropUrl,
    voteAverage = voteAverage,
    voteCount = voteCount,
    cachedAt = cachedAt,
)

private fun CachedMovieEntity.toMovie() = Movie(
    id = movieId,
    title = title,
    overview = overview,
    releaseDate = releaseDate,
    posterUrl = posterUrl,
    backdropUrl = backdropUrl,
    voteAverage = voteAverage,
    voteCount = voteCount,
)
