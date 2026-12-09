package com.axelfrache.salty.core.auth

import com.axelfrache.salty.core.model.AuthUser
import kotlinx.coroutines.flow.StateFlow
import kotlinx.serialization.Serializable

@Serializable
data class StoredSession(
    val token: String,
    /** Epoch milliseconds. */
    val expiresAt: Long,
    val user: AuthUser,
) {
    /** Same rule as the web app: a token about to expire is already treated as expired. */
    fun isFresh(now: Long = System.currentTimeMillis()): Boolean = expiresAt - EXPIRY_MARGIN_MS > now
}

private const val EXPIRY_MARGIN_MS = 30_000L

/** Where the login lives between launches. The token is a secret: implementations must protect it. */
interface SessionStore {
    /** Null when nobody is signed in. Emits again when the session is saved, replaced or cleared. */
    val session: StateFlow<StoredSession?>

    fun save(session: StoredSession)

    fun clear()
}
