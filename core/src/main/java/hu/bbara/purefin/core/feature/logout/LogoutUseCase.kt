package hu.bbara.purefin.core.feature.logout

import hu.bbara.purefin.core.data.UserDataCleaner
import hu.bbara.purefin.core.data.UserSessionRepository
import javax.inject.Inject

class LogoutUseCase @Inject constructor(
    private val userSessionRepository: UserSessionRepository,
    private val userDataCleaner: UserDataCleaner,
) {
    suspend operator fun invoke() {
        userSessionRepository.logout()
        userDataCleaner.clearUserData()
        // TODO(#5): downloaded media and the offline database are kept intentionally, pending a decision.
    }
}
