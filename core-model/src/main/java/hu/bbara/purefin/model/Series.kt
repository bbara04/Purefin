package hu.bbara.purefin.model

import java.time.Instant
import java.util.UUID

/** Pre-v15 shared id of the synthetic uncategorized season; only kept for the DB migration. */
val LEGACY_UNCATEGORIZED_SEASON_ID: UUID = UUID.fromString("c0ffee00-0000-0000-0000-000000000000")
val UNCATEGORIZED_SERIES_ID: UUID = UUID.fromString("c0ffee00-0000-0000-0000-000000000001")
const val UNCATEGORIZED_LABEL: String = "Uncategorized"

fun uncategorizedSeasonId(seriesId: UUID): UUID =
    UUID.nameUUIDFromBytes("purefin-uncategorized-season:$seriesId".toByteArray())

fun isUncategorizedSeason(seasonId: UUID, seriesId: UUID): Boolean =
    seasonId == uncategorizedSeasonId(seriesId)

data class Series(
    val id: UUID,
    val libraryId: UUID,
    val name: String,
    val synopsis: String,
    val year: String,
    val imageUrlPrefix: String,
    val unwatchedEpisodeCount: Int,
    val seasonCount: Int,
    val seasons: List<Season>,
    val uncategorizedEpisodes: List<Episode> = emptyList(),
    val cast: List<CastMember>,
    val favorite: Boolean = false,
    val dateAdded: Instant? = null,
    val communityRating: Float? = null,
    val genres: List<String> = emptyList(),
    /** Directors, writers and creators; the role is the job. */
    val crew: List<CastMember> = emptyList(),
) {

    /**
     * Real seasons plus a synthetic "Uncategorized" season appended at the end
     * when [uncategorizedEpisodes] is non-empty. Used by the UI for the season
     * tab list so uncategorized episodes are selectable like any other season.
     */
    val allSeasons: List<Season>
        get() = if (uncategorizedEpisodes.isEmpty()) {
            seasons
        } else {
            seasons + Season(
                id = uncategorizedSeasonId(id),
                seriesId = id,
                name = UNCATEGORIZED_LABEL,
                index = 0,
                unwatchedEpisodeCount = uncategorizedEpisodes.count { !it.watched },
                episodeCount = uncategorizedEpisodes.size,
                episodes = uncategorizedEpisodes,
            )
        }
}
