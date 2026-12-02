package com.axelfrache.salty.feature.catalogue.ui

import com.axelfrache.salty.core.model.Movie
import com.axelfrache.salty.feature.catalogue.domain.Genre
import com.axelfrache.salty.feature.catalogue.domain.MovieFilter
import com.axelfrache.salty.feature.catalogue.domain.MovieSearchRepository
import com.axelfrache.salty.feature.catalogue.domain.SearchPage
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class MovieSearchViewModelTest {

    private val repository = FakeSearchRepository()
    private lateinit var viewModel: MovieSearchViewModel

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        viewModel = MovieSearchViewModel(repository)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `setLanguage loads genres and does not search without a filter`() = runTest {
        viewModel.setLanguage("fr-FR")

        assertEquals(listOf("Action"), viewModel.uiState.value.genres.map { it.name })
        assertFalse(viewModel.uiState.value.isActive)
        assertEquals(emptyList<MovieFilter>(), repository.searches)
    }

    @Test
    fun `typing is debounced so only the last query is searched`() = runTest {
        viewModel.setLanguage("fr-FR")

        viewModel.onQueryChange("al")
        advanceTimeBy(200)
        viewModel.onQueryChange("alien")
        assertTrue(viewModel.uiState.value.isLoading)
        advanceTimeBy(399)
        runCurrent()
        assertEquals(emptyList<MovieFilter>(), repository.searches)

        advanceUntilIdle()

        assertEquals(listOf("alien"), repository.searches.map { it.query })
        assertEquals(listOf("alien #1"), viewModel.uiState.value.results.map { it.title })
        assertFalse(viewModel.uiState.value.isLoading)
    }

    @Test
    fun `filters search immediately and combine with the query`() = runTest {
        viewModel.setLanguage("en-US")
        viewModel.onQueryChange("dune")
        advanceUntilIdle()

        viewModel.onGenreSelected(28)
        viewModel.onYearSelected(2021)
        viewModel.onMinRatingSelected(7.0)

        assertEquals(MovieFilter("dune", 28, 2021, 7.0), repository.searches.last())
        assertEquals("en-US", repository.languages.last())
    }

    @Test
    fun `clearing every filter shows the catalogue again`() = runTest {
        viewModel.setLanguage("fr-FR")
        viewModel.onGenreSelected(28)
        assertTrue(viewModel.uiState.value.isActive)

        viewModel.clear()

        val state = viewModel.uiState.value
        assertFalse(state.isActive)
        assertEquals(emptyList<Movie>(), state.results)
    }

    @Test
    fun `offline search reports a failure and retry recovers`() = runTest {
        viewModel.setLanguage("fr-FR")
        repository.failure = IOException("offline")

        viewModel.onYearSelected(1999)
        assertTrue(viewModel.uiState.value.failed)

        repository.failure = null
        viewModel.retry()

        assertFalse(viewModel.uiState.value.failed)
        assertEquals(1, viewModel.uiState.value.results.size)
    }

    @Test
    fun `loadMore appends the next page until the last one`() = runTest {
        repository.totalPages = 2
        viewModel.setLanguage("fr-FR")
        viewModel.onGenreSelected(28)
        assertTrue(viewModel.uiState.value.hasMore)

        viewModel.loadMore()
        viewModel.loadMore()

        val state = viewModel.uiState.value
        assertEquals(listOf(" #1", " #2"), state.results.map { it.title })
        assertFalse(state.hasMore)
        assertEquals(listOf(1, 2), repository.pages)
    }

    private class FakeSearchRepository : MovieSearchRepository {
        val searches = mutableListOf<MovieFilter>()
        val languages = mutableListOf<String>()
        val pages = mutableListOf<Int>()
        var failure: Exception? = null
        var totalPages = 1

        override suspend fun search(filter: MovieFilter, language: String, page: Int): SearchPage {
            failure?.let { throw it }
            searches += filter
            languages += language
            pages += page
            return SearchPage(listOf(movie(page, "${filter.query} #$page")), page, totalPages)
        }

        override suspend fun genres(language: String): List<Genre> = listOf(Genre(28, "Action"))
    }

    private companion object {
        fun movie(id: Int, title: String) = Movie(
            id = id,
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
