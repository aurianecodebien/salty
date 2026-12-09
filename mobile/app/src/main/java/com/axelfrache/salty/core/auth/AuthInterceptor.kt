package com.axelfrache.salty.core.auth

import javax.inject.Inject
import okhttp3.Interceptor
import okhttp3.Response

/**
 * Sends the token with every API call, and signs the user out when the API refuses it
 * (expired or revoked token), so the app goes back to the login screen.
 */
class AuthInterceptor @Inject constructor(
    private val sessionStore: SessionStore,
) : Interceptor {

    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request()
        // Login and sign-up are the calls that create a session: no token to send, none to drop.
        if (request.url.encodedPath.startsWith(AUTH_PATH)) return chain.proceed(request)

        val token = sessionStore.session.value?.token ?: return chain.proceed(request)
        val response = chain.proceed(request.newBuilder().header("Authorization", "Bearer $token").build())

        // Only drop the session this request was made with, not a newer one.
        if (response.code == 401 && sessionStore.session.value?.token == token) {
            sessionStore.clear()
        }
        return response
    }

    private companion object {
        const val AUTH_PATH = "/v1/auth/"
    }
}
