package hu.bbara.purefin.core.settings

import androidx.annotation.StringRes
import hu.bbara.purefin.core.data.SmartDownloadStore
import hu.bbara.purefin.core.download.R
import hu.bbara.purefin.core.text.UiText
import java.text.Collator
import java.util.Locale

sealed interface SettingOption<T> {
    val key: String
    val title: UiText
    val defaultValue: T
}

data class RangeSetting(
    override val key: String,
    override val title: UiText,
    override val defaultValue: Double,
    val valueRange: ClosedFloatingPointRange<Double> = 0.0..100.0,
) : SettingOption<Double>

data class BooleanSetting(
    override val key: String,
    override val title: UiText,
    override val defaultValue: Boolean,
    /** Set when the row can be moved up (-1) or down (+1) in its group. */
    val onMove: (suspend (offset: Int) -> Unit)? = null,
) : SettingOption<Boolean>

data class StringSetting(
    override val key: String,
    override val title: UiText,
    override val defaultValue: String
) : SettingOption<String>

data class ReadOnlySetting(
    override val key: String,
    override val title: UiText,
    val value: String
) : SettingOption<String> {
    override val defaultValue: String = value
}

data class VoidSetting(
    override val key: String,
    override val title: UiText,
    override val defaultValue: Unit = Unit,
    val successMessage: UiText? = null,
    val onClick: suspend () -> Unit = {}
) : SettingOption<Unit>

data class DropdownSetting<T>(
    override val key: String,
    override val title: UiText,
    override val defaultValue: T,
    val options: List<T>,
    val label: (T) -> UiText = { UiText.Raw(it.toString()) }
): SettingOption<T>

/** Settings screen sections, in display order. Groups of the same section are merged. */
enum class SettingSection(@param:StringRes val titleRes: Int?) {
    ACCOUNT(R.string.settings_section_account),
    APPEARANCE(R.string.settings_section_appearance),
    PLAYBACK(R.string.settings_section_playback),
    SUBTITLES(R.string.settings_section_subtitles),
    HOME_SCREEN(R.string.settings_section_home_screen),
    DOWNLOADS(R.string.settings_section_downloads),
    STORAGE(R.string.settings_section_storage),
    ABOUT(R.string.settings_section_about),
    LOG_OUT(null),
}

data class SettingGroup(
    val section: SettingSection,
    val options: List<SettingOption<*>>
)

enum class SmartDownloadDeleteWatchedPolicy(@param:StringRes val labelRes: Int) {
    IMMEDIATELY(R.string.settings_delete_immediately),
    AFTER_24_HOURS(R.string.settings_delete_after_24_hours),
    AFTER_7_DAYS(R.string.settings_delete_after_7_days),
    NEVER(R.string.settings_delete_never),
}

enum class SegmentSkipMode(@param:StringRes val labelRes: Int) {
    OFF(R.string.settings_skip_off),
    AUTO_SKIP(R.string.settings_skip_auto),
    BUTTON(R.string.settings_skip_button),
}

enum class SubtitleSize(@param:StringRes val labelRes: Int, val scale: Float) {
    SMALL(R.string.settings_subtitle_size_small, 0.75f),
    NORMAL(R.string.settings_subtitle_size_normal, 1f),
    LARGE(R.string.settings_subtitle_size_large, 1.25f),
    EXTRA_LARGE(R.string.settings_subtitle_size_extra_large, 1.5f),
}

enum class SubtitleTextColor(@param:StringRes val labelRes: Int, val argb: Int) {
    WHITE(R.string.settings_color_white, 0xFFFFFFFF.toInt()),
    YELLOW(R.string.settings_color_yellow, 0xFFFFEB3B.toInt()),
    GREEN(R.string.settings_color_green, 0xFF76FF03.toInt()),
    CYAN(R.string.settings_color_cyan, 0xFF00E5FF.toInt()),
}

enum class SubtitleBackground(@param:StringRes val labelRes: Int, val argb: Int) {
    NONE(R.string.settings_background_none, 0x00000000),
    TRANSLUCENT_BLACK(R.string.settings_background_translucent_black, 0x99000000.toInt()),
    BLACK(R.string.settings_background_black, 0xFF000000.toInt()),
}

/** [edgeType] matches the `CaptionStyleCompat.EDGE_TYPE_*` constants. */
enum class SubtitleEdge(@param:StringRes val labelRes: Int, val edgeType: Int) {
    NONE(R.string.settings_edge_none, 0),
    OUTLINE(R.string.settings_edge_outline, 1),
    DROP_SHADOW(R.string.settings_edge_drop_shadow, 2),
}

