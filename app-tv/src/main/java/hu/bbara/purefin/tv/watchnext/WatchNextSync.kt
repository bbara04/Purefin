package hu.bbara.purefin.tv.watchnext

import android.content.ContentResolver
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.tvprovider.media.tv.TvContractCompat
import androidx.tvprovider.media.tv.WatchNextProgram
import dagger.hilt.android.qualifiers.ApplicationContext
import hu.bbara.purefin.core.Online
import hu.bbara.purefin.core.data.HomeRepository
import hu.bbara.purefin.core.data.LocalMediaRepository
import hu.bbara.purefin.core.data.UserSessionRepository
import hu.bbara.purefin.core.image.ArtworkKind
import hu.bbara.purefin.core.image.ImageUrlBuilder
import hu.bbara.purefin.model.Episode
import hu.bbara.purefin.model.Media
import hu.bbara.purefin.model.Movie
import hu.bbara.purefin.tv.TvActivity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.launch
import timber.log.Timber
import java.util.UUID
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Mirrors Continue Watching and Next Up into the Android TV home screen "Watch Next" row.
 */
@Singleton
class WatchNextSync @Inject constructor(
    @ApplicationContext private val context: Context,
    private val userSessionRepository: UserSessionRepository,
    private val homeRepository: HomeRepository,
    @Online private val localMediaRepository: LocalMediaRepository,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var started = false

    // Cold start publishes empty lists before the cache/network load finishes. An empty
    // snapshot is only trusted after we have seen content in this process, so the row is
    // never wiped just because the home data has not been loaded yet.
    private var hasSeenContent = false

    @OptIn(FlowPreview::class)
    @Synchronized
    fun start() {
        if (started || Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        started = true
        scope.launch {
            combine(
                userSessionRepository.isLoggedIn,
                homeRepository.continueWatching,
                homeRepository.nextUp,
            ) { loggedIn, continueWatching, nextUp -> Triple(loggedIn, continueWatching, nextUp) }
                .debounce(DEBOUNCE_MILLIS)
                .collect { (loggedIn, continueWatching, nextUp) ->
                    try {
                        sync(loggedIn, continueWatching, nextUp)
                    } catch (error: CancellationException) {
                        throw error
                    } catch (error: Exception) {
                        Timber.tag(TAG).w(error, "Watch Next sync failed")
                    }
                }
        }
    }

    private fun sync(loggedIn: Boolean, continueWatching: List<Media>, nextUp: List<Media>) {
        val resolver = context.contentResolver
        if (!loggedIn) {
            hasSeenContent = false
            queryExisting(resolver).forEach { delete(resolver, it) }
            return
        }
        if (continueWatching.isEmpty() && nextUp.isEmpty() && !hasSeenContent) return
        hasSeenContent = true

        val desired = LinkedHashMap<String, WatchNextProgram>()
        val now = System.currentTimeMillis()
        continueWatching.forEachIndexed { index, media ->
            buildProgram(media, TvContractCompat.WatchNextPrograms.WATCH_NEXT_TYPE_CONTINUE, now - index)
                ?.let { desired.putIfAbsent(media.id.toString(), it) }
        }
        nextUp.forEachIndexed { index, media ->
            buildProgram(media, TvContractCompat.WatchNextPrograms.WATCH_NEXT_TYPE_NEXT, now - index)
                ?.let { desired.putIfAbsent(media.id.toString(), it) }
        }
        // Items still listed but whose details are not resolvable yet must not be deleted.
        val listedIds = (continueWatching + nextUp).map { it.id.toString() }.toSet()

        val existing = queryExisting(resolver).groupBy { it.internalProviderId }
        existing.forEach { (providerId, rows) ->
            // Extra duplicates are always removed.
            rows.drop(1).forEach { delete(resolver, it) }
            if (providerId !in listedIds) delete(resolver, rows.first())
        }
        desired.forEach { (providerId, program) ->
            val current = existing[providerId]?.firstOrNull()
            when {
                // The user dismissed it from the row; leave it alone while it is still listed.
                current != null && !current.isBrowsable -> Unit
                current != null -> update(resolver, current, program)
                else -> insert(resolver, program)
            }
        }
    }

    private fun buildProgram(media: Media, watchNextType: Int, engagementTime: Long): WatchNextProgram? {
        val builder = WatchNextProgram.Builder()
            .setWatchNextType(watchNextType)
            .setInternalProviderId(media.id.toString())
            .setLastEngagementTimeUtcMillis(engagementTime)
        val progress: Double?
        val runtime: String
        when (media) {
            is Media.MovieMedia -> {
                val movie = localMediaRepository.movies.value[media.movieId] ?: return null
                progress = movie.progress
                runtime = movie.runtime
                applyMovie(builder, movie)
            }
            is Media.EpisodeMedia -> {
                val episode = localMediaRepository.episodes.value[media.episodeId] ?: return null
                progress = episode.progress
                runtime = episode.runtime
                applyEpisode(builder, episode)
            }
            else -> return null
        }
        val durationMillis = parseRuntimeMillis(runtime)
        if (durationMillis > 0) {
            builder.setDurationMillis(durationMillis.toInt())
            if (watchNextType == TvContractCompat.WatchNextPrograms.WATCH_NEXT_TYPE_CONTINUE && progress != null && progress > 0) {
                builder.setLastPlaybackPositionMillis((durationMillis * progress / 100.0).toInt())
            }
        }
        builder.setIntentUri(playbackUri(media.id))
        return builder.build()
    }

    private fun applyMovie(builder: WatchNextProgram.Builder, movie: Movie) {
        builder.setType(TvContractCompat.PreviewPrograms.TYPE_MOVIE)
            .setTitle(movie.title)
            .setDescription(movie.synopsis)
            .setPosterArtAspectRatio(TvContractCompat.PreviewPrograms.ASPECT_RATIO_2_3)
        posterUri(movie.imageUrlPrefix)?.let { builder.setPosterArtUri(it) }
    }

    private fun applyEpisode(builder: WatchNextProgram.Builder, episode: Episode) {
        builder.setType(TvContractCompat.PreviewPrograms.TYPE_TV_EPISODE)
            .setTitle(episode.seriesName)
            .setEpisodeTitle(episode.title)
            .setSeasonNumber(episode.seasonIndex)
            .setEpisodeNumber(episode.index)
            .setDescription(episode.synopsis)
            .setPosterArtAspectRatio(TvContractCompat.PreviewPrograms.ASPECT_RATIO_16_9)
        posterUri(episode.imageUrlPrefix)?.let { builder.setPosterArtUri(it) }
    }

    private fun posterUri(imageUrlPrefix: String): Uri? =
        ImageUrlBuilder.finishImageUrl(imageUrlPrefix, ArtworkKind.PRIMARY)
            .takeIf { it.isNotEmpty() }
            ?.let { Uri.parse(it) }

    private fun playbackUri(mediaId: UUID): Uri {
        val intent = Intent(context, TvActivity::class.java)
            .putExtra(EXTRA_MEDIA_ID, mediaId.toString())
        return Uri.parse(intent.toUri(Intent.URI_INTENT_SCHEME))
    }

    /** Parses the display runtime produced by the converter, e.g. "1h 30m" or "45m". */
    private fun parseRuntimeMillis(runtime: String): Long {
        val match = RUNTIME_REGEX.matchEntire(runtime.trim()) ?: return 0L
        val hours = match.groupValues[1].toLongOrNull() ?: 0L
        val minutes = match.groupValues[2].toLongOrNull() ?: 0L
        return TimeUnit.HOURS.toMillis(hours) + TimeUnit.MINUTES.toMillis(minutes)
    }

    private fun queryExisting(resolver: ContentResolver): List<WatchNextProgram> {
        val programs = mutableListOf<WatchNextProgram>()
        resolver.query(
            TvContractCompat.WatchNextPrograms.CONTENT_URI,
            WatchNextProgram.PROJECTION,
            null,
            null,
            null
        )?.use { cursor ->
            while (cursor.moveToNext()) {
                programs += WatchNextProgram.fromCursor(cursor)
            }
        }
        return programs
    }

    private fun insert(resolver: ContentResolver, program: WatchNextProgram) {
        resolver.insert(TvContractCompat.WatchNextPrograms.CONTENT_URI, program.toContentValues())
    }

    private fun update(resolver: ContentResolver, current: WatchNextProgram, program: WatchNextProgram) {
        val changed = current.watchNextType != program.watchNextType ||
            current.lastPlaybackPositionMillis != program.lastPlaybackPositionMillis
        val values = program.toContentValues()
        if (!changed) {
            values.remove(TvContractCompat.WatchNextPrograms.COLUMN_LAST_ENGAGEMENT_TIME_UTC_MILLIS)
        }
        resolver.update(TvContractCompat.buildWatchNextProgramUri(current.id), values, null, null)
    }

    private fun delete(resolver: ContentResolver, program: WatchNextProgram) {
        resolver.delete(TvContractCompat.buildWatchNextProgramUri(program.id), null, null)
    }

    companion object {
        const val EXTRA_MEDIA_ID = "purefin.watchnext.mediaId"
        private const val TAG = "WatchNextSync"
        private const val DEBOUNCE_MILLIS = 2_000L
        private val RUNTIME_REGEX = Regex("""(?:(\d+)h\s*)?(?:(\d+)m)?""")
    }
}
