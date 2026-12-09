package com.axelfrache.salty.core.auth

import com.axelfrache.salty.core.model.AuthUser
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

class FakeSessionStore(initial: StoredSession? = null) : SessionStore {
    private val state = MutableStateFlow(initial)
    override val session: StateFlow<StoredSession?> = state
    override fun save(session: StoredSession) { state.value = session }
    override fun clear() { state.value = null }
}

val alice = AuthUser(id = "u1", email = "alice@example.com")

/** 2027-01-01T00:00:00Z, as epoch milliseconds. */
const val FAR_FUTURE = 1_798_761_600_000L

fun storedSession(token: String = "jwt-1", user: AuthUser = alice) = StoredSession(token, FAR_FUTURE, user)

/** JSON the API sends for a session. */
fun sessionJson(token: String = "jwt-1", user: AuthUser = alice) =
    """{"token":"$token","expires_at":"2027-01-01T00:00:00Z","user":{"id":"${user.id}","email":"${user.email}"}}"""
