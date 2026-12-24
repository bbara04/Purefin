package hu.bbara.purefin.ui.common.media

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import hu.bbara.purefin.R
import hu.bbara.purefin.core.feature.content.person.PersonMediaState
import hu.bbara.purefin.core.feature.content.person.PersonViewModel
import hu.bbara.purefin.core.image.ArtworkKind
import hu.bbara.purefin.core.image.ImageUrlBuilder
import hu.bbara.purefin.model.CastMember
import hu.bbara.purefin.ui.common.image.PurefinAsyncImage

/**
 * Hosts the person bottom sheet of a detail page. Returns the handler for tapping a person,
 * or null when persons cannot be opened because the page or the device is offline.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun rememberPersonSheet(
    offline: Boolean,
    viewModel: PersonViewModel = hiltViewModel(),
): ((CastMember) -> Unit)? {
    val isOnline by viewModel.isOnline.collectAsStateWithLifecycle()
    var person by remember { mutableStateOf<CastMember?>(null) }
    val selected = person
    val personId = selected?.id

    if (selected != null && personId != null) {
        LaunchedEffect(personId) { viewModel.load(personId) }
        val state by viewModel.media.collectAsStateWithLifecycle()
        ModalBottomSheet(onDismissRequest = { person = null }) {
            PersonSheetContent(
                person = selected,
                state = state,
                onRetry = { viewModel.load(personId) },
                onMovieClick = {
                    person = null
                    viewModel.onMovieClick(it)
                },
                onSeriesClick = {
                    person = null
                    viewModel.onSeriesClick(it)
                },
            )
        }
    }

    return if (offline || !isOnline) null else { member -> person = member }
}

@Composable
private fun PersonSheetContent(
    person: CastMember,
    state: PersonMediaState,
    onRetry: () -> Unit,
    onMovieClick: (java.util.UUID) -> Unit,
    onSeriesClick: (java.util.UUID) -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = person.name,
            style = MaterialTheme.typography.titleLarge,
            modifier = Modifier
                .padding(horizontal = 16.dp)
                .semantics { heading() }
        )
        if (person.role.isNotBlank()) {
            Text(
                text = person.role,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 16.dp)
            )
        }
        val messageModifier = Modifier
            .align(Alignment.CenterHorizontally)
            .padding(24.dp)
        when (state) {
            PersonMediaState.Loading -> CircularProgressIndicator(modifier = messageModifier)
            PersonMediaState.Failed -> {
                Text(
                    text = stringResource(R.string.details_person_failed),
                    modifier = messageModifier
                )
                TextButton(
                    onClick = onRetry,
                    modifier = Modifier.align(Alignment.CenterHorizontally)
                ) {
                    Text(stringResource(R.string.common_retry))
                }
            }
            is PersonMediaState.Loaded -> {
                val (movies, series) = state.media
                if (movies.isEmpty() && series.isEmpty()) {
                    Text(
                        text = stringResource(R.string.details_person_empty),
                        modifier = messageModifier
                    )
                } else {
                    LazyColumn {
                        if (movies.isNotEmpty()) {
                            item { PersonSectionTitle(stringResource(R.string.details_person_movies)) }
                            items(movies, key = { it.id }) { movie ->
                                PersonTitleItem(
                                    title = movie.title,
                                    year = movie.year,
                                    imageUrlPrefix = movie.imageUrlPrefix,
                                    onClick = { onMovieClick(movie.id) }
                                )
                            }
                        }
                        if (series.isNotEmpty()) {
                            item { PersonSectionTitle(stringResource(R.string.details_person_series)) }
                            items(series, key = { it.id }) { show ->
                                PersonTitleItem(
                                    title = show.name,
                                    year = show.year,
                                    imageUrlPrefix = show.imageUrlPrefix,
                                    onClick = { onSeriesClick(show.id) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PersonSectionTitle(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.titleMedium,
        modifier = Modifier
            .padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 4.dp)
            .semantics { heading() }
    )
}

@Composable
private fun PersonTitleItem(
    title: String,
    year: String,
    imageUrlPrefix: String,
    onClick: () -> Unit,
) {
    ListItem(
        headlineContent = { Text(title) },
        supportingContent = year.takeIf { it.isNotBlank() }?.let { { Text(it) } },
        leadingContent = {
            PurefinAsyncImage(
                model = ImageUrlBuilder.finishImageUrl(imageUrlPrefix, ArtworkKind.PRIMARY),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .width(48.dp)
                    .height(72.dp)
                    .clip(RoundedCornerShape(8.dp))
            )
        },
        colors = ListItemDefaults.colors(containerColor = androidx.compose.ui.graphics.Color.Transparent),
        modifier = Modifier.clickable(role = Role.Button, onClick = onClick)
    )
}

/** Localized label of a crew role; the data layer provides English identifiers joined with ", ". */
@Composable
fun crewRoleLabel(role: String): String {
    val director = stringResource(R.string.details_role_director)
    val writer = stringResource(R.string.details_role_writer)
    val creator = stringResource(R.string.details_role_creator)
    return role.split(", ").joinToString(", ") {
        when (it) {
            "Director" -> director
            "Writer" -> writer
            "Creator" -> creator
            else -> it
        }
    }
}
