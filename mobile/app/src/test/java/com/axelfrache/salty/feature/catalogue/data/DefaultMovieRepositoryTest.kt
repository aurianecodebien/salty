package com.axelfrache.salty.feature.catalogue.data

import android.app.Application
import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.axelfrache.salty.core.database.SaltyDatabase
import com.axelfrache.salty.core.network.buildJson
import com.axelfrache.salty.core.network.buildOkHttpClient
import com.axelfrache.salty.core.network.buildRetrofit
import com.axelfrache.salty.feature.catalogue.data.remote.CatalogueApi
import com.axelfrache.salty.feature.catalogue.domain.MovieList
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import retrofit2.HttpException

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = Application::class)
class DefaultMovieRepositoryTest {

    private val server = MockWebServer()
    private lateinit var database: SaltyDatabase
    private lateinit var repository: DefaultMovieRepository

    @Before
    fun setUp() {
        server.start()
        val context = ApplicationProvider.getApplicationContext<Context>()
        database = Room.inMemoryDatabaseBuilder(context, SaltyDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        val api = buildRetrofit(server.url("/").toString(), buildOkHttpClient(debug = false), buildJson())
            .create(CatalogueApi::class.java)
        repository = DefaultMovieRepository(api, database.catalogueDao())
    }

    @After
    fun tearDown() {
        database.close()
        server.shutdown()
    }

    @Test
    fun `refresh stores the list in api order and calls the right endpoint`() = runTest {
        server.enqueue(page(movie(2, "Dune"), movie(1, "Alien", poster = "https://img/alien.jpg")))

        repository.refresh(MovieList.Trending, "en-US")

        val movies = repository.observe(MovieList.Trending).first()
        assertEquals(listOf("Dune", "Alien"), movies.map { it.title })
        assertEquals("https://img/alien.jpg", movies[1].posterUrl)
        assertEquals(7.5, movies[0].voteAverage, 0.0)
        assertEquals("/v1/movies/trending?language=en-US&window=week&page=1", server.takeRequest().path)
    }

    @Test
    fun `refresh replaces the previous content of the same list only`() = runTest {
        server.enqueue(page(movie(1, "Alien"), movie(2, "Dune")))
        server.enqueue(page(movie(3, "Heat")))
        server.enqueue(page(movie(4, "Up")))

        repository.refresh(MovieList.Popular, "fr-FR")
        repository.refresh(MovieList.Trending, "fr-FR")
        repository.refresh(MovieList.Popular, "fr-FR")

        assertEquals(listOf("Up"), repository.observe(MovieList.Popular).first().map { it.title })
        assertEquals(listOf("Heat"), repository.observe(MovieList.Trending).first().map { it.title })
        assertEquals("/v1/movies/popular?language=fr-FR&page=1", server.takeRequest().path)
    }

    @Test
    fun `a failed refresh throws and keeps the cached movies`() = runTest {
        server.enqueue(page(movie(1, "Alien")))
        server.enqueue(MockResponse().setResponseCode(502))
        repository.refresh(MovieList.Popular, "fr-FR")

        val error = runCatching { repository.refresh(MovieList.Popular, "fr-FR") }.exceptionOrNull()

        assertTrue(error is HttpException)
        assertEquals(listOf("Alien"), repository.observe(MovieList.Popular).first().map { it.title })
    }

    @Test
    fun `missing optional fields fall back to defaults`() = runTest {
        server.enqueue(MockResponse().setBody("""{"page":1,"total_pages":1,"results":[{"id":9,"title":"Solo"}]}"""))

        repository.refresh(MovieList.Popular, "fr-FR")

        val movie = repository.observe(MovieList.Popular).first().single()
        assertEquals(null, movie.posterUrl)
        assertEquals("", movie.releaseDate)
        assertEquals(0, movie.voteCount)
    }

    private fun page(vararg movies: String) = MockResponse().setBody(
        """{"page":1,"total_pages":10,"total_results":200,"results":[${movies.joinToString(",")}]}""",
    )

    private fun movie(id: Int, title: String, poster: String? = null): String {
        val posterJson = poster?.let { ""","poster_url":"$it"""" } ?: ""
        return """{"id":$id,"title":"$title","overview":"o","release_date":"2024-03-01",""" +
            """"vote_average":7.5,"vote_count":100,"genre_ids":[12]$posterJson}"""
    }
}
