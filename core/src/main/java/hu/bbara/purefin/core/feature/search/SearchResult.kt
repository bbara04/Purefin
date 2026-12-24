package hu.bbara.purefin.core.feature.search

import hu.bbara.purefin.model.MediaKind
import hu.bbara.purefin.model.Movie
import hu.bbara.purefin.model.Series
import java.util.UUID

data class SearchResult(
    val id: UUID,
    val title: String,
    val posterUrl: String,
    val type: MediaKind,
    val year: String = "",
    val watched: Boolean = false,
    val unwatchedCount: Int = 0,
    val progress: Float? = null,
) {
    companion object {
        fun create(movie: Movie, imageUrl: String): SearchResult {
            return SearchResult(
                id = movie.id,
                title = movie.title,
                posterUrl = imageUrl,
                type = MediaKind.MOVIE,
                year = movie.year,
                watched = movie.watched,
                progress = movie.progress?.let { it.toFloat() / 100f },
            )
        }

        fun create(series: Series, imageUrl: String): SearchResult {
            return SearchResult(
                id = series.id,
                title = series.name,
                posterUrl = imageUrl,
                type = MediaKind.SERIES,
                year = series.year,
                watched = series.unwatchedEpisodeCount == 0,
                unwatchedCount = series.unwatchedEpisodeCount,
            )
        }
    }
}
