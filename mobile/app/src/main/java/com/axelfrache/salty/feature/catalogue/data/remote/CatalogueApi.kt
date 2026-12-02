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
}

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
