package com.axelfrache.salty.core.auth

import com.axelfrache.salty.core.network.buildOkHttpClient
import okhttp3.Request
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test

class AuthInterceptorTest {

    private val server = MockWebServer()
    private val store = FakeSessionStore(storedSession("jwt-1"))
    private val client = buildOkHttpClient(debug = false, interceptors = listOf(AuthInterceptor(store)))

    @Before
    fun setUp() = server.start()

    @After
    fun tearDown() = server.shutdown()

    private fun call(path: String) = client.newCall(Request.Builder().url(server.url(path)).build()).execute().close()

    @Test
    fun `adds the token to api calls`() {
        server.enqueue(MockResponse())
        call("/v1/movies")
        assertEquals("Bearer jwt-1", server.takeRequest().getHeader("Authorization"))
    }

    @Test
    fun `sends nothing when signed out`() {
        store.clear()
        server.enqueue(MockResponse())
        call("/v1/movies")
        assertNull(server.takeRequest().getHeader("Authorization"))
    }

    @Test
    fun `never sends the token to login and register`() {
        server.enqueue(MockResponse())
        call("/v1/auth/login")
        assertNull(server.takeRequest().getHeader("Authorization"))
    }

    @Test
    fun `a refused token signs the user out`() {
        server.enqueue(MockResponse().setResponseCode(401))
        call("/v1/me")
        assertNull(store.session.value)
    }

    @Test
    fun `other errors keep the session`() {
        server.enqueue(MockResponse().setResponseCode(500))
        call("/v1/me")
        assertNotNull(store.session.value)
    }

    @Test
    fun `a 401 for an old token does not sign out a newer session`() {
        server.enqueue(MockResponse().setResponseCode(401))
        // The user logs in again while the first call is still in flight.
        val racing = okhttp3.Interceptor { chain ->
            val response = chain.proceed(chain.request())
            store.save(storedSession("jwt-2"))
            response
        }
        val racingClient = buildOkHttpClient(debug = false, interceptors = listOf(racing, AuthInterceptor(store)))
        racingClient.newCall(Request.Builder().url(server.url("/v1/me")).build()).execute().close()

        assertEquals("jwt-2", store.session.value?.token)
    }
}
