package hu.bbara.purefin.core.feature.downloads

import hu.bbara.purefin.core.model.EpisodeUiModel
import hu.bbara.purefin.core.model.MovieUiModel
import java.util.UUID

data class DownloadedMovie(
    val media: MovieUiModel,
)

data class DownloadedEpisode(
    val media: EpisodeUiModel,
    /** Episode title with its season/episode label, without the series name. */
    val title: String,
    val isSmart: Boolean,
    /** Size on disk, or null when unknown. */
    val sizeBytes: Long?,
)

/** Downloaded episodes of one series, already in season/episode order. */
data class DownloadedSeries(
    val seriesId: UUID,
    val name: String,
    val episodes: List<DownloadedEpisode>,
)

data class DownloadedContent(
    val movies: List<DownloadedMovie> = emptyList(),
    val series: List<DownloadedSeries> = emptyList(),
) {
    val isEmpty: Boolean get() = movies.isEmpty() && series.isEmpty()
}
