package hu.bbara.purefin.model

import java.util.UUID

data class CastMember(
    val name: String,
    val role: String,
    val imageUrl: String?,
    /** Jellyfin person id. */
    val id: UUID? = null,
)