enum class ThemeMode(@param:StringRes val labelRes: Int) {
    SYSTEM(R.string.settings_theme_system),
    LIGHT(R.string.settings_theme_light),
    DARK(R.string.settings_theme_dark),
}

/** [bitrate] is in bits per second; null leaves the limit to the device profile. */
enum class StreamingQuality(val bitrate: Int?) {
    AUTO(null),
    MBPS_40(40_000_000),
    MBPS_20(20_000_000),
    MBPS_10(10_000_000),
    MBPS_5(5_000_000),
    MBPS_3(3_000_000);

    val label: UiText
        get() = bitrate
            ?.let { UiText.Resource(R.string.settings_quality_mbps, listOf(it / 1_000_000)) }
            ?: UiText.Resource(R.string.settings_quality_auto)
}

object SettingsOptions {

    val autoPlayNextMedia = BooleanSetting(
        key = "auto_play_next_media",
        title = UiText.Resource(R.string.settings_autoplay_title),
        defaultValue = true
    )

    val downloadWifiOnly = BooleanSetting(
        key = "download_wifi_only",
        title = UiText.Resource(R.string.settings_download_wifi_only_title),
        defaultValue = false
    )

    val downloadChargingOnly = BooleanSetting(
        key = "download_charging_only",
        title = UiText.Resource(R.string.settings_download_charging_only_title),
        defaultValue = false
    )

    val smartDownloadDefaultCount = DropdownSetting(
        key = "smart_download_default_count",
        title = UiText.Resource(R.string.settings_smart_download_count_title),
        defaultValue = SmartDownloadStore.DEFAULT_SMART_DOWNLOAD_COUNT,
        options = listOf(1, 3, SmartDownloadStore.DEFAULT_SMART_DOWNLOAD_COUNT, 10).distinct().sorted()
    )

    val smartDownloadDeleteWatched = DropdownSetting(
        key = "smart_download_delete_watched",
        title = UiText.Resource(R.string.settings_smart_download_delete_title),
        defaultValue = SmartDownloadDeleteWatchedPolicy.AFTER_24_HOURS,
        options = SmartDownloadDeleteWatchedPolicy.entries,
        label = { UiText.Resource(it.labelRes) }
    )

    val downloadStorageCapGb = DropdownSetting(
        key = "download_storage_cap_gb",
        title = UiText.Resource(R.string.settings_storage_cap_title),
        defaultValue = 0,
        options = listOf(0, 5, 10, 25, 50, 100),
        label = {
            if (it == 0) {
                UiText.Resource(R.string.settings_storage_cap_none)
            } else {
                UiText.Resource(R.string.settings_storage_cap_gb, listOf(it))
            }
        }
    )

    val skipIntroMode = DropdownSetting(
        key = "skip_intro_mode",
        title = UiText.Resource(R.string.settings_skip_intro_title),
        defaultValue = SegmentSkipMode.BUTTON,
        options = SegmentSkipMode.entries,
        label = { UiText.Resource(it.labelRes) }
    )

    val skipOutroMode = DropdownSetting(
        key = "skip_outro_mode",
        title = UiText.Resource(R.string.settings_skip_outro_title),
        defaultValue = SegmentSkipMode.BUTTON,
        options = SegmentSkipMode.entries,
        label = { UiText.Resource(it.labelRes) }
    )

    val skipRecapMode = DropdownSetting(
        key = "skip_recap_mode",
        title = UiText.Resource(R.string.settings_skip_recap_title),
        defaultValue = SegmentSkipMode.BUTTON,
        options = SegmentSkipMode.entries,
        label = { UiText.Resource(it.labelRes) }
    )

    val subtitleSize = DropdownSetting(
        key = "subtitle_size",
        title = UiText.Resource(R.string.settings_subtitle_size_title),
        defaultValue = SubtitleSize.NORMAL,
        options = SubtitleSize.entries,
        label = { UiText.Resource(it.labelRes) }
    )

    val subtitleTextColor = DropdownSetting(
        key = "subtitle_text_color",
        title = UiText.Resource(R.string.settings_subtitle_text_color_title),
        defaultValue = SubtitleTextColor.WHITE,
        options = SubtitleTextColor.entries,
        label = { UiText.Resource(it.labelRes) }
    )

