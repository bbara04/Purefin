package hu.bbara.purefin.data.converter

import hu.bbara.purefin.core.image.ArtworkKind
import hu.bbara.purefin.core.image.ImageUrlBuilder
import hu.bbara.purefin.model.CastMember
import hu.bbara.purefin.model.Episode
import hu.bbara.purefin.model.Genre
import hu.bbara.purefin.model.Library
import hu.bbara.purefin.model.LibraryKind
import hu.bbara.purefin.model.Movie
import hu.bbara.purefin.model.Season
import hu.bbara.purefin.model.Series
import hu.bbara.purefin.model.uncategorizedSeasonId
import hu.bbara.purefin.model.UNCATEGORIZED_SERIES_ID
import org.jellyfin.sdk.model.api.BaseItemDto
import org.jellyfin.sdk.model.api.CollectionType
import org.jellyfin.sdk.model.api.PersonKind
import timber.log.Timber
import java.time.LocalDateTime
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.UUID
import java.util.concurrent.TimeUnit

fun BaseItemDto.toLibrary(serverUrl: String): Library? {
    return when (collectionType) {
        CollectionType.MOVIES -> Library(
            id = id,
            name = name ?: "Unknown",
            posterUrl = ImageUrlBuilder.toImageUrl(
                url = serverUrl,
                itemId = id,
                artworkKind = ArtworkKind.PRIMARY
            ),
            type = LibraryKind.MOVIES,
            size = childCount ?: 0,
            movies = emptyList(),
        )
        CollectionType.TVSHOWS -> Library(
            id = id,
            name = name ?: "Unknown",
            posterUrl = ImageUrlBuilder.toImageUrl(
                url = serverUrl,
                itemId = id,
                artworkKind = ArtworkKind.PRIMARY
            ),
            type = LibraryKind.SERIES,
            size = childCount ?: 0,
            series = emptyList(),
        )
        else -> {
            // Jellyfin servers can return other top-level views (e.g. boxsets,
            // music, photos, live TV) that this app does not surface on the
            // home dashboard. Skip them so a single unsupported view does
            // not abort the whole refresh and leave the user with an empty
            // home screen.
            Timber.tag(TAG).w("Skipping unsupported library type: $collectionType")
            null
        }
    }
}

private const val TAG = "BaseItemDtoConverter"

fun BaseItemDto.toMovie(serverUrl: String): Movie? {
    val libraryId = parentId ?: run {
        Timber.tag(TAG).w("Skipping movie without parentId: $id")
        return null
    }
    return Movie(
        id = id,
        libraryId = libraryId,
        title = name ?: "Unknown title",
        progress = userData?.playedPercentage,
        watched = userData?.played ?: false,
        year = productionYear?.toString() ?: premiereDate?.year?.toString().orEmpty(),
        rating = officialRating ?: "NR",
        runtime = formatRuntime(runTimeTicks),
        synopsis = overview ?: "No synopsis available",
        format = container?.uppercase() ?: "VIDEO",
        imageUrlPrefix = ImageUrlBuilder.toPrefixImageUrl(url = serverUrl, itemId = id),
        cast = toCastMembers(serverUrl),
        favorite = userData?.isFavorite == true,
        dateAdded = dateCreated?.toInstant(ZoneOffset.UTC),
        communityRating = communityRating,
    )
}

fun BaseItemDto.toSeries(serverUrl: String): Series? {
    val libraryId = parentId ?: run {
        Timber.tag(TAG).w("Skipping series without parentId: $id")
        return null
    }
    return Series(
        id = id,
        libraryId = libraryId,
        name = name ?: "Unknown",
        synopsis = overview ?: "No synopsis available",
        year = productionYear?.toString() ?: premiereDate?.year?.toString().orEmpty(),
        imageUrlPrefix = ImageUrlBuilder.toPrefixImageUrl(url = serverUrl, itemId = id),
        unwatchedEpisodeCount = userData?.unplayedItemCount ?: 0,
        seasonCount = childCount ?: 0,
        seasons = emptyList(),
        cast = toCastMembers(serverUrl),
        favorite = userData?.isFavorite == true,
        dateAdded = dateCreated?.toInstant(ZoneOffset.UTC),
        communityRating = communityRating,
    )
}

