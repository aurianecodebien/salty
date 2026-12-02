package com.axelfrache.salty.core.network

import com.axelfrache.salty.core.sync.OfflineWriter
import com.axelfrache.salty.core.sync.SyncEngine
import dagger.hilt.android.testing.BindValue
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import dagger.hilt.android.testing.HiltTestApplication
import dagger.hilt.android.testing.UninstallModules
import javax.inject.Inject
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.Serializable
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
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

/** Runs the real Hilt graph; only the API base URL is swapped for a local fake server. */
@HiltAndroidTest
@UninstallModules(ApiBaseUrlModule::class)
@RunWith(RobolectricTestRunner::class)
@Config(application = HiltTestApplication::class)
class NetworkModuleTest {

    @get:Rule
    val hilt = HiltAndroidRule(this)

    private val server = MockWebServer()

    @BindValue
    @ApiBaseUrl
    lateinit var baseUrl: String

    @Inject lateinit var retrofit: Retrofit
    @Inject lateinit var okHttpClient: OkHttpClient
    @Inject lateinit var syncEngine: SyncEngine
    @Inject lateinit var offlineWriter: OfflineWriter

    private val api by lazy { retrofit.create(FakeMovieApi::class.java) }

    @Before
    fun setUp() {
        server.start()
        baseUrl = server.url("/").toString()
        hilt.inject()
    }

    @After
    fun tearDown() = server.shutdown()

    @Test
    fun `a feature api built from the shared retrofit calls the server and parses json`() = runTest {
        server.enqueue(MockResponse().setBody("""{"id":603,"title":"Matrix","tagline":"Free your mind"}"""))

        assertEquals(MovieDto(603, "Matrix", "Free your mind"), api.movie(603))
        assertEquals("/v1/movies/603", server.takeRequest().path)
    }

    @Test
    fun `unknown and missing json fields are tolerated`() = runTest {
        server.enqueue(MockResponse().setBody("""{"id":1,"title":"Alien","poster_url":"x"}"""))

        val movie = api.movie(1)

        assertEquals("Alien", movie.title)
        assertNull(movie.tagline)
    }

    @Test
    fun `an http error surfaces as HttpException with its status code`() = runTest {
        server.enqueue(MockResponse().setResponseCode(404))

        val error = runCatching { api.movie(0) }.exceptionOrNull()

        assertEquals(404, (error as HttpException).code())
    }

    @Test
    fun `the http client is shared between retrofit and injection sites`() {
        assertSame(okHttpClient, retrofit.callFactory())
    }
}
