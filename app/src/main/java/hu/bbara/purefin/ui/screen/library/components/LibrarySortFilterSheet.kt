package hu.bbara.purefin.ui.screen.library.components

import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ArrowDownward
import androidx.compose.material.icons.outlined.ArrowUpward
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.clickable
import androidx.compose.material3.ListItemDefaults
import androidx.compose.ui.unit.dp
import hu.bbara.purefin.R
import hu.bbara.purefin.core.feature.browse.library.LibraryFilter
import hu.bbara.purefin.core.feature.browse.library.LibrarySortOption
import hu.bbara.purefin.core.feature.browse.library.LibrarySortState

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun LibrarySortFilterSheet(
    state: LibrarySortState,
    onSortSelected: (LibrarySortOption) -> Unit,
    onFilterSelected: (LibraryFilter) -> Unit,
    onDismiss: () -> Unit,
    genres: List<String> = emptyList(),
    onGenreToggled: (String) -> Unit = {},
) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(bottom = 16.dp)
        ) {
            Text(
                text = stringResource(R.string.library_sort_by),
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
            )
            LibrarySortOption.entries.forEach { option ->
                val selected = state.sort == option
                ListItem(
                    headlineContent = { Text(stringResource(option.labelRes())) },
                    trailingContent = {
                        if (selected) {
                            Icon(
                                imageVector = if (state.descending) Icons.Outlined.ArrowDownward else Icons.Outlined.ArrowUpward,
                                contentDescription = stringResource(
                                    if (state.descending) R.string.library_sort_descending else R.string.library_sort_ascending
                                ),
                            )
                        }
                    },
                    colors = ListItemDefaults.colors(containerColor = androidx.compose.ui.graphics.Color.Transparent),
                    modifier = Modifier.clickable { onSortSelected(option) }
                )
            }
            Text(
                text = stringResource(R.string.library_show),
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(horizontal = 16.dp)
            ) {
                LibraryFilter.entries.forEach { filter ->
                    FilterChip(
                        selected = state.filter == filter,
                        onClick = { onFilterSelected(filter) },
                        label = { Text(stringResource(filter.labelRes())) },
                    )
                }
            }
            if (genres.isNotEmpty()) {
                Text(
                    text = stringResource(R.string.browse_genres),
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(horizontal = 16.dp)
                ) {
                    genres.forEach { genre ->
                        FilterChip(
                            selected = genre in state.genres,
                            onClick = { onGenreToggled(genre) },
                            label = { Text(genre) },
                        )
                    }
                }
            }
        }
    }
}

private fun LibrarySortOption.labelRes(): Int = when (this) {
    LibrarySortOption.NAME -> R.string.library_sort_name
    LibrarySortOption.DATE_ADDED -> R.string.library_sort_date_added
    LibrarySortOption.RELEASE_YEAR -> R.string.library_sort_release_year
    LibrarySortOption.RATING -> R.string.library_sort_rating
}

private fun LibraryFilter.labelRes(): Int = when (this) {
    LibraryFilter.ALL -> R.string.library_filter_all
    LibraryFilter.UNWATCHED -> R.string.library_filter_unwatched
    LibraryFilter.FAVORITES -> R.string.library_filter_favorites
}
