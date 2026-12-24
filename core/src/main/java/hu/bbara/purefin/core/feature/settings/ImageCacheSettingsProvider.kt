package hu.bbara.purefin.core.feature.settings

import android.content.Context
import android.text.format.Formatter
import coil3.SingletonImageLoader
import dagger.hilt.android.qualifiers.ApplicationContext
import hu.bbara.purefin.core.download.R
import hu.bbara.purefin.core.settings.SettingGroup
import hu.bbara.purefin.core.settings.SettingSection
import hu.bbara.purefin.core.text.UiText
import hu.bbara.purefin.core.settings.SettingsGroupProvider
import hu.bbara.purefin.core.settings.VoidSetting
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ImageCacheSettingsProvider @Inject constructor(
    @ApplicationContext private val context: Context
) : SettingsGroupProvider {

    private val refresh = MutableStateFlow(0)

    @OptIn(ExperimentalCoroutinesApi::class)
    override val settingGroups: Flow<List<SettingGroup>> = refresh
        .flatMapLatest {
            flow { emit(currentSizeBytes()) }
        }
        .map { size ->
            val title = size?.let {
                UiText.Resource(
                    R.string.settings_clear_image_cache_size_title,
                    listOf(Formatter.formatFileSize(context, it))
                )
            } ?: UiText.Resource(R.string.settings_clear_image_cache_title)
            listOf(
                SettingGroup(
                    section = SettingSection.STORAGE,
                    options = listOf(
                        VoidSetting(
                            key = CLEAR_IMAGE_CACHE_KEY,
                            title = title,
                            successMessage = UiText.Resource(R.string.settings_image_cache_cleared),
                            onClick = { clearCache() }
                        )
                    )
                )
            )
        }

    private suspend fun currentSizeBytes(): Long? = withContext(Dispatchers.IO) {
        runCatching { SingletonImageLoader.get(context).diskCache?.size }.getOrNull()
    }

    private suspend fun clearCache() {
        withContext(Dispatchers.IO) {
            val loader = SingletonImageLoader.get(context)
            loader.memoryCache?.clear()
            loader.diskCache?.clear()
        }
        refresh.value++
    }

    private companion object {
        const val CLEAR_IMAGE_CACHE_KEY = "clear_image_cache"
    }
}
