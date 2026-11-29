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
