package hu.bbara.purefin.core.download

import android.content.Context
import android.os.StatFs
import androidx.annotation.OptIn
import androidx.core.net.toUri
import androidx.media3.common.MediaItem
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.offline.Download
import androidx.media3.exoplayer.offline.DownloadManager
import androidx.media3.exoplayer.offline.DownloadRequest
import dagger.hilt.android.qualifiers.ApplicationContext
import hu.bbara.purefin.core.data.DownloadMediaSourceResolver
import hu.bbara.purefin.core.data.EpisodeDownloadSource
import hu.bbara.purefin.core.data.OfflineMediaManager
import hu.bbara.purefin.core.data.SmartDownloadSeries
import hu.bbara.purefin.core.data.SmartDownloadStore
import hu.bbara.purefin.core.settings.SettingsOptions
import hu.bbara.purefin.core.settings.SettingsRepository
import hu.bbara.purefin.core.settings.SmartDownloadDeleteWatchedPolicy
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.transformLatest
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import timber.log.Timber
import java.time.Duration
import java.time.Instant
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton

@OptIn(UnstableApi::class)
@Singleton
class MediaDownloadManager @Inject constructor(
    @ApplicationContext private val context: Context,
    private val downloadManager: DownloadManager,
    private val downloadMediaSourceResolver: DownloadMediaSourceResolver,
    private val offlineMediaManager: OfflineMediaManager,
    private val smartDownloadStore: SmartDownloadStore,
    private val settingsRepository: SettingsRepository,
    private val subtitleDownloader: SubtitleDownloader,
) : MediaDownloadController {

    private val stateFlows = ConcurrentHashMap<String, MutableStateFlow<DownloadState>>()

    init {
        downloadManager.resumeDownloads()

        downloadManager.addListener(object : DownloadManager.Listener {
            override fun onDownloadChanged(
                manager: DownloadManager,
                download: Download,
                finalException: Exception?
            ) {
                val contentId = download.request.id
                val state = download.toDownloadState()
                Timber.tag(TAG).d("Download changed: $contentId -> $state (${download.percentDownloaded}%)")
                if (finalException != null) {
                    Timber.tag(TAG).e(finalException, "Download exception for $contentId")
                }
                getOrCreateStateFlow(contentId).value = state
            }

            override fun onDownloadRemoved(manager: DownloadManager, download: Download) {
                val contentId = download.request.id
                Timber.tag(TAG).d("Download removed: $contentId")
                getOrCreateStateFlow(contentId).value = DownloadState.NotDownloaded
            }
        })
    }

    /**
     * Polls the download index every 500 ms and emits a map of contentId → progress (0–100)
     * for every download that is currently queued or in progress.
     * Uses the download index directly so it always reflects the true download state,
     * regardless of listener callback timing.
     */
    override fun observeActiveDownloads(): Flow<Map<String, Float>> = flow {
        while (true) {
            try {
                val result = buildMap<String, Float> {
                    val cursor = downloadManager.downloadIndex.getDownloads(
                        Download.STATE_QUEUED,
                        Download.STATE_DOWNLOADING,
                        Download.STATE_RESTARTING
                    )
                    cursor.use {
                        while (it.moveToNext()) {
                            val d = it.download
                            put(d.request.id, d.percentDownloaded)
                        }
                    }
                }
                emit(result)
            } catch (e: Exception) {
                Timber.tag(TAG).e(e, "Failed to poll active downloads")
                emit(emptyMap())
            }
            delay(500)
        }
    }.flowOn(Dispatchers.IO).distinctUntilChanged()

    override fun observeDownloadState(contentId: String): StateFlow<DownloadState> {
        val flow = getOrCreateStateFlow(contentId)
        // Initialize from current download index
        val download = downloadManager.downloadIndex.getDownload(contentId)
        flow.value = download?.toDownloadState() ?: DownloadState.NotDownloaded
        return flow
    }

    fun isDownloaded(contentId: String): Boolean {
        return downloadManager.downloadIndex.getDownload(contentId)?.state == Download.STATE_COMPLETED
    }

    override fun getCompletedDownloadMediaItem(contentId: String): MediaItem? {
        val download = downloadManager.downloadIndex.getDownload(contentId) ?: return null
        if (download.state != Download.STATE_COMPLETED) return null
        return download.request.toMediaItem()
    }

    override suspend fun downloadMovie(movieId: UUID) {
        withContext(Dispatchers.IO) {
            try {
                val source = downloadMediaSourceResolver.resolveMovieDownload(movieId) ?: run {
                    Timber.tag(TAG).e("No downloadable movie source for $movieId")
                    return@withContext
                }

                offlineMediaManager.saveMovies(listOf(source.movie))

                Timber.tag(TAG).d("Starting download for '${source.movie.title}' from: ${source.playbackUrl}")
                val request = buildDownloadRequest(
                    mediaId = movieId,
                    playbackUrl = source.playbackUrl,
                    title = source.movie.title,
                    customCacheKey = source.customCacheKey,
                )
                PurefinDownloadService.sendAddDownload(context, request)
                Timber.tag(TAG).d("Download request sent for $movieId")
                subtitleDownloader.downloadAndStore(movieId, source.subtitles)
            } catch (e: Exception) {
                Timber.tag(TAG).e(e, "Failed to start download for $movieId")
                getOrCreateStateFlow(movieId.toString()).value = DownloadState.Failed
            }
        }
    }

    override suspend fun cancelDownload(movieId: UUID) {
        withContext(Dispatchers.IO) {
            PurefinDownloadService.sendRemoveDownload(context, movieId.toString())
            try {
                offlineMediaManager.deleteMovie(movieId)
            } catch (e: Exception) {
                Timber.tag(TAG).e(e, "Failed to remove movie from offline DB")
            }
            subtitleDownloader.deleteForMedia(movieId)
        }
    }

    override suspend fun downloadEpisode(episodeId: UUID) {
        // A user-initiated download is MANUAL, even if smart sync queued the episode earlier.
        smartDownloadStore.unmarkSmartEpisode(episodeId)
        queueEpisodeDownload(episodeId)
    }

    private suspend fun queueEpisodeDownload(episodeId: UUID) {
        withContext(Dispatchers.IO) {
            try {
                val source = downloadMediaSourceResolver.resolveEpisodeDownload(episodeId) ?: run {
                    Timber.tag(TAG).e("No downloadable episode source for $episodeId")
                    return@withContext
                }
                queueEpisodeDownload(source)
            } catch (e: Exception) {
                Timber.tag(TAG).e(e, "Failed to start download for episode $episodeId")
                getOrCreateStateFlow(episodeId.toString()).value = DownloadState.Failed
            }
        }
    }

    private suspend fun queueEpisodeDownload(source: EpisodeDownloadSource) {
        val episodeId = source.episode.id
        withContext(Dispatchers.IO) {
            try {
                if (offlineMediaManager.getSeriesBasic(source.series.id) == null) {
                    offlineMediaManager.saveSeries(listOf(source.series))
                }

                if (offlineMediaManager.getSeason(source.season.id) == null) {
                    offlineMediaManager.saveSeason(source.season)
                }

                offlineMediaManager.saveEpisode(source.episode)

                Timber.tag(TAG).d("Starting download for episode '${source.episode.title}' from: ${source.playbackUrl}")
                val request = buildDownloadRequest(
                    mediaId = episodeId,
                    playbackUrl = source.playbackUrl,
                    title = source.episode.title,
                    customCacheKey = source.customCacheKey,
                )
                PurefinDownloadService.sendAddDownload(context, request)
                Timber.tag(TAG).d("Download request sent for episode $episodeId")
                subtitleDownloader.downloadAndStore(episodeId, source.subtitles)
            } catch (e: Exception) {
                Timber.tag(TAG).e(e, "Failed to start download for episode $episodeId")
                getOrCreateStateFlow(episodeId.toString()).value = DownloadState.Failed
            }
        }
    }

    override suspend fun downloadEpisodes(episodeIds: List<UUID>) {
        coroutineScope {
            for (episodeId in episodeIds) {
                launch { downloadEpisode(episodeId) }
            }
        }
    }

    override suspend fun cancelEpisodeDownload(episodeId: UUID) {
        withContext(Dispatchers.IO) {
            rememberSkippedEpisode(episodeId)
            removeEpisodeDownload(episodeId)
        }
    }

    /** Records a user-removed episode so smart sync does not queue it again. */
    private suspend fun rememberSkippedEpisode(episodeId: UUID) {
        try {
            for (seriesId in smartDownloadStore.getEnabledSeriesIds()) {
                if (offlineMediaManager.getEpisodesBySeries(seriesId).any { it.id == episodeId }) {
                    smartDownloadStore.addSkippedEpisode(seriesId, episodeId)
                    return
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Timber.tag(TAG).e(e, "Failed to record skipped smart download $episodeId")
        }
    }

    private suspend fun removeEpisodeDownload(episodeId: UUID) {
        withContext(Dispatchers.IO) {
            smartDownloadStore.unmarkSmartEpisode(episodeId)
            PurefinDownloadService.sendRemoveDownload(context, episodeId.toString())
            try {
                offlineMediaManager.deleteEpisodeAndCleanup(episodeId)
            } catch (e: Exception) {
                Timber.tag(TAG).e(e, "Failed to remove episode from offline DB")
            }
            subtitleDownloader.deleteForMedia(episodeId)
        }
    }

    // ── Smart Download ──────────────────────────────────────────────────

    override suspend fun enableSmartDownload(seriesId: UUID, count: Int) {
        smartDownloadStore.enable(seriesId, count)
        syncSmartDownloadsForSeries(seriesId, count)
    }

    override suspend fun deleteSmartDownloads(seriesId: UUID) {
        withContext(Dispatchers.IO) {
            val smartEpisodeIds = smartDownloadStore.getSmartEpisodeIds(seriesId)
            smartDownloadStore.disable(seriesId)
            offlineMediaManager.getEpisodesBySeries(seriesId)
                .filter { it.id in smartEpisodeIds }
                .forEach { episode -> removeEpisodeDownload(episode.id) }
        }
    }

    override suspend fun disableSmartDownload(seriesId: UUID, deleteEpisodes: Boolean) {
        if (deleteEpisodes) {
            deleteSmartDownloads(seriesId)
        } else {
            // Disabling also unmarks the SMART episodes, so they stay on the device as manual downloads.
            withContext(Dispatchers.IO) { smartDownloadStore.disable(seriesId) }
        }
    }

    override suspend fun getSmartDownloadCount(seriesId: UUID): Int? = smartDownloadStore.getCount(seriesId)

    override fun isSmartDownloadEnabled(seriesId: UUID): Flow<Boolean> = smartDownloadStore.observe(seriesId)

    override suspend fun syncSmartDownloads() {
        withContext(Dispatchers.IO) {
            val enabledSeriesIds = smartDownloadStore.getEnabledSeriesIds()
            for (seriesId in enabledSeriesIds) {
                try {
                    val count = smartDownloadStore.getCount(seriesId)
                        ?: SmartDownloadStore.DEFAULT_SMART_DOWNLOAD_COUNT
                    syncSmartDownloadsForSeries(seriesId, count)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Timber.tag(TAG).e(e, "Smart download sync failed for series $seriesId")
                }
            }
        }
    }

    override suspend fun syncSmartDownloadsForEpisode(episodeId: UUID) {
        withContext(Dispatchers.IO) {
            if (smartDownloadStore.getEnabledSeriesIds().isEmpty()) return@withContext
            val seriesId = downloadMediaSourceResolver.getEpisodeSeriesId(episodeId) ?: return@withContext
            if (seriesId !in smartDownloadStore.getEnabledSeriesIds()) return@withContext
            val count = smartDownloadStore.getCount(seriesId)
                ?: SmartDownloadStore.DEFAULT_SMART_DOWNLOAD_COUNT
            syncSmartDownloadsForSeries(seriesId, count)
        }
    }

    private suspend fun syncSmartDownloadsForSeries(seriesId: UUID, count: Int) {
        withContext(Dispatchers.IO) {
            // 1. Get currently downloaded episodes for this series; only SMART ones are managed here
            val downloadedEpisodes = offlineMediaManager.getEpisodesBySeries(seriesId)
            val smartEpisodeIds = smartDownloadStore.getSmartEpisodeIds(seriesId)

            // 2. Check watched status from server and delete watched smart downloads per policy
            val deleteWatchedPolicy = settingsRepository.value(SettingsOptions.smartDownloadDeleteWatched).first()
            val unwatchedSmartCount = downloadedEpisodes
                .filter { it.id in smartEpisodeIds }
                .count { episode ->
                    val watchedAt = downloadMediaSourceResolver.getEpisodeWatchedAt(episode.id)
                    if (watchedAt != null && shouldDeleteWatched(deleteWatchedPolicy, watchedAt)) {
                        Timber.tag(TAG).d("Smart download: removing watched episode ${episode.title}")
                        removeEpisodeDownload(episode.id)
                    }
                    watchedAt == null
                }

            // 3. Find unwatched episodes not already downloaded or removed by the user
            val needed = count - unwatchedSmartCount
            if (needed <= 0) return@withContext

            val excluded = downloadedEpisodes.map { it.id }.toSet() +
                smartDownloadStore.getSkippedEpisodeIds(seriesId)
            val toDownload = downloadMediaSourceResolver.getUnwatchedEpisodeIds(
                seriesId = seriesId,
                excludedEpisodeIds = excluded,
                limit = needed,
            )

            if (toDownload.isEmpty()) return@withContext

            Timber.tag(TAG).d("Smart download: queuing up to ${toDownload.size} episodes for series $seriesId")
            val capBytes = settingsRepository.value(SettingsOptions.downloadStorageCapGb).first()
                .toLong() * BYTES_PER_GB
            var usedBytes = if (capBytes > 0) getDownloadedBytes() else 0L
            for (episodeId in toDownload) {
                val source = downloadMediaSourceResolver.resolveEpisodeDownload(episodeId) ?: run {
                    Timber.tag(TAG).e("No downloadable episode source for $episodeId")
                    continue
                }
                val estimate = source.estimatedBytes ?: 0L
                if (capBytes > 0 && usedBytes + estimate > capBytes) {
                    Timber.tag(TAG).d("Smart download: storage cap reached ($usedBytes + $estimate > $capBytes), stopping")
                    break
                }
                smartDownloadStore.markSmartEpisodes(seriesId, listOf(episodeId))
                queueEpisodeDownload(source)
                usedBytes += estimate
            }
        }
    }

    /** Bytes used by all downloads: completed ones by what is on disk, others by their expected size. */
    private fun getDownloadedBytes(): Long {
        var total = 0L
        downloadManager.downloadIndex.getDownloads().use {
            while (it.moveToNext()) {
                total += it.download.sizeBytes()
            }
        }
        return total
    }

    override fun getDownloadedBytes(contentId: String): Long? {
        return downloadManager.downloadIndex.getDownload(contentId)?.sizeBytes()
    }

    private fun Download.sizeBytes(): Long {
        return if (state == Download.STATE_COMPLETED || contentLength < 0) bytesDownloaded else contentLength
    }

    /** Polls the download index every 2 s for the bytes used by downloads and the free space of the download directory. */
    override fun observeStorageUsage(): Flow<DownloadStorageUsage> = flow {
        while (true) {
            try {
                val directory = DownloadModule.downloadDirectory(context).apply { mkdirs() }
                emit(DownloadStorageUsage(usedBytes = getDownloadedBytes(), freeBytes = StatFs(directory.path).availableBytes))
            } catch (e: Exception) {
                Timber.tag(TAG).e(e, "Failed to poll storage usage")
            }
            delay(STORAGE_POLL_INTERVAL_MS)
        }
    }.flowOn(Dispatchers.IO).distinctUntilChanged()

    @kotlin.OptIn(ExperimentalCoroutinesApi::class)
    override fun observeSmartDownloadSeries(): Flow<List<SmartDownloadSeriesInfo>> {
        return smartDownloadStore.observeAll().transformLatest { smartSeries ->
            while (true) {
                emit(smartSeries.map { it.toInfo() })
                delay(STORAGE_POLL_INTERVAL_MS)
            }
        }.flowOn(Dispatchers.IO).distinctUntilChanged()
    }

    private suspend fun SmartDownloadSeries.toInfo(): SmartDownloadSeriesInfo {
        val smartEpisodeIds = smartDownloadStore.getSmartEpisodeIds(seriesId)
        val onDevice = offlineMediaManager.getEpisodesBySeries(seriesId).filter { it.id in smartEpisodeIds }
        return SmartDownloadSeriesInfo(
            seriesId = seriesId,
            seriesName = offlineMediaManager.getSeriesBasic(seriesId)?.name,
            count = count,
            episodesOnDevice = onDevice.size,
            bytesOnDisk = onDevice.sumOf { getDownloadedBytes(it.id.toString()) ?: 0L },
        )
    }

    override suspend fun estimateSmartDownloadBytes(seriesId: UUID, count: Int): Long? {
        return withContext(Dispatchers.IO) {
            try {
                val excluded = offlineMediaManager.getEpisodesBySeries(seriesId).map { it.id }.toSet() +
                    smartDownloadStore.getSkippedEpisodeIds(seriesId)
                val episodeIds = downloadMediaSourceResolver.getUnwatchedEpisodeIds(
                    seriesId = seriesId,
                    excludedEpisodeIds = excluded,
                    limit = count,
                )
                episodeIds
                    .take(count)
                    .mapNotNull { downloadMediaSourceResolver.resolveEpisodeDownload(it)?.estimatedBytes }
                    .takeIf { it.isNotEmpty() }
                    ?.sum()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.tag(TAG).e(e, "Failed to estimate smart download size for series $seriesId")
                null
            }
        }
    }

    private fun shouldDeleteWatched(policy: SmartDownloadDeleteWatchedPolicy, watchedAt: Instant): Boolean {
        val retention = when (policy) {
            SmartDownloadDeleteWatchedPolicy.IMMEDIATELY -> Duration.ZERO
            SmartDownloadDeleteWatchedPolicy.AFTER_24_HOURS -> Duration.ofHours(24)
            SmartDownloadDeleteWatchedPolicy.AFTER_7_DAYS -> Duration.ofDays(7)
            SmartDownloadDeleteWatchedPolicy.NEVER -> return false
        }
        return Duration.between(watchedAt, Instant.now()) >= retention
    }

    private fun getOrCreateStateFlow(contentId: String): MutableStateFlow<DownloadState> {
        return stateFlows.getOrPut(contentId) { MutableStateFlow(DownloadState.NotDownloaded) }
    }

    private fun buildDownloadRequest(
        mediaId: UUID,
        playbackUrl: String,
        title: String,
        customCacheKey: String?,
    ): DownloadRequest {
        val builder = DownloadRequest.Builder(mediaId.toString(), playbackUrl.toUri())
            .setData(title.toByteArray(Charsets.UTF_8))

        customCacheKey?.let(builder::setCustomCacheKey)

        return builder.build()
    }

    private fun Download.toDownloadState(): DownloadState = when (state) {
        Download.STATE_COMPLETED -> DownloadState.Downloaded
        Download.STATE_DOWNLOADING -> DownloadState.Downloading(percentDownloaded)
        Download.STATE_QUEUED, Download.STATE_RESTARTING -> DownloadState.Downloading(0f)
        Download.STATE_FAILED -> DownloadState.Failed
        Download.STATE_REMOVING -> DownloadState.NotDownloaded
        Download.STATE_STOPPED -> DownloadState.NotDownloaded
        else -> DownloadState.NotDownloaded
    }

    companion object {
        private const val TAG = "MediaDownloadManager"
        private const val STORAGE_POLL_INTERVAL_MS = 2_000L
        private const val BYTES_PER_GB = 1024L * 1024L * 1024L
    }
}
