package com.axelfrache.salty.feature.catalogue.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.axelfrache.salty.core.model.Movie
import com.axelfrache.salty.feature.catalogue.domain.MovieList
import com.axelfrache.salty.feature.catalogue.domain.MovieRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class CatalogueUiState(
    val trending: List<Movie> = emptyList(),
    val popular: List<Movie> = emptyList(),
    val isRefreshing: Boolean = false,
    /** The last refresh failed (offline, API down); cached movies, if any, are still shown. */
    val refreshFailed: Boolean = false,
) {
    val isEmpty: Boolean get() = trending.isEmpty() && popular.isEmpty()
}

@HiltViewModel
class CatalogueViewModel @Inject constructor(
    private val repository: MovieRepository,
) : ViewModel() {

    private data class RefreshStatus(val isRefreshing: Boolean = false, val failed: Boolean = false)

    private val refreshStatus = MutableStateFlow(RefreshStatus())
    private var refreshJob: Job? = null

    val uiState: StateFlow<CatalogueUiState> = combine(
        repository.observe(MovieList.Trending),
        repository.observe(MovieList.Popular),
        refreshStatus,
    ) { trending, popular, status ->
        CatalogueUiState(trending, popular, status.isRefreshing, status.failed)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = CatalogueUiState(isRefreshing = true),
    )

    /** Refreshes both lists in [language] (e.g. "fr-FR"); a new call cancels the running one. */
    fun refresh(language: String) {
        refreshJob?.cancel()
        refreshJob = viewModelScope.launch {
            refreshStatus.value = RefreshStatus(isRefreshing = true)
            val failed = MovieList.entries
                .map { list -> async { refreshOrFail(list, language) } }
                .awaitAll()
                .any { it }
            refreshStatus.value = RefreshStatus(isRefreshing = false, failed = failed)
        }
    }

    /** @return true if the refresh failed. */
    private suspend fun refreshOrFail(list: MovieList, language: String): Boolean =
        try {
            repository.refresh(list, language)
            false
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            true
        }
}
