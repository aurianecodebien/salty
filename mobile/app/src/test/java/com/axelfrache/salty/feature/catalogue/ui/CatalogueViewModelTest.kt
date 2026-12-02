package com.axelfrache.salty.feature.catalogue.ui

import com.axelfrache.salty.core.model.Movie
import com.axelfrache.salty.feature.catalogue.domain.MovieList
import com.axelfrache.salty.feature.catalogue.domain.MovieRepository
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class CatalogueViewModelTest {

    private val repository = FakeMovieRepository()

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `refresh fills both lists from the cache`() = runTest {
        val viewModel = CatalogueViewModel(repository)
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.uiState.collect {} }

        viewModel.refresh("fr-FR")

        val state = viewModel.uiState.value
        assertEquals(listOf("Trending 1"), state.trending.map { it.title })
        assertEquals(listOf("Popular 1"), state.popular.map { it.title })
        assertFalse(state.isRefreshing)
        assertFalse(state.refreshFailed)
        assertEquals(listOf("fr-FR", "fr-FR"), repository.languages)
    }

    @Test
    fun `offline refresh keeps cached movies and flags the failure`() = runTest {
        repository.cache.getValue(MovieList.Popular).value = listOf(movie("Saved"))
        repository.failure = IOException("offline")
        val viewModel = CatalogueViewModel(repository)
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.uiState.collect {} }

        viewModel.refresh("en-US")

        val state = viewModel.uiState.value
        assertEquals(listOf("Saved"), state.popular.map { it.title })
        assertTrue(state.refreshFailed)
        assertFalse(state.isRefreshing)
        assertFalse(state.isEmpty)
    }

    @Test
    fun `a successful retry clears the failure`() = runTest {
        repository.failure = IOException("offline")
        val viewModel = CatalogueViewModel(repository)
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.uiState.collect {} }
        viewModel.refresh("fr-FR")
        assertTrue(viewModel.uiState.value.refreshFailed)

        repository.failure = null
        viewModel.refresh("fr-FR")

        assertFalse(viewModel.uiState.value.refreshFailed)
        assertFalse(viewModel.uiState.value.isEmpty)
    }

    @Test
    fun `api language follows the app language`() {
        assertEquals("en-US", apiLanguage("en"))
        assertEquals("fr-FR", apiLanguage("fr"))
        assertEquals("fr-FR", apiLanguage("de"))
    }

    private class FakeMovieRepository : MovieRepository {
        val cache = MovieList.entries.associateWith { MutableStateFlow(emptyList<Movie>()) }
        val languages = mutableListOf<String>()
        var failure: Exception? = null

        override fun observe(list: MovieList): Flow<List<Movie>> = cache.getValue(list)

        override suspend fun refresh(list: MovieList, language: String) {
            languages += language
            failure?.let { throw it }
            cache.getValue(list).value = listOf(movie("${list.name} 1"))
        }
    }

    private companion object {
        fun movie(title: String) = Movie(
            id = title.hashCode(),
            title = title,
            overview = "",
            releaseDate = "",
            posterUrl = null,
            backdropUrl = null,
            voteAverage = 0.0,
            voteCount = 0,
        )
    }
}
