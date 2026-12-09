package com.axelfrache.salty.core.model

import kotlinx.serialization.Serializable

/** The signed-in user, as `GET /v1/me` and the login answers describe them. */
@Serializable
data class AuthUser(
    val id: String,
    val email: String,
)
