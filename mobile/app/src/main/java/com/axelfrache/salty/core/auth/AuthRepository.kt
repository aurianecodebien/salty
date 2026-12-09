package com.axelfrache.salty.core.auth

import com.axelfrache.salty.core.model.AuthUser
import java.io.IOException
import java.time.Instant
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import retrofit2.HttpException

/** What the API answered to a login or a sign-up (same reading of the status codes as the web app). */
sealed interface AuthResult {
    data object Success : AuthResult

    /** 409: an account already uses this email. */
    data object EmailTaken : AuthResult

    /** 400: the API refused the email or the password. */
    data object InvalidInput : AuthResult

    /** 401: wrong email or password. */
    data object InvalidCredentials : AuthResult

    data object NoConnection : AuthResult

    data object Failed : AuthResult
}

/** Outcome of asking the API whether the stored session still works. */
enum class SessionCheck {
    Active,

    /** Offline or API down: the stored profile is kept and still shown. */
    Unreachable,

    /** The API refused the token: the user has been signed out. */
    SignedOut,
}

interface AuthRepository {
    /** The signed-in user, or null. Works offline: it is read from the device. */
    val user: Flow<AuthUser?>

    /** Same as [user], right now: lets a screen start on the right state without flashing. */
    val currentUser: AuthUser?

    suspend fun register(email: String, password: String): AuthResult

    suspend fun login(email: String, password: String): AuthResult

    /** Asks the API about the session and refreshes the stored profile. */
    suspend fun checkSession(): SessionCheck

    fun logout()
}

@Singleton
class DefaultAuthRepository @Inject constructor(
    private val api: AuthApi,
    private val store: SessionStore,
) : AuthRepository {

    override val user: Flow<AuthUser?> = store.session.map { it?.user }.distinctUntilChanged()

    override val currentUser: AuthUser? get() = store.session.value?.user

    override suspend fun register(email: String, password: String): AuthResult =
        authenticate(email, password, api::register)

    override suspend fun login(email: String, password: String): AuthResult =
        authenticate(email, password, api::login)

    override suspend fun checkSession(): SessionCheck {
        val current = store.session.value ?: return SessionCheck.SignedOut
        return try {
            val fresh = api.me()
            // The user may have signed out, or in as someone else, while the call was running.
            // Writing (encrypting) the session again is only worth it when the profile changed.
            if (fresh != current.user && store.session.value?.token == current.token) {
                store.save(current.copy(user = fresh))
            }
            SessionCheck.Active
        } catch (e: CancellationException) {
            throw e
        } catch (e: HttpException) {
            // 401 is also handled by AuthInterceptor, which has already cleared the session.
            if (e.code() == 401) SessionCheck.SignedOut else SessionCheck.Unreachable
        } catch (e: Exception) {
            SessionCheck.Unreachable
        }
    }

    override fun logout() = store.clear()

    private suspend fun authenticate(
        email: String,
        password: String,
        call: suspend (Credentials) -> SessionDto,
    ): AuthResult =
        try {
            val session = call(Credentials(email.trim(), password))
            val expiresAt = runCatching { Instant.parse(session.expiresAt).toEpochMilli() }.getOrNull()
                ?: return AuthResult.Failed
            store.save(StoredSession(session.token, expiresAt, session.user))
            AuthResult.Success
        } catch (e: CancellationException) {
            throw e
        } catch (e: HttpException) {
            when (e.code()) {
                400 -> AuthResult.InvalidInput
                401 -> AuthResult.InvalidCredentials
                409 -> AuthResult.EmailTaken
                else -> AuthResult.Failed
            }
        } catch (e: IOException) {
            AuthResult.NoConnection
        } catch (e: Exception) {
            AuthResult.Failed
        }
}
