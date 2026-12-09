package com.axelfrache.salty.core.auth

import com.axelfrache.salty.core.model.AuthUser
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.POST

/** Local-mode authentication of the Salty API (see api/README.md, "Authentication"). */
interface AuthApi {
    @POST("v1/auth/register")
    suspend fun register(@Body credentials: Credentials): SessionDto

    @POST("v1/auth/login")
    suspend fun login(@Body credentials: Credentials): SessionDto

    /** Needs the token; [AuthInterceptor] adds it. */
    @GET("v1/me")
    suspend fun me(): AuthUser
}

/** The API refuses any other field in this body. */
@Serializable
data class Credentials(val email: String, val password: String)

@Serializable
data class SessionDto(
    val token: String,
    /** RFC 3339, UTC. */
    @SerialName("expires_at") val expiresAt: String,
    val user: AuthUser,
)
