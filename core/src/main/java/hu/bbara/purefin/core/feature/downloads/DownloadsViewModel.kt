package hu.bbara.purefin.core.feature.downloads

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import hu.bbara.purefin.core.Offline
import hu.bbara.purefin.core.data.LocalMediaRepository
import hu.bbara.purefin.core.data.SmartDownloadStore
import hu.bbara.purefin.core.download.MediaDownloadController
import hu.bbara.purefin.core.image.ArtworkKind
import hu.bbara.purefin.core.image.ImageUrlBuilder
import hu.bbara.purefin.core.model.EpisodeUiModel
import hu.bbara.purefin.core.model.MediaUiModel
import hu.bbara.purefin.core.model.MovieUiModel
import hu.bbara.purefin.core.model.SeriesUiModel
import hu.bbara.purefin.core.navigation.EpisodeDto
import hu.bbara.purefin.core.navigation.MovieDto
import hu.bbara.purefin.core.navigation.NavigationManager
import hu.bbara.purefin.core.navigation.Route
import hu.bbara.purefin.core.navigation.SeriesDto
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.UUID
import javax.inject.Inject

@HiltViewModel
class DownloadsViewModel @Inject constructor(
    @param:Offline private val offlineCatalogReader: LocalMediaRepository,
    private val navigationManager: NavigationManager,
    private val downloadManager: MediaDownloadController,
    private val smartDownloadStore: SmartDownloadStore,
) : ViewModel() {

    fun onMovieSelected(movieId: UUID) {
        navigationManager.navigate(
            Route.MovieRoute(
                MovieDto(id = movieId, offline = true)
        ))
    }

    fun onEpisodeSelected(episode: EpisodeUiModel) {
        navigationManager.navigate(
            Route.EpisodeRoute(
                EpisodeDto(
                    id = episode.id,
                    seasonId = episode.seasonId,
                    seriesId = episode.seriesId,
                    offline = true,
                )
            )
        )
    }

    fun onSeriesSelected(seriesId: UUID) {
        viewModelScope.launch {
            navigationManager.navigate(
                Route.SeriesRoute(
                    SeriesDto(id = seriesId, offline = true)
            ))
        }
    }

    // Shared polling source: contentId → progress (0–100f). Starts when UI is subscribed.
    private val activeDownloadsMap = downloadManager.observeActiveDownloads()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyMap())

    /** Downloaded movies, and downloaded episodes grouped by series in season/episode order. */
    val downloads = combine(
        offlineCatalogReader.movies,
        offlineCatalogReader.series,
        offlineCatalogReader.episodes,
        activeDownloadsMap,
    ) { movies, series, episodes, inProgress ->
        val downloadedEpisodes = episodes.values.filter { it.id.toString() !in inProgress }
        DownloadedContent(
            movies = movies.values
                .filter { it.id.toString() !in inProgress }
                .sortedBy { it.title }
                .map { DownloadedMovie(media = MovieUiModel(it)) },
            series = downloadedEpisodes
                .groupBy { it.seriesId }
                .map { (seriesId, seriesEpisodes) ->
                    val smartIds = smartDownloadStore.getSmartEpisodeIds(seriesId)
                    DownloadedSeries(
                        seriesId = seriesId,
                        name = series[seriesId]?.name ?: seriesEpisodes.first().seriesName,
                        episodes = seriesEpisodes
                            .sortedWith(compareBy({ it.seasonIndex }, { it.index }))
                            .map {
                                DownloadedEpisode(
                                    media = EpisodeUiModel(it),
                                    title = "S${it.seasonIndex.toString().padStart(2, '0')}xE${it.index.toString().padStart(2, '0')} : ${it.title}",
                                    isSmart = it.id in smartIds,
                                    sizeBytes = downloadManager.getDownloadedBytes(it.id.toString()),
                                )
                            }
                    )
                }
                .sortedBy { it.name },
        )
    }

    /** Series with smart downloads enabled. */
    val smartDownloadSeries = downloadManager.observeSmartDownloadSeries()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /** Bytes used by downloads and free space on the device; null until first measured. */
    val storageUsage = downloadManager.observeStorageUsage()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun disableSmartDownload(seriesId: UUID, deleteEpisodes: Boolean) {
        viewModelScope.launch {
            downloadManager.disableSmartDownload(seriesId, deleteEpisodes)
        }
    }

    /** Items currently being downloaded with their progress. */
    val activeDownloads = combine(
        activeDownloadsMap,
        offlineCatalogReader.movies,
        offlineCatalogReader.episodes,
        offlineCatalogReader.series
    ) { inProgress, movies, episodes, seriesMap ->
        inProgress.mapNotNull { (contentId, progress) ->
            val id = try { UUID.fromString(contentId) } catch (e: Exception) { return@mapNotNull null }
            val movie = movies[id]
            if (movie != null) {
                ActiveDownloadItem(
                    contentId = contentId,
                    title = movie.title,
                    subtitle = "",
                    imageUrl = ImageUrlBuilder.finishImageUrl(movie.imageUrlPrefix, ArtworkKind.PRIMARY),
                    progress = progress
                )
            } else {
                val episode = episodes[id]
                episode?.let {
                    ActiveDownloadItem(
                        contentId = contentId,
                        title = it.title,
                        subtitle = seriesMap[it.seriesId]?.name ?: "",
                        imageUrl = ImageUrlBuilder.finishImageUrl(it.imageUrlPrefix, ArtworkKind.PRIMARY),
                        progress = progress
                    )
                }
            }
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun cancelDownload(contentId: String) {
        viewModelScope.launch {
            val id = try {
                UUID.fromString(contentId)
            } catch (e: Exception) {
                return@launch
            }
            if (offlineCatalogReader.episodes.value.containsKey(id)) {
                downloadManager.cancelEpisodeDownload(id)
            } else {
                downloadManager.cancelDownload(id)
            }
        }
    }

    /** Deletes a downloaded movie, or every downloaded episode of a series. */
    fun removeDownload(media: MediaUiModel) {
        viewModelScope.launch {
            when (media) {
                is MovieUiModel -> downloadManager.cancelDownload(media.id)
                is SeriesUiModel -> downloadManager.deleteSmartDownloads(media.id)
                is EpisodeUiModel -> downloadManager.cancelEpisodeDownload(media.id)
            }
        }
    }
}
