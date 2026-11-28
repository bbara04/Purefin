package hu.bbara.purefin.core.feature.account

import hu.bbara.purefin.core.data.UserDataCleaner
import hu.bbara.purefin.core.data.UserSessionRepository
import javax.inject.Inject

/**
 * Signs out of the current session without removing it from the saved accounts, so the app
 * returns to the login screen.
 */
class AddAccountUseCase @Inject constructor(
    private val userSessionRepository: UserSessionRepository,
    private val userDataCleaner: UserDataCleaner,
) {
    suspend operator fun invoke() {
        userSessionRepository.logout()
        userDataCleaner.clearUserData()
    }
}
