package hu.bbara.purefin.core.player.offline

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.core.DataStoreFactory
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.dataStoreFile
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
class PendingPlaybackProgressModule {

    @Provides
    @Singleton
    fun providePendingPlaybackProgressDataStore(
        @ApplicationContext context: Context
    ): DataStore<PendingPlaybackProgresses> {
        return DataStoreFactory.create(
            serializer = PendingPlaybackProgressSerializer,
            produceFile = { context.dataStoreFile("pending_playback_progress.json") },
            corruptionHandler = ReplaceFileCorruptionHandler(
                produceNewData = { PendingPlaybackProgressSerializer.defaultValue }
            )
        )
    }

    @Provides
    @Singleton
    fun providePendingPlaybackProgressRepository(
        pendingPlaybackProgressDataStore: DataStore<PendingPlaybackProgresses>
    ): PendingPlaybackProgressRepository {
        return PendingPlaybackProgressRepository(pendingPlaybackProgressDataStore)
    }
}
