package hu.bbara.purefin.data.catalog

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import hu.bbara.purefin.core.data.LocalMediaRepository
import hu.bbara.purefin.core.data.NetworkMonitor
import hu.bbara.purefin.core.data.NextEpisodeResolver
import hu.bbara.purefin.core.data.UserSessionRepository
import hu.bbara.purefin.data.converter.toEpisode
import hu.bbara.purefin.data.jellyfin.client.JellyfinApiClient
import hu.bbara.purefin.model.Episode
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first
import timber.log.Timber
import java.util.UUID
import javax.inject.Inject

class DefaultNextEpisodeResolver @Inject constructor(
    private val jellyfinApiClient: JellyfinApiClient,
    private val localMediaRepository: LocalMediaRepository,
    private val userSessionRepository: UserSessionRepository,
    private val networkMonitor: NetworkMonitor,
    @ApplicationContext private val context: Context,
) : NextEpisodeResolver {

    override suspend fun resolve(seriesId: UUID): Episode? =
        resolveOnServer(seriesId) ?: resolveLocally(seriesId)

    private suspend fun resolveOnServer(seriesId: UUID): Episode? {
        if (!networkMonitor.isOnline.first()) return null
        return orNull("Failed to resolve the next episode of $seriesId on the server") {
            val item = jellyfinApiClient.getSeriesResumeEpisode(seriesId)
                ?: jellyfinApiClient.getSeriesNextUpEpisode(seriesId)
            item?.toEpisode(context, userSessionRepository.serverUrl.first(), fallbackSeriesId = seriesId)
        }
    }

    private suspend fun resolveLocally(seriesId: UUID): Episode? {
        // Best effort: without a connection whatever is already stored is used.
        orNull("Failed to load the episodes of $seriesId") {
            localMediaRepository.loadSeasons(seriesId)
            localMediaRepository.getSeries(seriesId).first()?.seasons?.forEach { season ->
                localMediaRepository.loadSeasonEpisodes(seriesId, season.id)
            }
        }
        val series = localMediaRepository.getSeries(seriesId).first() ?: return null
        // Specials (season 0) come after the regular seasons.
        val episodes = series.allSeasons
            .sortedBy { if (it.index == 0) Int.MAX_VALUE else it.index }
            .flatMap { season -> season.episodes.sortedBy { it.index } }
        return episodes.firstOrNull { !it.watched && (it.progress ?: 0.0) > 0.0 }
            ?: episodes.firstOrNull { !it.watched }
            ?: episodes.firstOrNull()
    }

    private suspend fun <T> orNull(failureMessage: String, block: suspend () -> T): T? =
        try {
            block()
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            Timber.tag(TAG).w(error, failureMessage)
            null
        }

    private companion object {
        const val TAG = "NextEpisodeResolver"
    }
}
