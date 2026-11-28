package hu.bbara.purefin.data.catalog

import hu.bbara.purefin.core.data.UserDataCleaner
import hu.bbara.purefin.data.jellyfin.SearchManagerImpl
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class DefaultUserDataCleaner @Inject constructor(
    private val homeRepository: InMemoryAppContentRepository,
    private val onlineMediaRepository: InMemoryLocalMediaRepository,
    private val searchManager: SearchManagerImpl,
) : UserDataCleaner {

    override suspend fun clearUserData() {
        homeRepository.clear()
        onlineMediaRepository.clear()
        searchManager.clear()
    }
}
