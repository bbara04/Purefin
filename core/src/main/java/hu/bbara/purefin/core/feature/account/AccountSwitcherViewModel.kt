package hu.bbara.purefin.core.feature.account

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import hu.bbara.purefin.core.data.AuthenticationRepository
import hu.bbara.purefin.core.data.SavedAccount
import hu.bbara.purefin.core.data.SavedAccountsRepository
import hu.bbara.purefin.core.data.UserSessionRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import timber.log.Timber
import javax.inject.Inject

data class AccountUiModel(
    val account: SavedAccount,
    val isCurrent: Boolean,
)

@HiltViewModel
class AccountSwitcherViewModel @Inject constructor(
    private val savedAccountsRepository: SavedAccountsRepository,
    private val userSessionRepository: UserSessionRepository,
    private val authenticationRepository: AuthenticationRepository,
    private val switchAccountUseCase: SwitchAccountUseCase,
    private val addAccountUseCase: AddAccountUseCase,
) : ViewModel() {

    private val _isSwitching = MutableStateFlow(false)
    val isSwitching: StateFlow<Boolean> = _isSwitching.asStateFlow()

    val accounts: StateFlow<List<AccountUiModel>> = combine(
        savedAccountsRepository.accounts,
        userSessionRepository.serverUrl,
        userSessionRepository.userId,
    ) { saved, serverUrl, userId ->
        saved.map { AccountUiModel(it, isCurrent = it.serverUrl == serverUrl && it.userId == userId) }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /** Saves the signed-in account for installs that logged in before saved accounts existed. */
    fun seedCurrentAccount() {
        viewModelScope.launch {
            try {
                val serverUrl = userSessionRepository.serverUrl.first().trim()
                val userId = userSessionRepository.getUserId() ?: return@launch
                val token = userSessionRepository.accessToken.first()
                if (serverUrl.isBlank() || token.isBlank()) return@launch
                val saved = savedAccountsRepository.accounts.first()
                if (saved.any { it.serverUrl == serverUrl && it.userId == userId }) return@launch
                val userName = authenticationRepository.getCurrentUserName() ?: return@launch
                savedAccountsRepository.upsert(
                    SavedAccount(
                        serverUrl = serverUrl,
                        userId = userId,
                        userName = userName,
                        accessToken = token,
                        serverName = authenticationRepository.getServerName(),
                    )
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.w(e, "Failed to seed the current account")
            }
        }
    }

    fun switchTo(account: SavedAccount, onDone: () -> Unit = {}) {
        if (_isSwitching.value) return
        viewModelScope.launch {
            _isSwitching.value = true
            try {
                switchAccountUseCase(account)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.w(e, "Failed to switch account")
            } finally {
                _isSwitching.value = false
            }
            onDone()
        }
    }

    fun addAccount() {
        viewModelScope.launch {
            addAccountUseCase()
        }
    }
}
