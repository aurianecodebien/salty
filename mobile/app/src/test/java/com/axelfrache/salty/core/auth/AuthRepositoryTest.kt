package com.axelfrache.salty.core.auth

import com.axelfrache.salty.core.network.buildJson
import com.axelfrache.salty.core.network.buildOkHttpClient
import com.axelfrache.salty.core.network.buildRetrofit
import kotlinx.coroutines.test.runTest
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.SocketPolicy
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test

class AuthRepositoryTest {

    private val server = MockWebServer()
    private lateinit var store: FakeSessionStore
    private lateinit var repository: DefaultAuthRepository

    @Before
    fun setUp() {
        server.start()
        store = FakeSessionStore()
        val client = buildOkHttpClient(debug = false, interceptors = listOf(AuthInterceptor(store)))
        val api = buildRetrofit(server.url("/").toString(), client, buildJson()).create(AuthApi::class.java)
        repository = DefaultAuthRepository(api, store)
    }

    @After
    fun tearDown() = server.shutdown()

    @Test
    fun `register stores the session and sends exactly email and password`() = runTest {
        server.enqueue(MockResponse().setResponseCode(201).setBody(sessionJson()))

        val result = repository.register(" alice@example.com ", "password1")

        assertEquals(AuthResult.Success, result)
        val saved = store.session.value
        assertEquals("jwt-1", saved?.token)
        assertEquals(alice, saved?.user)
        assertEquals(FAR_FUTURE, saved?.expiresAt)
        val request = server.takeRequest()
        assertEquals("/v1/auth/register", request.path)
        // The API refuses unknown fields: nothing else may be sent.
        assertEquals("""{"email":"alice@example.com","password":"password1"}""", request.body.readUtf8())
    }

    @Test
    fun `login stores the session`() = runTest {
        server.enqueue(MockResponse().setBody(sessionJson(token = "jwt-2")))

        assertEquals(AuthResult.Success, repository.login("alice@example.com", "password1"))
        assertEquals("jwt-2", store.session.value?.token)
        assertEquals(alice, repository.currentUser)
    }

    @Test
    fun `status codes are read like the web app does`() = runTest {
        suspend fun loginWith(code: Int): AuthResult {
            server.enqueue(MockResponse().setResponseCode(code).setBody("""{"error":"x"}"""))
            return repository.login("alice@example.com", "password1")
        }

        assertEquals(AuthResult.InvalidCredentials, loginWith(401))
        assertEquals(AuthResult.EmailTaken, loginWith(409))
        assertEquals(AuthResult.InvalidInput, loginWith(400))
        assertEquals(AuthResult.Failed, loginWith(500))
        assertNull(store.session.value)
    }

    @Test
    fun `an unreadable answer is a plain failure and stores nothing`() = runTest {
        server.enqueue(MockResponse().setBody("<html>oops</html>"))
        assertEquals(AuthResult.Failed, repository.login("a@b.co", "x"))

        server.enqueue(MockResponse().setBody("""{"token":"t","expires_at":"soon","user":{"id":"u","email":"a@b.co"}}"""))
        assertEquals(AuthResult.Failed, repository.login("a@b.co", "x"))
        assertNull(store.session.value)
    }

    @Test
    fun `no network is reported as such`() = runTest {
        server.enqueue(MockResponse().setSocketPolicy(SocketPolicy.DISCONNECT_AT_START))
        assertEquals(AuthResult.NoConnection, repository.login("a@b.co", "x"))

        server.shutdown()
        assertEquals(AuthResult.NoConnection, repository.login("a@b.co", "x"))
    }

    @Test
    fun `checkSession refreshes the stored user and sends the token`() = runTest {
        store.save(storedSession("jwt-1"))
        server.enqueue(MockResponse().setBody("""{"id":"u1","email":"new@example.com"}"""))

        assertEquals(SessionCheck.Active, repository.checkSession())

        assertEquals("new@example.com", repository.currentUser?.email)
        assertEquals("jwt-1", store.session.value?.token)
        assertEquals("Bearer jwt-1", server.takeRequest().getHeader("Authorization"))
    }

    @Test
    fun `checkSession keeps the stored profile when offline or when the api fails`() = runTest {
        store.save(storedSession())
        server.enqueue(MockResponse().setResponseCode(500))
        assertEquals(SessionCheck.Unreachable, repository.checkSession())

        server.shutdown()
        assertEquals(SessionCheck.Unreachable, repository.checkSession())
        assertEquals(alice, repository.currentUser)
    }

    @Test
    fun `a refused token signs the user out`() = runTest {
        store.save(storedSession())
        server.enqueue(MockResponse().setResponseCode(401))

        assertEquals(SessionCheck.SignedOut, repository.checkSession())
        assertNull(repository.currentUser)
    }

    @Test
    fun `checkSession without a session says signed out`() = runTest {
        assertEquals(SessionCheck.SignedOut, repository.checkSession())
    }

    @Test
    fun `logout clears the session`() {
        store.save(storedSession())
        repository.logout()
        assertNull(repository.currentUser)
    }
}
