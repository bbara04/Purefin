package hu.bbara.purefin.core.download

import android.content.Context
import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import androidx.media3.database.StandaloneDatabaseProvider
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.cache.CacheDataSource
import androidx.media3.datasource.cache.CacheEvictor
import androidx.media3.datasource.cache.NoOpCacheEvictor
import androidx.media3.datasource.cache.SimpleCache
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.offline.DownloadManager
import androidx.media3.exoplayer.offline.DownloadNotificationHelper
import androidx.media3.exoplayer.scheduler.Requirements
import hu.bbara.purefin.core.settings.SettingsOptions
import hu.bbara.purefin.core.settings.SettingsRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import java.io.File
import java.util.concurrent.Executors
import javax.inject.Singleton

@OptIn(UnstableApi::class)
internal object DownloadModuleFactories {
    fun createDownloadCacheEvictor(): CacheEvictor {
        return NoOpCacheEvictor()
    }

    fun newPhonePlaybackDataSourceFactory(
        upstreamDataSourceFactory: DataSource.Factory
    ): CacheDataSource.Factory {
        return CacheDataSource.Factory()
            .setUpstreamDataSourceFactory(upstreamDataSourceFactory)
            .setCacheWriteDataSinkFactory(null)
    }
}

@OptIn(UnstableApi::class)
@Module
@InstallIn(SingletonComponent::class)
object DownloadModule {

    private const val DOWNLOAD_CHANNEL_ID = "purefin_downloads"

    fun downloadDirectory(context: Context): File = File(context.getExternalFilesDir(null), "downloads")

    @Provides
    @Singleton
    fun provideDownloadCache(@ApplicationContext context: Context): SimpleCache {
        val downloadDir = downloadDirectory(context)
        return SimpleCache(
            downloadDir,
            DownloadModuleFactories.createDownloadCacheEvictor(),
            StandaloneDatabaseProvider(context)
        )
    }

    @Provides
    @Singleton
    fun provideDownloadNotificationHelper(@ApplicationContext context: Context): DownloadNotificationHelper {
        return DownloadNotificationHelper(context, DOWNLOAD_CHANNEL_ID)
    }

    @Provides
    @Singleton
    fun provideDownloadManager(
        @ApplicationContext context: Context,
        cache: SimpleCache,
        okHttpDataSourceFactory: OkHttpDataSource.Factory,
        settingsRepository: SettingsRepository
    ): DownloadManager {
        val downloadManager = DownloadManager(
            context,
            StandaloneDatabaseProvider(context),
            cache,
            okHttpDataSourceFactory,
            Executors.newFixedThreadPool(2)
        )
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
        scope.launch {
            combine(
                settingsRepository.value(SettingsOptions.downloadWifiOnly),
                settingsRepository.value(SettingsOptions.downloadChargingOnly)
            ) { wifiOnly, chargingOnly ->
                var requirements = if (wifiOnly) Requirements.NETWORK_UNMETERED else Requirements.NETWORK
                if (chargingOnly) requirements = requirements or Requirements.DEVICE_CHARGING
                Requirements(requirements)
            }.collect { downloadManager.setRequirements(it) }
        }
        return downloadManager
    }

    @Provides
    @Singleton
    fun providePlaybackDataSourceFactory(
        @ApplicationContext context: Context,
        cache: SimpleCache,
        okHttpDataSourceFactory: OkHttpDataSource.Factory
    ): DataSource.Factory {
        val cacheFactory = DownloadModuleFactories
            .newPhonePlaybackDataSourceFactory(okHttpDataSourceFactory)
            .setCache(cache)
        return DefaultDataSource.Factory(context, cacheFactory)
    }
}
