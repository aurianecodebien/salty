package com.axelfrache.salty.feature.catalogue.ui

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.axelfrache.salty.R
import com.axelfrache.salty.core.model.Movie

@Composable
fun CatalogueScreen(
    viewModel: CatalogueViewModel = hiltViewModel(),
    searchViewModel: MovieSearchViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val search by searchViewModel.uiState.collectAsStateWithLifecycle()
    val language = apiLanguage(LocalConfiguration.current.locales[0].language)

    // Runs on first display and again when the user switches the app language.
    LaunchedEffect(language) {
        viewModel.refresh(language)
        searchViewModel.setLanguage(language)
    }

    Column(Modifier.fillMaxSize()) {
        SearchHeader(
            state = search,
            onQueryChange = searchViewModel::onQueryChange,
            onGenreSelected = searchViewModel::onGenreSelected,
            onYearSelected = searchViewModel::onYearSelected,
            onMinRatingSelected = searchViewModel::onMinRatingSelected,
            onClear = searchViewModel::clear,
        )
        Box(Modifier.weight(1f)) {
            if (search.isActive) {
                SearchResults(state = search, onLoadMore = searchViewModel::loadMore, onRetry = searchViewModel::retry)
            } else {
                CatalogueContent(state = state, onRefresh = { viewModel.refresh(language) })
            }
        }
    }
}

/** Maps the app language to the API language tag; the API defaults to French. */
internal fun apiLanguage(appLanguage: String): String =
    if (appLanguage == "en") "en-US" else "fr-FR"

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CatalogueContent(state: CatalogueUiState, onRefresh: () -> Unit) {
    when {
        state.isEmpty && state.isRefreshing -> Box(Modifier.fillMaxSize(), Alignment.Center) {
            CircularProgressIndicator()
        }
        state.isEmpty && state.refreshFailed -> Message(R.string.catalogue_error, onRetry = onRefresh)
        state.isEmpty -> Message(R.string.catalogue_empty, onRetry = onRefresh)
        else -> PullToRefreshBox(
            isRefreshing = state.isRefreshing,
            onRefresh = onRefresh,
            modifier = Modifier.fillMaxSize(),
        ) {
            LazyColumn(
                contentPadding = PaddingValues(vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(24.dp),
                modifier = Modifier.fillMaxSize(),
            ) {
                if (state.refreshFailed) {
                    item { OfflineBanner() }
                }
                if (state.trending.isNotEmpty()) {
                    item { MovieRow(R.string.catalogue_trending, state.trending) }
                }
                if (state.popular.isNotEmpty()) {
                    item { MovieRow(R.string.catalogue_popular, state.popular) }
                }
            }
        }
    }
}

@Composable
private fun MovieRow(@StringRes titleRes: Int, movies: List<Movie>) {
    Column {
        Text(
            text = stringResource(titleRes),
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 20.dp),
        )
        Spacer(Modifier.height(12.dp))
        LazyRow(
            contentPadding = PaddingValues(horizontal = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            items(movies, key = { it.id }) { movie -> MovieCard(movie, Modifier.width(120.dp)) }
        }
    }
}

@Composable
internal fun MovieCard(movie: Movie, modifier: Modifier = Modifier) {
    Column(modifier) {
        AsyncImage(
            model = movie.posterUrl,
            contentDescription = movie.title,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(2f / 3f)
                .clip(RoundedCornerShape(12.dp))
                .background(MaterialTheme.colorScheme.surfaceContainer),
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = movie.title,
            style = MaterialTheme.typography.bodyMedium,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        if (movie.voteCount > 0) {
            Text(
                text = stringResource(R.string.catalogue_rating, movie.voteAverage),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
            )
        }
    }
}

@Composable
private fun OfflineBanner() {
    Text(
        text = stringResource(R.string.catalogue_offline),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier
            .padding(horizontal = 20.dp)
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .padding(12.dp),
    )
}

@Composable
internal fun Message(@StringRes textRes: Int, onRetry: () -> Unit) {
    Column(
        modifier = Modifier.fillMaxSize().padding(32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(stringResource(textRes), color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(16.dp))
        Button(onClick = onRetry) { Text(stringResource(R.string.catalogue_retry)) }
    }
}
