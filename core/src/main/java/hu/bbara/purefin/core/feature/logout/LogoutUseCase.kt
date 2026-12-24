package hu.bbara.purefin.core.feature.logout

import hu.bbara.purefin.core.data.SavedAccountsRepository
import hu.bbara.purefin.core.data.SeerrRepository
import hu.bbara.purefin.core.data.UserDataCleaner
import hu.bbara.purefin.core.data.UserSessionRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull
import javax.inject.Inject

class LogoutUseCase @Inject constructor(
    private val userSessionRepository: UserSessionRepository,
    private val userDataCleaner: UserDataCleaner,
    private val savedAccountsRepository: SavedAccountsRepository,
    private val seerrRepository: SeerrRepository,
) {
    suspend operator fun invoke() {
        val serverUrl = userSessionRepository.serverUrl.first()
        val userId = userSessionRepository.getUserId()
        if (userId != null) {
            savedAccountsRepository.remove(serverUrl, userId)
        }
        // Needs the current user, so it runs before the session is cleared. An offline Seerr must not stall logout.
        withTimeoutOrNull(SEERR_LOGOUT_TIMEOUT_MS) { seerrRepository.disconnect() }
        userSessionRepository.logout()
        userDataCleaner.clearUserData()
        // TODO(#5): downloaded media and the offline database are kept intentionally, pending a decision.
    }

    private companion object {
        private const val SEERR_LOGOUT_TIMEOUT_MS = 2_000L
    }
}
