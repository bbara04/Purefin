package hu.bbara.purefin.core.navigation

import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.Serializable

@Serializable
sealed interface Route : NavKey {
    @Serializable
    data object Home : Route

    @Serializable
    data object HomeSearchRoute : Route

    @Serializable
    data class MovieRoute(val item: MovieDto) : Route

    @Serializable
    data class SeriesRoute(val item: SeriesDto) : Route

    @Serializable
    data class EpisodeRoute(val item: EpisodeDto) : Route

    @Serializable
    data class LibraryRoute(val library: LibraryDto) : Route

    @Serializable
    data object LoginRoute : Route

    @Serializable
    data object SettingsRoute : Route

    @Serializable
    data object CastControlsRoute : Route

    @Serializable
    data class PlayerRoute(
        val mediaId: String,
        val startFromBeginning: Boolean = false,
    ) : Route
}
