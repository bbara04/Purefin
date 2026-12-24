package hu.bbara.purefin.core.feature.update

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import hu.bbara.purefin.core.settings.ReadOnlySetting
import hu.bbara.purefin.core.download.R
import hu.bbara.purefin.core.settings.SettingGroup
import hu.bbara.purefin.core.settings.SettingSection
import hu.bbara.purefin.core.text.UiText
import hu.bbara.purefin.core.settings.SettingOption
import hu.bbara.purefin.core.settings.SettingsGroupProvider
import hu.bbara.purefin.core.settings.VoidSetting
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AppUpdateController @Inject constructor(
    private val appUpdateRepository: AppUpdateRepository,
    private val appUpdateInstaller: AppUpdateInstaller,
    private val appVersionProvider: AppVersionProvider,
    @ApplicationContext private val context: Context
) : SettingsGroupProvider {
    private val _isCheckingForUpdates = MutableStateFlow(false)
    val isCheckingForUpdates: StateFlow<Boolean> = _isCheckingForUpdates.asStateFlow()

    private val _availableUpdate = MutableStateFlow<AppUpdateInfo?>(null)
    val availableUpdate: StateFlow<AppUpdateInfo?> = _availableUpdate.asStateFlow()

    private val _updateError = MutableStateFlow<String?>(null)
    val updateError: StateFlow<String?> = _updateError.asStateFlow()

    private val _snackbarMessages = MutableSharedFlow<String>()
    val snackbarMessages: SharedFlow<String> = _snackbarMessages.asSharedFlow()

    private val checkMutex = Mutex()
    private val installMutex = Mutex()
    private var checkedForUpdatesOnAppOpen = false

    override val settingGroups: Flow<List<SettingGroup>> = availableUpdate
        .map { update ->
            val options = listOfNotNull<SettingOption<*>>(
                versionNameSetting(),
                buildNumberSetting(),
                checkForUpdatesSetting(),
                update?.let { installUpdateSetting(it) }
            )

            listOf(
                SettingGroup(
                    section = SettingSection.ABOUT,
                    options = options
                )
            )
        }

    suspend fun checkForUpdates(
        showUpToDateMessage: Boolean = true,
        showFailureMessage: Boolean = true
    ) {
        if (!checkMutex.tryLock()) {
            return
        }

        _isCheckingForUpdates.value = true
        try {
            val update = appUpdateRepository.checkForUpdate()
            _availableUpdate.value = update
            if (update == null && showUpToDateMessage) {
                _snackbarMessages.emit(context.getString(R.string.app_update_up_to_date))
            }
        } catch (e: Exception) {
            if (showFailureMessage) {
                _snackbarMessages.emit(e.message ?: context.getString(R.string.app_update_check_failed))
            }
        } finally {
            _isCheckingForUpdates.value = false
            checkMutex.unlock()
        }
    }

    suspend fun checkForUpdatesOnAppOpen() {
        if (checkedForUpdatesOnAppOpen) {
            return
        }

        checkedForUpdatesOnAppOpen = true
        checkForUpdates(
            showUpToDateMessage = false,
            showFailureMessage = false
        )
    }

    suspend fun installAvailableUpdate() {
        val update = _availableUpdate.value ?: return
        if (!installMutex.tryLock()) {
            return
        }

        _updateError.value = null
        try {
            val message = appUpdateInstaller.installUpdate(update)
            // The prompt stays until the installer has handed off, so a failure can be retried.
            _availableUpdate.value = null
            _snackbarMessages.emit(message)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            _updateError.value = e.message ?: context.getString(R.string.app_update_install_failed)
        } finally {
            installMutex.unlock()
        }
    }

    fun declineUpdate() {
        _updateError.value = null
        _availableUpdate.value = null
    }

    private fun installUpdateSetting(update: AppUpdateInfo): VoidSetting {
        val versionLabel = update.versionName?.takeIf { it.isNotBlank() } ?: update.versionCode.toString()
        return VoidSetting(
            key = INSTALL_APP_UPDATE_KEY,
            title = UiText.Resource(R.string.settings_install_update_title, listOf(versionLabel)),
            onClick = { installAvailableUpdate() }
        )
    }

    private fun versionNameSetting() = appVersionProvider.versionName?.let {
        ReadOnlySetting(
            key = VERSION_NAME_KEY,
            title = UiText.Resource(R.string.settings_version_title),
            value = it
        )
    }

    private fun buildNumberSetting() = ReadOnlySetting(
        key = BUILD_NUMBER_KEY,
        title = UiText.Resource(R.string.settings_build_number_title),
        value = appVersionProvider.versionCode.toString()
    )

    private fun checkForUpdatesSetting() = VoidSetting(
        key = CHECK_FOR_UPDATES_KEY,
        title = UiText.Resource(R.string.settings_check_updates_title),
        onClick = { checkForUpdates() }
    )

    private companion object {
        const val VERSION_NAME_KEY = "version_name"
        const val BUILD_NUMBER_KEY = "build_number"
        const val CHECK_FOR_UPDATES_KEY = "check_for_updates"
        const val INSTALL_APP_UPDATE_KEY = "install_app_update"
    }
}
