package com.axelfrache.salty.core.network

import kotlinx.coroutines.test.runTest
import kotlinx.serialization.Serializable
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Before
import org.junit.Test
import org.koin.core.Koin
import org.koin.dsl.koinApplication
import org.koin.dsl.module
import retrofit2.HttpException
import retrofit2.Retrofit
import retrofit2.http.GET
import retrofit2.http.Path

@Serializable
private data class MovieDto(val id: Int, val title: String, val tagline: String? = null)

private interface FakeMovieApi {
    @GET("v1/movies/{id}")
    suspend fun movie(@Path("id") id: Int): MovieDto
}

class NetworkModuleTest {

    private lateinit var server: MockWebServer
    private lateinit var koin: Koin

    @Before
    fun setUp() {
        server = MockWebServer().also { it.start() }
        // Same wiring as a feature: its API is created from the shared Retrofit.
        val featureModule = module { single { get<Retrofit>().create(FakeMovieApi::class.java) } }
        koin = koinApplication {
            modules(networkModule(baseUrl = server.url("/").toString(), debug = false), featureModule)
        }.koin
    }

    @After
    fun tearDown() = server.shutdown()

    @Test
    fun `a feature api resolves from the shared client and parses json`() = runTest {
        server.enqueue(MockResponse().setBody("""{"id":603,"title":"Matrix","tagline":"Free your mind"}"""))

        val movie = koin.get<FakeMovieApi>().movie(603)

        assertEquals(MovieDto(603, "Matrix", "Free your mind"), movie)
        assertEquals("/v1/movies/603", server.takeRequest().path)
    }

    @Test
    fun `unknown and missing json fields are tolerated`() = runTest {
        server.enqueue(MockResponse().setBody("""{"id":1,"title":"Alien","poster_url":"x"}"""))

        val movie = koin.get<FakeMovieApi>().movie(1)

        assertEquals("Alien", movie.title)
        assertNull(movie.tagline)
    }

    @Test
    fun `an http error surfaces as HttpException with its status code`() = runTest {
        server.enqueue(MockResponse().setResponseCode(404))

        val error = runCatching { koin.get<FakeMovieApi>().movie(0) }.exceptionOrNull()

        assertEquals(404, (error as HttpException).code())
    }

    @Test
    fun `the http client is a single shared instance`() {
        assertSame(koin.get<okhttp3.OkHttpClient>(), koin.get<okhttp3.OkHttpClient>())
        assertSame(koin.get<Retrofit>(), koin.get<Retrofit>())
    }
}
