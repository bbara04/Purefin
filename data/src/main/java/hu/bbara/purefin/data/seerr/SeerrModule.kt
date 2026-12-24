package hu.bbara.purefin.data.seerr

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.core.DataStoreFactory
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.dataStoreFile
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import hu.bbara.purefin.core.data.SeerrRepository
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class SeerrModule {

    @Binds
    @Singleton
    abstract fun bindSeerrRepository(impl: SeerrRepositoryImpl): SeerrRepository

    companion object {
        @Provides
        @Singleton
        fun provideSeerrSessionsDataStore(
            @ApplicationContext context: Context
        ): DataStore<SeerrSessions> {
            return DataStoreFactory.create(
                serializer = SeerrSessionsSerializer,
                produceFile = { context.dataStoreFile("seerr_sessions.json") },
                corruptionHandler = ReplaceFileCorruptionHandler(
                    produceNewData = { SeerrSessionsSerializer.defaultValue }
                )
            )
        }
    }
}
