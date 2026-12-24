package hu.bbara.purefin.core.feature.settings

import hu.bbara.purefin.core.feature.logout.LogoutUseCase
import hu.bbara.purefin.core.settings.SettingGroup
import hu.bbara.purefin.core.settings.SettingsGroupProvider
import hu.bbara.purefin.core.settings.VoidSetting
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import hu.bbara.purefin.core.data.AuthenticationRepository
import hu.bbara.purefin.core.data.SavedAccountsRepository
import hu.bbara.purefin.core.data.UserSessionRepository
import hu.bbara.purefin.core.download.R
import hu.bbara.purefin.core.settings.ReadOnlySetting
import hu.bbara.purefin.core.settings.SettingSection
import hu.bbara.purefin.core.text.UiText
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class LogoutSettingsProvider @Inject constructor(
    private val logoutUseCase: LogoutUseCase,
    private val userSessionRepository: UserSessionRepository,
    private val savedAccountsRepository: SavedAccountsRepository,
    private val authenticationRepository: AuthenticationRepository,
) : SettingsGroupProvider {

    private val accountOptions = combine(
        userSessionRepository.serverUrl,
        userSessionRepository.userId,
        savedAccountsRepository.accounts,
    ) { serverUrl, userId, accounts ->
        serverUrl to accounts.firstOrNull { it.serverUrl == serverUrl && it.userId == userId }
    }.map { (serverUrl, account) ->
        val userName = account?.userName ?: authenticationRepository.getCurrentUserName()
        val serverName = account?.serverName
        listOfNotNull(
            userName?.let {
                ReadOnlySetting(
                    key = USER_NAME_KEY,
                    title = UiText.Resource(R.string.settings_user_name_title),
                    value = it
                )
            },
            ReadOnlySetting(
                key = SERVER_KEY,
                title = UiText.Resource(R.string.settings_server_title),
                value = if (serverName.isNullOrBlank()) serverUrl else "$serverName ($serverUrl)"
            )
        )
    }

    override val settingGroups: Flow<List<SettingGroup>> = accountOptions.map { account ->
        listOf(
            SettingGroup(
                section = SettingSection.ACCOUNT,
                options = account
            ),
            SettingGroup(
                section = SettingSection.LOG_OUT,
                options = listOf(
                    VoidSetting(
                        key = LOGOUT_KEY,
                        title = UiText.Resource(R.string.settings_log_out_title),
                        onClick = { logoutUseCase() }
                    )
                )
            )
        )
    }

    private companion object {
        const val LOGOUT_KEY = "logout"
        const val USER_NAME_KEY = "account_user_name"
        const val SERVER_KEY = "account_server"
    }
}
