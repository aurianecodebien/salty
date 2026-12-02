package com.axelfrache.salty.feature.catalogue.data

import com.axelfrache.salty.core.network.buildJson
import com.axelfrache.salty.core.network.buildOkHttpClient
import com.axelfrache.salty.core.network.buildRetrofit
import com.axelfrache.salty.feature.catalogue.data.remote.CatalogueApi
import com.axelfrache.salty.feature.catalogue.domain.Genre
import com.axelfrache.salty.feature.catalogue.domain.MovieFilter
import kotlinx.coroutines.test.runTest
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import retrofit2.HttpException

class DefaultMovieSearchRepositoryTest {

    private val server = MockWebServer()
    private lateinit var repository: DefaultMovieSearchRepository

    @Before
    fun setUp() {
        server.start()
        val api = buildRetrofit(server.url("/").toString(), buildOkHttpClient(debug = false), buildJson())
            .create(CatalogueApi::class.java)
        repository = DefaultMovieSearchRepository(api)
    }

    @After
    fun tearDown() = server.shutdown()

    @Test
    fun `search sends the query and every filter set`() = runTest {
        server.enqueue(page(page = 1, totalPages = 3, """{"id":603,"title":"The Matrix","vote_average":8.2}"""))

        val result = repository.search(MovieFilter(" matrix ", genreId = 878, year = 1999, minRating = 7.0), "en-US", page = 1)

        assertEquals(listOf("The Matrix"), result.movies.map { it.title })
        assertTrue(result.hasMore)
        assertEquals(
            "/v1/movies?language=en-US&query=matrix&genre=878&year=1999&min_rating=7.0&page=1",
            server.takeRequest().path,
        )
    }

    @Test
    fun `filters without text omit the query parameter`() = runTest {
        server.enqueue(page(page = 2, totalPages = 2))

        val result = repository.search(MovieFilter(genreId = 35), "fr-FR", page = 2)

        assertFalse(result.hasMore)
        assertEquals("/v1/movies?language=fr-FR&genre=35&page=2", server.takeRequest().path)
    }

    @Test
    fun `genres are fetched once per language`() = runTest {
        server.enqueue(MockResponse().setBody("""{"genres":[{"id":28,"name":"Action"},{"id":35,"name":"Comédie"}]}"""))
        server.enqueue(MockResponse().setBody("""{"genres":[{"id":35,"name":"Comedy"}]}"""))

        val first = repository.genres("fr-FR")
        val cached = repository.genres("fr-FR")
        val english = repository.genres("en-US")

        assertEquals(listOf(Genre(28, "Action"), Genre(35, "Comédie")), first)
        assertEquals(first, cached)
        assertEquals(listOf(Genre(35, "Comedy")), english)
        assertEquals(2, server.requestCount)
    }

    @Test
    fun `http errors are thrown to the caller`() = runTest {
        server.enqueue(MockResponse().setResponseCode(400).setBody("""{"error":"invalid year"}"""))

        val error = runCatching { repository.search(MovieFilter(year = 1999), "fr-FR") }.exceptionOrNull()

        assertEquals(400, (error as HttpException).code())
    }

    private fun page(page: Int, totalPages: Int, vararg movies: String) = MockResponse().setBody(
        """{"page":$page,"total_pages":$totalPages,"total_results":0,"results":[${movies.joinToString(",")}]}""",
    )
}
