package com.axelfrache.salty.core.model

/** A movie as shown in lists; shared so other features (journal, cinematch) can reuse it. */
data class Movie(
    val id: Int,
    val title: String,
    val overview: String,
    /** ISO date (yyyy-MM-dd), empty when unknown. */
    val releaseDate: String,
    val posterUrl: String?,
    val backdropUrl: String?,
    val voteAverage: Double,
    val voteCount: Int,
)
