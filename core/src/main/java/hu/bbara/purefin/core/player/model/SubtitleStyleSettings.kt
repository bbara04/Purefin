package hu.bbara.purefin.core.player.model

import hu.bbara.purefin.core.settings.SettingsOptions
import hu.bbara.purefin.core.settings.SubtitleBackground
import hu.bbara.purefin.core.settings.SubtitleEdge
import hu.bbara.purefin.core.settings.SubtitleSize
import hu.bbara.purefin.core.settings.SubtitleTextColor

data class SubtitleStyleSettings(
    val size: SubtitleSize = SettingsOptions.subtitleSize.defaultValue,
    val textColor: SubtitleTextColor = SettingsOptions.subtitleTextColor.defaultValue,
    val background: SubtitleBackground = SettingsOptions.subtitleBackground.defaultValue,
    val edge: SubtitleEdge = SettingsOptions.subtitleEdge.defaultValue,
    val keepEmbeddedStyles: Boolean = SettingsOptions.subtitleKeepEmbeddedStyles.defaultValue,
)
