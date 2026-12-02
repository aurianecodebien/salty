package com.axelfrache.salty.feature.catalogue.data.remote

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import retrofit2.http.GET
import retrofit2.http.Query

interface CatalogueApi {

    @GET("v1/movies/trending")
    suspend fun trending(
        @Query("language") language: String,
        @Query("window") window: String = "week",
        @Query("page") page: Int = 1,
    ): MoviePageDto

    @GET("v1/movies/popular")
    suspend fun popular(
        @Query("language") language: String,
        @Query("page") page: Int = 1,
    ): MoviePageDto

    /** Text search when [query] is set, otherwise discovery by filters only. Null params are omitted. */
    @GET("v1/movies")
    suspend fun search(
        @Query("language") language: String,
        @Query("query") query: String?,
        @Query("genre") genreId: Int?,
        @Query("year") year: Int?,
        @Query("min_rating") minRating: Double?,
        @Query("page") page: Int,
    ): MoviePageDto

    @GET("v1/genres")
    suspend fun genres(@Query("language") language: String): GenresDto
}

@Serializable
data class GenresDto(val genres: List<GenreDto>)

@Serializable
data class GenreDto(val id: Int, val name: String)

@Serializable
data class MoviePageDto(
    val page: Int,
    @SerialName("total_pages") val totalPages: Int,
    val results: List<MovieDto>,
)

@Serializable
data class MovieDto(
    val id: Int,
    val title: String,
    val overview: String = "",
    @SerialName("release_date") val releaseDate: String = "",
    @SerialName("poster_url") val posterUrl: String? = null,
    @SerialName("backdrop_url") val backdropUrl: String? = null,
    @SerialName("vote_average") val voteAverage: Double = 0.0,
    @SerialName("vote_count") val voteCount: Int = 0,
)
