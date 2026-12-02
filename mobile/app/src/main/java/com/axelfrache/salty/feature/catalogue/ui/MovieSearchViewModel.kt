package com.axelfrache.salty.feature.catalogue.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.axelfrache.salty.core.model.Movie
import com.axelfrache.salty.feature.catalogue.domain.Genre
import com.axelfrache.salty.feature.catalogue.domain.MovieFilter
import com.axelfrache.salty.feature.catalogue.domain.MovieSearchRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class SearchUiState(
    val filter: MovieFilter = MovieFilter(),
    val genres: List<Genre> = emptyList(),
    val results: List<Movie> = emptyList(),
    val isLoading: Boolean = false,
    val isLoadingMore: Boolean = false,
    /** The search failed (usually offline); results are cleared. */
    val failed: Boolean = false,
    val hasMore: Boolean = false,
) {
    /** True while a text or a filter is set: results replace the catalogue lists. */
    val isActive: Boolean get() = !filter.isEmpty
}

@HiltViewModel
class MovieSearchViewModel @Inject constructor(
    private val repository: MovieSearchRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(SearchUiState())
    val uiState: StateFlow<SearchUiState> = _uiState.asStateFlow()

    private var language: String? = null
    private var page = 0
    private var searchJob: Job? = null
    private var genresJob: Job? = null

    /** Called by the screen on display and when the app language changes. */
    fun setLanguage(language: String) {
        if (language == this.language) return
        this.language = language
        loadGenres()
        search(debounce = false)
    }

    /** Typing is debounced, so the API is only called once the user pauses. */
    fun onQueryChange(query: String) = updateFilter(debounce = true) { copy(query = query) }

    fun onGenreSelected(genreId: Int?) = updateFilter { copy(genreId = genreId) }

    fun onYearSelected(year: Int?) = updateFilter { copy(year = year) }

    fun onMinRatingSelected(minRating: Double?) = updateFilter { copy(minRating = minRating) }

    fun clear() = updateFilter { MovieFilter() }

    fun retry() {
        if (_uiState.value.genres.isEmpty()) loadGenres()
        search(debounce = false)
    }

    /** Loads the next page; ignored while a search is running or when there is nothing more. */
    fun loadMore() {
        val state = _uiState.value
        val language = language ?: return
        if (!state.hasMore || state.isLoading || state.isLoadingMore || searchJob?.isActive == true) return

        _uiState.update { it.copy(isLoadingMore = true) }
        searchJob = viewModelScope.launch {
            val result = searchOrNull { repository.search(state.filter, language, page + 1) }
            if (result != null) page = result.page
            _uiState.update {
                if (result == null) {
                    // Kept as is: scrolling to the end again retries.
                    it.copy(isLoadingMore = false)
                } else {
                    it.copy(
                        results = (it.results + result.movies).distinctBy(Movie::id),
                        isLoadingMore = false,
                        hasMore = result.hasMore,
                    )
                }
            }
        }
    }

    private fun updateFilter(debounce: Boolean = false, change: MovieFilter.() -> MovieFilter) {
        _uiState.update { it.copy(filter = it.filter.change()) }
        search(debounce)
    }

    private fun search(debounce: Boolean) {
        searchJob?.cancel()
        val filter = _uiState.value.filter
        val language = language ?: return

        if (filter.isEmpty) {
            page = 0
            _uiState.update {
                it.copy(results = emptyList(), isLoading = false, isLoadingMore = false, failed = false, hasMore = false)
            }
            return
        }

        _uiState.update { it.copy(isLoading = true, isLoadingMore = false, failed = false) }
        searchJob = viewModelScope.launch {
            if (debounce) delay(DEBOUNCE_MILLIS)
            val result = searchOrNull { repository.search(filter, language, page = 1) }
            page = result?.page ?: 0
            _uiState.update {
                it.copy(
                    results = result?.movies.orEmpty(),
                    isLoading = false,
                    failed = result == null,
                    hasMore = result?.hasMore == true,
                )
            }
        }
    }

    private fun loadGenres() {
        val language = language ?: return
        genresJob?.cancel()
        genresJob = viewModelScope.launch {
            // Without genres the genre chips are just hidden; retry() loads them again.
            val genres = searchOrNull { repository.genres(language) }.orEmpty()
            _uiState.update { it.copy(genres = genres) }
        }
    }

    private suspend fun <T> searchOrNull(block: suspend () -> T): T? =
        try {
            block()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            null
        }

    private companion object {
        const val DEBOUNCE_MILLIS = 400L
    }
}
