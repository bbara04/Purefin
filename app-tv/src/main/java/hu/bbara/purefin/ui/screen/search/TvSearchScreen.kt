package hu.bbara.purefin.ui.screen.search

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.OutlinedTextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.tv.material3.FilterChip
import androidx.tv.material3.Icon
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import hu.bbara.purefin.core.feature.search.SearchResult
import hu.bbara.purefin.core.feature.search.SearchViewModel
import hu.bbara.purefin.tv.R
import hu.bbara.purefin.ui.common.image.PurefinAsyncImage
import kotlinx.coroutines.delay
import androidx.compose.material3.MaterialTheme as Material3Theme

private const val SearchDebounceMillis = 300L

@Composable
fun TvSearchScreen(
    modifier: Modifier = Modifier,
    viewModel: SearchViewModel = hiltViewModel()
) {
    val searchResults by viewModel.searchResult.collectAsStateWithLifecycle()
    val genres by viewModel.genres.collectAsStateWithLifecycle()
    var query by rememberSaveable { mutableStateOf("") }
    var selectedGenreNames by rememberSaveable { mutableStateOf(emptySet<String>()) }

    LaunchedEffect(query) {
        delay(SearchDebounceMillis)
        viewModel.search(query)
    }

    TvSearchContent(
        query = query,
        onQueryChange = { query = it },
        searchResults = searchResults,
        genreNames = genres.map { it.name }.sorted(),
        selectedGenreNames = selectedGenreNames,
        onGenreToggled = { name ->
            selectedGenreNames = if (name in selectedGenreNames) {
                selectedGenreNames - name
            } else {
                selectedGenreNames + name
            }
            viewModel.setSelectedGenres(selectedGenreNames)
        },
        onResultClick = viewModel::onSearchResultSelected,
        modifier = modifier
    )
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
private fun TvSearchContent(
    query: String,
    onQueryChange: (String) -> Unit,
    searchResults: List<SearchResult>,
    genreNames: List<String>,
    selectedGenreNames: Set<String>,
    onGenreToggled: (String) -> Unit,
    onResultClick: (SearchResult) -> Unit,
    modifier: Modifier = Modifier
) {
    val hasFilter = query.isNotBlank() || selectedGenreNames.isNotEmpty()

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
    ) {
        OutlinedTextField(
            value = query,
            onValueChange = onQueryChange,
            singleLine = true,
            placeholder = { Text(stringResource(R.string.tv_search_placeholder)) },
            leadingIcon = {
                Icon(imageVector = Icons.Outlined.Search, contentDescription = null)
            },
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { onQueryChange(query) }),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp)
        )
        if (genreNames.isNotEmpty()) {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.focusGroup()
            ) {
                items(genreNames) { name ->
                    FilterChip(
                        selected = name in selectedGenreNames,
                        onClick = { onGenreToggled(name) }
                    ) {
                        Text(name)
                    }
                }
            }
        }
        if (searchResults.isEmpty()) {
            Text(
                text = stringResource(
                    if (hasFilter) R.string.tv_search_no_results else R.string.tv_search_idle
                ),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.padding(16.dp)
            )
        } else {
            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 180.dp),
                contentPadding = PaddingValues(16.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
                modifier = Modifier.focusGroup()
            ) {
                items(searchResults, key = { it.id }) { result ->
                    TvSearchResultCard(
                        result = result,
                        onClick = { onResultClick(result) }
                    )
                }
            }
        }
    }
}

@Composable
private fun TvSearchResultCard(
    result: SearchResult,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val scheme = Material3Theme.colorScheme
    val shape = RoundedCornerShape(14.dp)
    var isFocused by remember { mutableStateOf(false) }

    Column(modifier = modifier.width(160.dp)) {
        PurefinAsyncImage(
            model = result.posterUrl,
            contentDescription = result.title,
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(2f / 3f)
                .clip(shape)
                .border(
                    width = if (isFocused) 2.dp else 1.dp,
                    color = if (isFocused) scheme.primary else scheme.outlineVariant.copy(alpha = 0.3f),
                    shape = shape
                )
                .onFocusChanged { isFocused = it.isFocused }
                .clickable(onClick = onClick),
            contentScale = ContentScale.Crop
        )
        Text(
            text = result.title,
            color = scheme.onBackground,
            style = MaterialTheme.typography.bodySmall,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 8.dp, start = 4.dp, end = 4.dp)
        )
    }
}