fun BaseItemDto.toSeason(): Season? {
    val resolvedSeriesId = seriesId ?: run {
        Timber.tag(TAG).w("Skipping season without seriesId: $id")
        return null
    }
    return Season(
        id = id,
        seriesId = resolvedSeriesId,
        name = name ?: "Unknown",
        index = indexNumber ?: 0,
        unwatchedEpisodeCount = userData?.unplayedItemCount ?: 0,
        episodeCount = childCount ?: 0,
        episodes = emptyList(),
    )
}

/**
 * An episode is considered "uncategorized" when it is missing any of the
 * identity/season fields required to place it under a real season. Missing
 * watch data ([userData]) is intentionally NOT a trigger — it is defaulted
 * so the episode can still appear under its real season.
 */
fun BaseItemDto.isUncategorizedEpisode(): Boolean =
    parentId == null || seriesId == null || seriesName == null ||
        parentIndexNumber == null || indexNumber == null

fun BaseItemDto.toEpisode(
    serverUrl: String,
    fallbackSeriesId: UUID? = null,
    fallbackSeriesName: String? = null,
): Episode {
    val releaseDate = formatReleaseDate(premiereDate, productionYear)
    val imageUrlPrefix = id?.let { itemId ->
        ImageUrlBuilder.toPrefixImageUrl(url = serverUrl, itemId = itemId)
    } ?: ""
    val resolvedSeriesId = seriesId ?: fallbackSeriesId ?: UNCATEGORIZED_SERIES_ID
    return Episode(
        id = id ?: error("Episode without id"),
        seriesId = resolvedSeriesId,
        seriesName = seriesName ?: fallbackSeriesName ?: "Unknown",
        seasonId = parentId ?: uncategorizedSeasonId(resolvedSeriesId),
        seasonIndex = parentIndexNumber ?: 0,
        title = name ?: "Unknown title",
        index = indexNumber ?: 0,
        releaseDate = releaseDate,
        rating = officialRating ?: "NR",
        runtime = formatRuntime(runTimeTicks),
        progress = userData?.playedPercentage,
        watched = userData?.played ?: false,
        format = container?.uppercase() ?: "VIDEO",
        synopsis = overview ?: "No synopsis available.",
        imageUrlPrefix = imageUrlPrefix,
        cast = toCastMembers(serverUrl),
        favorite = userData?.isFavorite == true,
    )
}

private fun BaseItemDto.toCastMembers(serverUrl: String): List<CastMember> =
    people.orEmpty()
        .filter { it.type == PersonKind.ACTOR }
        .mapNotNull { person ->
            val personName = person.name ?: return@mapNotNull null
            CastMember(
                name = personName,
                role = person.role.orEmpty(),
                imageUrl = person.primaryImageTag?.let {
                    ImageUrlBuilder.toImageUrl(serverUrl, person.id, ArtworkKind.PRIMARY)
                },
            )
        }

fun BaseItemDto.toGenre() : Genre {
    return Genre(
        name = name ?: "Unknown"
    )
}

fun formatReleaseDate(date: LocalDateTime?, fallbackYear: Int?): String {
    if (date == null) {
        return fallbackYear?.toString() ?: "—"
    }
    val formatter = DateTimeFormatter.ofPattern("MMM d, yyyy", Locale.getDefault())
    return date.toLocalDate().format(formatter)
}

private fun formatRuntime(ticks: Long?): String {
    if (ticks == null || ticks <= 0) return "—"
    val totalSeconds = ticks / 10_000_000
    val hours = TimeUnit.SECONDS.toHours(totalSeconds)
    val minutes = TimeUnit.SECONDS.toMinutes(totalSeconds) % 60
    return if (hours > 0) "${hours}h ${minutes}m" else "${minutes}m"
}
