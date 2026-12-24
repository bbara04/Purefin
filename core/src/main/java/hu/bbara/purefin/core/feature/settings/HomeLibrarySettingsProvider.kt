package hu.bbara.purefin.core.feature.settings

import hu.bbara.purefin.core.data.HomeRepository
import hu.bbara.purefin.core.settings.SettingSection
import hu.bbara.purefin.core.settings.SettingsRepository
import hu.bbara.purefin.core.settings.homeLibraryOrder
import hu.bbara.purefin.core.settings.sortByHomeLibraryOrder
import hu.bbara.purefin.core.text.UiText
import hu.bbara.purefin.core.settings.BooleanSetting
import hu.bbara.purefin.core.settings.SettingGroup
import hu.bbara.purefin.core.settings.SettingsGroupProvider
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChangedBy
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class HomeLibrarySettingsProvider @Inject constructor(
    private val homeRepository: HomeRepository,
    private val settingsRepository: SettingsRepository,
) : SettingsGroupProvider {

    override val settingGroups: Flow<List<SettingGroup>> = combine(
        homeRepository.libraries,
        settingsRepository.settings,
    ) { libraries, settings ->
        if (libraries.isEmpty()) return@combine emptyList()

        val ordered = settings.sortByHomeLibraryOrder(libraries) { it.id.toString() }
        val ids = ordered.map { it.id.toString() }
        val options = ordered.map { library ->
            BooleanSetting(
                key = "home_library_visible_${library.id}",
                title = UiText.Raw(library.name),
                defaultValue = true,
                onMove = { offset -> move(ids, library.id.toString(), offset) }
            )
        }

        listOf(
            SettingGroup(
                section = SettingSection.HOME_SCREEN,
                options = options
            )
        )
    }.distinctUntilChangedBy { groups -> groups.flatMap { group -> group.options.map { it.key to it.title } } }

    private suspend fun move(ids: List<String>, id: String, offset: Int) {
        val from = ids.indexOf(id)
        val to = from + offset
        if (from < 0 || to !in ids.indices) return
        val moved = ids.toMutableList().apply { add(to, removeAt(from)) }
        settingsRepository.set(homeLibraryOrder, moved.joinToString(","))
    }
}
