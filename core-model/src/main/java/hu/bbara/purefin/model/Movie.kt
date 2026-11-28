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
)
