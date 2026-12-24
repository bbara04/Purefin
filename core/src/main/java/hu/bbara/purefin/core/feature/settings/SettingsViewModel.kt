package hu.bbara.purefin.core.feature.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import hu.bbara.purefin.core.navigation.NavigationManager
import hu.bbara.purefin.core.settings.BooleanSetting
import hu.bbara.purefin.core.settings.DropdownSetting
import hu.bbara.purefin.core.settings.RangeSetting
import hu.bbara.purefin.core.download.R
import hu.bbara.purefin.core.settings.SettingGroup
import hu.bbara.purefin.core.text.UiText
import hu.bbara.purefin.core.settings.SettingsGroupProvider
import hu.bbara.purefin.core.settings.SettingsOptions
import hu.bbara.purefin.core.settings.SettingsRepository
import hu.bbara.purefin.core.settings.StringSetting
import hu.bbara.purefin.core.settings.VoidSetting
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val settingsRepository: SettingsRepository,
    private val navigationManager: NavigationManager,
    settingsGroupProviders: Set<@JvmSuppressWildcards SettingsGroupProvider>,
) : ViewModel() {

    private val _snackbarMessages = MutableSharedFlow<UiText>()
    val snackbarMessages: SharedFlow<UiText> = _snackbarMessages.asSharedFlow()

    private val dynamicSettingGroups = settingsGroupProviders
        .map { it.settingGroups }
        .takeIf { it.isNotEmpty() }
        ?.let { groupFlows ->
            combine(groupFlows) { groups -> groups.toList().flatten() }
        }
        ?: flowOf(emptyList())

    val settingGroups: StateFlow<List<SettingGroup>> = dynamicSettingGroups
        .combine(flowOf(SettingsOptions.groups)) { dynamicGroups, staticGroups ->
            bySection(staticGroups + dynamicGroups)
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = bySection(SettingsOptions.groups)
        )

    private fun bySection(groups: List<SettingGroup>): List<SettingGroup> =
        groups.groupBy { it.section }
            .toSortedMap()
            .map { (section, sectionGroups) -> SettingGroup(section, sectionGroups.flatMap { it.options }) }
            .filter { it.options.isNotEmpty() }

    fun value(option: RangeSetting) = settingsRepository.value(option)

    fun value(option: BooleanSetting) = settingsRepository.value(option)

    fun value(option: StringSetting) = settingsRepository.value(option)

    fun <T> value(option: DropdownSetting<T>) = settingsRepository.value(option)

    fun set(option: RangeSetting, value: Double) {
        viewModelScope.launch {
            settingsRepository.set(option, value)
        }
    }

    fun set(option: BooleanSetting, value: Boolean) {
        viewModelScope.launch {
            settingsRepository.set(option, value)
        }
    }

    fun set(option: StringSetting, value: String) {
        viewModelScope.launch {
            settingsRepository.set(option, value)
        }
    }

    fun <T> set(option: DropdownSetting<T>, value: T) {
        viewModelScope.launch {
            settingsRepository.set(option, value)
        }
    }

    fun move(option: BooleanSetting, offset: Int) {
        viewModelScope.launch {
            option.onMove?.invoke(offset)
        }
    }

    fun onClick(option: VoidSetting) {
        viewModelScope.launch {
            try {
                option.onClick()
                option.successMessage?.let { _snackbarMessages.emit(it) }
            } catch (e: Exception) {
                _snackbarMessages.emit(
                    e.message?.let(UiText::Raw) ?: UiText.Resource(R.string.settings_action_failed)
                )
            }
        }
    }

    fun onBack() {
        navigationManager.pop()
    }
}
