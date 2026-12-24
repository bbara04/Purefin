package hu.bbara.purefin.model

import java.time.Instant
import java.util.UUID

data class Movie(
    val id: UUID,
    val libraryId: UUID,
    val title: String,
    val progress: Double?,
    val watched: Boolean,
    val year: String,
    val rating: String,
    val runtime: String,
    val format: String,
    val synopsis: String,
    val imageUrlPrefix: String,
    val cast: List<CastMember>,
    val favorite: Boolean = false,
    val dateAdded: Instant? = null,
    val communityRating: Float? = null,
    val genres: List<String> = emptyList(),
    /** Directors, writers and creators; the role is the job. */
    val crew: List<CastMember> = emptyList(),
    val videoInfo: String? = null,
)
