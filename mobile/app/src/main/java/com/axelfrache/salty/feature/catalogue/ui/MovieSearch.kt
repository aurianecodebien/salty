package com.axelfrache.salty.feature.catalogue.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.axelfrache.salty.R
import com.axelfrache.salty.core.designsystem.icon.SaltyIcons
import java.time.Year

private const val OLDEST_YEAR = 1900
private val RATING_STEPS = listOf(9, 8, 7, 6, 5)

/** Search field and filter chips (year, rating, genres) shown above the catalogue. */
@Composable
internal fun SearchHeader(
    state: SearchUiState,
    onQueryChange: (String) -> Unit,
    onGenreSelected: (Int?) -> Unit,
    onYearSelected: (Int?) -> Unit,
    onMinRatingSelected: (Double?) -> Unit,
    onClear: () -> Unit,
) {
    val focusManager = LocalFocusManager.current
    val query = state.filter.query

    Column(Modifier.padding(top = 8.dp, bottom = 4.dp)) {
        OutlinedTextField(
            value = query,
            onValueChange = onQueryChange,
            placeholder = { Text(stringResource(R.string.search_hint)) },
            leadingIcon = { Icon(SaltyIcons.Search, contentDescription = null) },
            trailingIcon = if (query.isNotEmpty()) {
                {
                    IconButton(onClick = { onQueryChange("") }) {
                        Icon(SaltyIcons.Close, contentDescription = stringResource(R.string.search_clear))
                    }
                }
            } else {
                null
            },
            singleLine = true,
            shape = RoundedCornerShape(28.dp),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { focusManager.clearFocus() }),
            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp),
        )
        Spacer(Modifier.height(8.dp))
        LazyRow(
            contentPadding = PaddingValues(horizontal = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (state.isActive) {
                item {
                    TextButton(onClick = onClear) { Text(stringResource(R.string.filter_clear)) }
                }
            }
            item { YearFilter(state.filter.year, onYearSelected) }
            item { RatingFilter(state.filter.minRating, onMinRatingSelected) }
            items(state.genres, key = { it.id }) { genre ->
                val selected = state.filter.genreId == genre.id
                FilterChip(
                    selected = selected,
                    onClick = { onGenreSelected(if (selected) null else genre.id) },
                    label = { Text(genre.name) },
                )
            }
        }
    }
}

@Composable
private fun YearFilter(year: Int?, onSelect: (Int?) -> Unit) {
    val years = remember { (Year.now().value downTo OLDEST_YEAR).toList() }
    DropdownFilter(
        label = year?.toString() ?: stringResource(R.string.filter_year),
        selected = year != null,
        options = listOf(stringResource(R.string.filter_any_year) to null) + years.map { it.toString() to it },
        onSelect = onSelect,
    )
}

@Composable
private fun RatingFilter(minRating: Double?, onSelect: (Double?) -> Unit) {
    val options = listOf(stringResource(R.string.filter_any_rating) to null) +
        RATING_STEPS.map { stringResource(R.string.filter_min_rating, it) to it.toDouble() }
    DropdownFilter(
        label = minRating?.let { stringResource(R.string.filter_min_rating, it.toInt()) }
            ?: stringResource(R.string.filter_rating),
        selected = minRating != null,
        options = options,
        onSelect = onSelect,
    )
}

@Composable
private fun <T> DropdownFilter(
    label: String,
    selected: Boolean,
    options: List<Pair<String, T?>>,
    onSelect: (T?) -> Unit,
) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    Box {
        FilterChip(
            selected = selected,
            onClick = { expanded = true },
            label = { Text(label) },
            trailingIcon = { Icon(SaltyIcons.ChevronDown, contentDescription = null, modifier = Modifier.size(18.dp)) },
        )
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            modifier = Modifier.heightIn(max = 320.dp),
        ) {
            options.forEach { (text, value) ->
                DropdownMenuItem(
                    text = { Text(text) },
                    onClick = {
                        expanded = false
                        onSelect(value)
                    },
                )
            }
        }
    }
}

/** Results grid; loads the next page when the user nears the end. */
@Composable
internal fun SearchResults(state: SearchUiState, onLoadMore: () -> Unit, onRetry: () -> Unit) {
    when {
        state.isLoading -> Box(Modifier.fillMaxSize(), Alignment.Center) { CircularProgressIndicator() }
        state.failed -> Message(R.string.search_error, onRetry = onRetry)
        state.results.isEmpty() -> Box(Modifier.fillMaxSize().padding(32.dp), Alignment.Center) {
            Text(stringResource(R.string.search_no_results), color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        else -> {
            val gridState = rememberLazyGridState()
            val loadMore by rememberUpdatedState(onLoadMore)

            LaunchedEffect(gridState) {
                // Emits the item count while the end is visible, so it fires again after each appended page.
                snapshotFlow {
                    val info = gridState.layoutInfo
                    val lastVisible = info.visibleItemsInfo.lastOrNull()?.index ?: 0
                    if (lastVisible >= info.totalItemsCount - LOAD_MORE_THRESHOLD) info.totalItemsCount else -1
                }.collect { nearEndCount -> if (nearEndCount >= 0) loadMore() }
            }

            LazyVerticalGrid(
                columns = GridCells.Adaptive(110.dp),
                state = gridState,
                contentPadding = PaddingValues(20.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
                modifier = Modifier.fillMaxSize(),
            ) {
                items(state.results, key = { it.id }) { movie -> MovieCard(movie) }
                if (state.isLoadingMore) {
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        Box(Modifier.fillMaxWidth().padding(8.dp), Alignment.Center) { CircularProgressIndicator() }
                    }
                }
            }
        }
    }
}

private const val LOAD_MORE_THRESHOLD = 6