    val subtitleBackground = DropdownSetting(
        key = "subtitle_background",
        title = UiText.Resource(R.string.settings_subtitle_background_title),
        defaultValue = SubtitleBackground.BLACK,
        options = SubtitleBackground.entries,
        label = { UiText.Resource(it.labelRes) }
    )

    val subtitleEdge = DropdownSetting(
        key = "subtitle_edge",
        title = UiText.Resource(R.string.settings_subtitle_edge_title),
        defaultValue = SubtitleEdge.NONE,
        options = SubtitleEdge.entries,
        label = { UiText.Resource(it.labelRes) }
    )

    val subtitleKeepEmbeddedStyles = BooleanSetting(
        key = "subtitle_keep_embedded_styles",
        title = UiText.Resource(R.string.settings_subtitle_keep_styles_title),
        defaultValue = true
    )

    val theme = DropdownSetting(
        key = "theme",
        title = UiText.Resource(R.string.settings_theme_title),
        defaultValue = ThemeMode.DARK,
        options = ThemeMode.entries,
        label = { UiText.Resource(it.labelRes) }
    )

    /** Empty means no preference. */
    const val NO_PREFERRED_LANGUAGE = ""
    const val SUBTITLES_OFF = "off"

    private val languageCodes = listOf(
        "ar", "cs", "da", "de", "el", "en", "es", "fi", "fr", "he", "hi", "hu", "it",
        "ja", "ko", "nl", "no", "pl", "pt", "ro", "ru", "sk", "sv", "tr", "uk", "zh",
    ).sortedWith(compareBy(Collator.getInstance()) { languageName(it) })

    val preferredAudioLanguage = DropdownSetting(
        key = "preferred_audio_language",
        title = UiText.Resource(R.string.settings_audio_language_title),
        defaultValue = NO_PREFERRED_LANGUAGE,
        options = listOf(NO_PREFERRED_LANGUAGE) + languageCodes,
        label = ::languageLabel
    )

    val preferredSubtitleLanguage = DropdownSetting(
        key = "preferred_subtitle_language",
        title = UiText.Resource(R.string.settings_subtitle_language_title),
        defaultValue = NO_PREFERRED_LANGUAGE,
        options = listOf(NO_PREFERRED_LANGUAGE, SUBTITLES_OFF) + languageCodes,
        label = ::languageLabel
    )

    val maxStreamingQualityWifi = DropdownSetting(
        key = "max_streaming_quality_wifi",
        title = UiText.Resource(R.string.settings_quality_wifi_title),
        defaultValue = StreamingQuality.AUTO,
        options = StreamingQuality.entries,
        label = { it.label }
    )

    val maxStreamingQualityMobile = DropdownSetting(
        key = "max_streaming_quality_mobile",
        title = UiText.Resource(R.string.settings_quality_mobile_title),
        defaultValue = StreamingQuality.AUTO,
        options = StreamingQuality.entries,
        label = { it.label }
    )

    private fun languageLabel(code: String): UiText = when (code) {
        NO_PREFERRED_LANGUAGE -> UiText.Resource(R.string.settings_language_default)
        SUBTITLES_OFF -> UiText.Resource(R.string.settings_language_off)
        else -> UiText.Raw(languageName(code))
    }

    private fun languageName(code: String): String =
        Locale.forLanguageTag(code).getDisplayLanguage(Locale.getDefault())
            .replaceFirstChar { it.titlecase(Locale.getDefault()) }

    val groups = listOf(
        SettingGroup(
            section = SettingSection.APPEARANCE,
            options = listOf(theme)
        ),
        SettingGroup(
            section = SettingSection.PLAYBACK,
            options = listOf(
                autoPlayNextMedia,
                skipIntroMode,
                skipOutroMode,
                skipRecapMode,
                preferredAudioLanguage,
                maxStreamingQualityWifi,
                maxStreamingQualityMobile,
            )
        ),
        SettingGroup(
            section = SettingSection.SUBTITLES,
            options = listOf(
                preferredSubtitleLanguage,
                subtitleSize,
                subtitleTextColor,
                subtitleBackground,
                subtitleEdge,
                subtitleKeepEmbeddedStyles,
            )
        ),
        SettingGroup(
            section = SettingSection.DOWNLOADS,
            options = listOf(
                downloadWifiOnly,
                downloadChargingOnly,
                smartDownloadDefaultCount,
                smartDownloadDeleteWatched,
                downloadStorageCapGb,
            )
        )
    )
}
