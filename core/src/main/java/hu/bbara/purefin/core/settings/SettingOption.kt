package hu.bbara.purefin.core.settings

import hu.bbara.purefin.core.data.SmartDownloadStore

sealed interface SettingOption<T> {
    val key: String
    val title: String
    val defaultValue: T
}

data class RangeSetting(
    override val key: String,
    override val title: String,
    override val defaultValue: Double,
    val valueRange: ClosedFloatingPointRange<Double> = 0.0..100.0,
) : SettingOption<Double>

data class BooleanSetting(
    override val key: String,
    override val title: String,
    override val defaultValue: Boolean
) : SettingOption<Boolean>

data class StringSetting(
    override val key: String,
    override val title: String,
    override val defaultValue: String
) : SettingOption<String>

data class ReadOnlySetting(
    override val key: String,
    override val title: String,
    val value: String
) : SettingOption<String> {
    override val defaultValue: String = value
}

data class VoidSetting(
    override val key: String,
    override val title: String,
    override val defaultValue: Unit = Unit,
    val successMessage: String? = null,
    val onClick: suspend () -> Unit = {}
) : SettingOption<Unit>

data class DropdownSetting<T>(
    override val key: String,
    override val title: String,
    override val defaultValue: T,
    val options: List<T>,
    val label: (T) -> String = { it.toString() }
): SettingOption<T>

data class SettingGroup(
    val title: String?,
    val options: List<SettingOption<*>>
)

enum class SmartDownloadDeleteWatchedPolicy(val label: String) {
    IMMEDIATELY("Immediately"),
    AFTER_24_HOURS("After 24 hours"),
    AFTER_7_DAYS("After 7 days"),
    NEVER("Never"),
}

enum class SegmentSkipMode(val label: String) {
    OFF("Off"),
    AUTO_SKIP("Skip automatically"),
    BUTTON("Show skip button"),
}

enum class SubtitleSize(val label: String, val scale: Float) {
    SMALL("Small", 0.75f),
    NORMAL("Normal", 1f),
    LARGE("Large", 1.25f),
    EXTRA_LARGE("Extra large", 1.5f),
}

enum class SubtitleTextColor(val label: String, val argb: Int) {
    WHITE("White", 0xFFFFFFFF.toInt()),
    YELLOW("Yellow", 0xFFFFEB3B.toInt()),
    GREEN("Green", 0xFF76FF03.toInt()),
    CYAN("Cyan", 0xFF00E5FF.toInt()),
}

enum class SubtitleBackground(val label: String, val argb: Int) {
    NONE("None", 0x00000000),
    TRANSLUCENT_BLACK("Translucent black", 0x99000000.toInt()),
    BLACK("Black", 0xFF000000.toInt()),
}

/** [edgeType] matches the `CaptionStyleCompat.EDGE_TYPE_*` constants. */
enum class SubtitleEdge(val label: String, val edgeType: Int) {
    NONE("None", 0),
    OUTLINE("Outline", 1),
    DROP_SHADOW("Drop shadow", 2),
}

object SettingsOptions {

    val autoPlayNextMedia = BooleanSetting(
        key = "auto_play_next_media",
        title = "Autoplay next media",
        defaultValue = true
    )

    val downloadWifiOnly = BooleanSetting(
        key = "download_wifi_only",
        title = "Download only on Wi-Fi",
        defaultValue = false
    )

    val downloadChargingOnly = BooleanSetting(
        key = "download_charging_only",
        title = "Download only while charging",
        defaultValue = false
    )

    val smartDownloadDefaultCount = DropdownSetting(
        key = "smart_download_default_count",
        title = "Smart download default episode count",
        defaultValue = SmartDownloadStore.DEFAULT_SMART_DOWNLOAD_COUNT,
        options = listOf(1, 3, SmartDownloadStore.DEFAULT_SMART_DOWNLOAD_COUNT, 10).distinct().sorted()
    )

    val smartDownloadDeleteWatched = DropdownSetting(
        key = "smart_download_delete_watched",
        title = "Delete watched smart downloads",
        defaultValue = SmartDownloadDeleteWatchedPolicy.IMMEDIATELY,
        options = SmartDownloadDeleteWatchedPolicy.entries,
        label = { it.label }
    )

    val downloadStorageCapGb = DropdownSetting(
        key = "download_storage_cap_gb",
        title = "Smart download storage limit",
        defaultValue = 0,
        options = listOf(0, 5, 10, 25, 50, 100),
        label = { if (it == 0) "No limit" else "$it GB" }
    )

    val skipIntroMode = DropdownSetting(
        key = "skip_intro_mode",
        title = "Intro",
        defaultValue = SegmentSkipMode.BUTTON,
        options = SegmentSkipMode.entries,
        label = { it.label }
    )

    val skipOutroMode = DropdownSetting(
        key = "skip_outro_mode",
        title = "Credits and preview",
        defaultValue = SegmentSkipMode.BUTTON,
        options = SegmentSkipMode.entries,
        label = { it.label }
    )

    val skipRecapMode = DropdownSetting(
        key = "skip_recap_mode",
        title = "Recap",
        defaultValue = SegmentSkipMode.BUTTON,
        options = SegmentSkipMode.entries,
        label = { it.label }
    )

    val subtitleSize = DropdownSetting(
        key = "subtitle_size",
        title = "Text size",
        defaultValue = SubtitleSize.NORMAL,
        options = SubtitleSize.entries,
        label = { it.label }
    )

    val subtitleTextColor = DropdownSetting(
        key = "subtitle_text_color",
        title = "Text color",
        defaultValue = SubtitleTextColor.WHITE,
        options = SubtitleTextColor.entries,
        label = { it.label }
    )

    val subtitleBackground = DropdownSetting(
        key = "subtitle_background",
        title = "Background",
        defaultValue = SubtitleBackground.BLACK,
        options = SubtitleBackground.entries,
        label = { it.label }
    )

    val subtitleEdge = DropdownSetting(
        key = "subtitle_edge",
        title = "Edge type",
        defaultValue = SubtitleEdge.NONE,
        options = SubtitleEdge.entries,
        label = { it.label }
    )

    val subtitleKeepEmbeddedStyles = BooleanSetting(
        key = "subtitle_keep_embedded_styles",
        title = "Keep embedded subtitle styles",
        defaultValue = true
    )

    val groups = listOf(
        SettingGroup(
            title = "Playback",
            options = listOf(
                autoPlayNextMedia,
                skipIntroMode,
                skipOutroMode,
                skipRecapMode,
            )
        ),
        SettingGroup(
            title = "Subtitles",
            options = listOf(
                subtitleSize,
                subtitleTextColor,
                subtitleBackground,
                subtitleEdge,
                subtitleKeepEmbeddedStyles,
            )
        ),
        SettingGroup(
            title = "Downloads",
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
