package hu.bbara.purefin.core.player.offline

import kotlinx.serialization.Serializable

@Serializable
data class PendingPlaybackProgresses(
    val entries: Map<String, PendingPlaybackProgress> = emptyMap()
)

@Serializable
data class PendingPlaybackProgress(
    val itemId: String,
    val positionTicks: Long,
    val runtimeTicks: Long,
    val updatedAt: Long,
)
