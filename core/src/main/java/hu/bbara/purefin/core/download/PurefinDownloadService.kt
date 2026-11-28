package hu.bbara.purefin.core.download

import android.app.Notification
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.annotation.OptIn
import androidx.core.app.NotificationCompat
import androidx.media3.common.util.NotificationUtil
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.offline.Download
import androidx.media3.exoplayer.offline.DownloadManager
import androidx.media3.exoplayer.offline.DownloadNotificationHelper
import androidx.media3.exoplayer.offline.DownloadRequest
import androidx.media3.exoplayer.offline.DownloadService
import androidx.media3.exoplayer.scheduler.PlatformScheduler
import androidx.media3.exoplayer.scheduler.Scheduler
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import hu.bbara.purefin.core.data.OfflineMediaManager
import hu.bbara.purefin.core.download.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import timber.log.Timber
import java.util.UUID

@OptIn(UnstableApi::class)
class PurefinDownloadService : DownloadService(
    FOREGROUND_NOTIFICATION_ID,
    DEFAULT_FOREGROUND_NOTIFICATION_UPDATE_INTERVAL,
    DOWNLOAD_CHANNEL_ID,
    R.string.download_channel_name,
    R.string.download_channel_description
) {

    @EntryPoint
    @InstallIn(SingletonComponent::class)
    interface DownloadServiceEntryPoint {
        fun downloadManager(): DownloadManager
        fun downloadNotificationHelper(): DownloadNotificationHelper
        fun offlineMediaManager(): OfflineMediaManager
    }

    private val entryPoint: DownloadServiceEntryPoint by lazy {
        EntryPointAccessors.fromApplication(applicationContext, DownloadServiceEntryPoint::class.java)
    }

    private var lastBytesDownloaded: Long = 0L
    private var lastUpdateTimeMs: Long = 0L

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var terminalStateListener: TerminalStateListener? = null

    override fun onCreate() {
        super.onCreate()
        terminalStateListener = TerminalStateListener().also {
            entryPoint.downloadManager().addListener(it)
        }
    }

    override fun onDestroy() {
        terminalStateListener?.let { entryPoint.downloadManager().removeListener(it) }
        terminalStateListener = null
        serviceScope.cancel()
        super.onDestroy()
    }

    override fun getDownloadManager(): DownloadManager = entryPoint.downloadManager()

    override fun getForegroundNotification(
        downloads: MutableList<Download>,
        notMetRequirements: Int
    ): Notification {
        val activeDownloads = downloads.filter { it.state == Download.STATE_DOWNLOADING }

        if (activeDownloads.isEmpty()) {
            val notification = entryPoint.downloadNotificationHelper().buildProgressNotification(
                this,
                android.R.drawable.stat_sys_download,
                null,
                null,
                downloads,
                notMetRequirements
            )
            if (!entryPoint.downloadManager().downloadsPaused) return notification
            val resumeAction = Notification.Action.Builder(
                null,
                getString(R.string.download_notification_resume),
                servicePendingIntent(buildResumeDownloadsIntent(this, PurefinDownloadService::class.java, false))
            ).build()
            return Notification.Builder.recoverBuilder(this, notification)
                .addAction(resumeAction)
                .build()
        }

        val totalBytes = activeDownloads.sumOf { it.bytesDownloaded }
        val now = System.currentTimeMillis()

        val speedText = if (lastUpdateTimeMs > 0L) {
            val elapsed = (now - lastUpdateTimeMs).coerceAtLeast(1)
            val bytesPerSec = (totalBytes - lastBytesDownloaded) * 1000L / elapsed
            formatSpeed(bytesPerSec)
        } else {
            ""
        }

        lastBytesDownloaded = totalBytes
        lastUpdateTimeMs = now

        val percent = if (activeDownloads.size == 1) {
            activeDownloads[0].percentDownloaded
        } else {
            activeDownloads.map { it.percentDownloaded }.average().toFloat()
        }

        val titles = activeDownloads.map { download ->
            download.request.data
                ?.toString(Charsets.UTF_8)
                ?.takeIf { it.isNotBlank() }
                ?: getString(R.string.download_notification_title_fallback)
        }
        val title = if (titles.size == 1) {
            titles[0]
        } else {
            resources.getQuantityString(
                R.plurals.download_notification_title_more,
                titles.size - 1,
                titles[0],
                titles.size - 1
            )
        }

        val contentText = buildString {
            append("${percent.toInt()}%")
            if (speedText.isNotEmpty()) {
                append(" · $speedText")
            }
        }

        return NotificationCompat.Builder(this, DOWNLOAD_CHANNEL_ID)
            .setSmallIcon(android.R.drawable.stat_sys_download)
            .setContentTitle(title)
            .setContentText(contentText)
            .setProgress(100, percent.toInt(), false)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .addAction(
                0,
                getString(R.string.download_notification_pause),
                servicePendingIntent(buildPauseDownloadsIntent(this, PurefinDownloadService::class.java, false))
            )
            .build()
    }

    private fun servicePendingIntent(intent: Intent): PendingIntent {
        return PendingIntent.getService(
            this,
            intent.action.hashCode(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    override fun getScheduler(): Scheduler = PlatformScheduler(this, JOB_ID)

    /** Posts a completed or failed notification and removes the offline row of failed downloads. */
    private inner class TerminalStateListener : DownloadManager.Listener {
        override fun onDownloadChanged(
            downloadManager: DownloadManager,
            download: Download,
            finalException: Exception?
        ) {
            val helper = entryPoint.downloadNotificationHelper()
            val title = download.request.data
                ?.toString(Charsets.UTF_8)
                ?.takeIf { it.isNotBlank() }
            val notification = when (download.state) {
                Download.STATE_COMPLETED -> helper.buildDownloadCompletedNotification(
                    this@PurefinDownloadService,
                    android.R.drawable.stat_sys_download_done,
                    null,
                    title
                )
                Download.STATE_FAILED -> {
                    removeOfflineRow(download.request.id)
                    helper.buildDownloadFailedNotification(
                        this@PurefinDownloadService,
                        android.R.drawable.stat_notify_error,
                        null,
                        title
                    )
                }
                else -> return
            }
            // Offset from the foreground notification id so each download keeps its own notification.
            NotificationUtil.setNotification(
                this@PurefinDownloadService,
                FOREGROUND_NOTIFICATION_ID + 1 + download.request.id.hashCode(),
                notification
            )
        }
    }

    private fun removeOfflineRow(contentId: String) {
        val mediaId = runCatching { UUID.fromString(contentId) }.getOrNull() ?: return
        val offlineMediaManager = entryPoint.offlineMediaManager()
        serviceScope.launch {
            try {
                offlineMediaManager.deleteMovie(mediaId)
                offlineMediaManager.deleteEpisodeAndCleanup(mediaId)
                offlineMediaManager.deleteSubtitles(mediaId)
            } catch (e: Exception) {
                Timber.tag(TAG).e(e, "Failed to remove offline row of failed download $contentId")
            }
        }
    }

    private fun formatSpeed(bytesPerSec: Long): String {
        if (bytesPerSec <= 0) return ""
        return when {
            bytesPerSec >= 1_000_000 -> String.format("%.1f MB/s", bytesPerSec / 1_000_000.0)
            bytesPerSec >= 1_000 -> String.format("%.0f KB/s", bytesPerSec / 1_000.0)
            else -> "$bytesPerSec B/s"
        }
    }

    companion object {
        private const val FOREGROUND_NOTIFICATION_ID = 1
        private const val DOWNLOAD_CHANNEL_ID = "purefin_downloads"
        private const val JOB_ID = 1
        private const val TAG = "PurefinDownloadService"

        fun sendAddDownload(context: Context, request: DownloadRequest) {
            sendAddDownload(
                context,
                PurefinDownloadService::class.java,
                request,
                false
            )
        }

        fun sendRemoveDownload(context: Context, contentId: String) {
            sendRemoveDownload(
                context,
                PurefinDownloadService::class.java,
                contentId,
                false
            )
        }
    }
}
