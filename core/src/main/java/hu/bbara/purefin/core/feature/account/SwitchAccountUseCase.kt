package hu.bbara.purefin.core.feature.account

import hu.bbara.purefin.core.data.HomeRepository
import hu.bbara.purefin.core.data.SavedAccount
import hu.bbara.purefin.core.data.UserDataCleaner
import hu.bbara.purefin.core.data.UserSessionRepository
import kotlinx.coroutines.flow.first
import javax.inject.Inject

class SwitchAccountUseCase @Inject constructor(
    private val userSessionRepository: UserSessionRepository,
    private val userDataCleaner: UserDataCleaner,
    private val homeRepository: HomeRepository,
) {
    suspend operator fun invoke(account: SavedAccount) {
        val currentServerUrl = userSessionRepository.serverUrl.first()
        val currentUserId = userSessionRepository.getUserId()
        if (account.serverUrl == currentServerUrl && account.userId == currentUserId) {
            return
        }
        userDataCleaner.clearUserData()
        // JellyfinApiClient re-reads the session (server URL + token) before every request.
        userSessionRepository.saveSession(account.serverUrl, account.userId, account.accessToken)
        userSessionRepository.setLoggedIn(true)
        homeRepository.refreshHomeData()
    }
}
