package hu.bbara.purefin.core.feature.logout

import hu.bbara.purefin.core.data.SavedAccountsRepository
import hu.bbara.purefin.core.data.UserDataCleaner
import hu.bbara.purefin.core.data.UserSessionRepository
import kotlinx.coroutines.flow.first
import javax.inject.Inject

class LogoutUseCase @Inject constructor(
    private val userSessionRepository: UserSessionRepository,
    private val userDataCleaner: UserDataCleaner,
    private val savedAccountsRepository: SavedAccountsRepository,
) {
    suspend operator fun invoke() {
        val serverUrl = userSessionRepository.serverUrl.first()
        val userId = userSessionRepository.getUserId()
        if (userId != null) {
            savedAccountsRepository.remove(serverUrl, userId)
        }
        userSessionRepository.logout()
        userDataCleaner.clearUserData()
        // TODO(#5): downloaded media and the offline database are kept intentionally, pending a decision.
    }
}
