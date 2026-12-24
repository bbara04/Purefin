package hu.bbara.purefin.ui.screen.library.components

import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.FilterAlt
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import hu.bbara.purefin.R
import hu.bbara.purefin.ui.screen.home.components.DefaultTopBar
import hu.bbara.purefin.ui.screen.home.components.DefaultTopBarIconButton

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LibraryTopBar(
    onBack: () -> Unit,
    onFilterClick: () -> Unit,
    onSearchClick: () -> Unit,
    title: String,
    subtitle: String?,
    filterActive: Boolean = false,
    scrollBehavior: TopAppBarScrollBehavior? = null,
) {
    DefaultTopBar(
        scrollBehavior = scrollBehavior,
        withIcon = false,
        title = title,
        subtitle = subtitle,
        leftActions = {
            DefaultTopBarIconButton(
                imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                contentDescription = stringResource(R.string.common_back),
                onClick = onBack,
            )
        },
        rightActions = {
            DefaultTopBarIconButton(
                imageVector = Icons.Outlined.Search,
                contentDescription = stringResource(R.string.browse_search_library),
                onClick = onSearchClick,
            )
            BadgedBox(
                badge = { if (filterActive) Badge() }
            ) {
                DefaultTopBarIconButton(
                    imageVector = Icons.Outlined.FilterAlt,
                    contentDescription = stringResource(R.string.library_filter_title),
                    onClick = onFilterClick,
                )
            }
        }
    )
}
