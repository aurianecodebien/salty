package com.axelfrache.salty.feature.catalogue.data.local

import androidx.room.ColumnInfo
import androidx.room.Entity
import java.time.Instant

/** One movie of a cached list (trending, popular); a movie in both lists is stored twice. */
@Entity(
    tableName = "catalogue_movies",
    primaryKeys = ["list", "movie_id"],
)
data class CachedMovieEntity(
    /** [com.axelfrache.salty.feature.catalogue.domain.MovieList.key] */
    val list: String,
    /** Rank in the list, as returned by the API. */
    val position: Int,
    @ColumnInfo(name = "movie_id")
    val movieId: Int,
    val title: String,
    val overview: String,
    @ColumnInfo(name = "release_date")
    val releaseDate: String,
    @ColumnInfo(name = "poster_url")
    val posterUrl: String?,
    @ColumnInfo(name = "backdrop_url")
    val backdropUrl: String?,
    @ColumnInfo(name = "vote_average")
    val voteAverage: Double,
    @ColumnInfo(name = "vote_count")
    val voteCount: Int,
    @ColumnInfo(name = "cached_at")
    val cachedAt: Instant,
)
