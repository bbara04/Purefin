package hu.bbara.purefin.ui.screen.settings.components

import android.util.TypedValue
import androidx.annotation.OptIn
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.text.Cue
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.SubtitleView
import hu.bbara.purefin.R
import hu.bbara.purefin.core.feature.settings.SettingsViewModel
import hu.bbara.purefin.core.player.model.SubtitleStyleSettings
import hu.bbara.purefin.core.settings.SettingsOptions
import hu.bbara.purefin.ui.screen.player.applyStyleSettings

private const val PREVIEW_TEXT_SIZE_SP = 16f

/** Sample text drawn by the player's subtitle view, on a mid gray "video" so every color shows. */
@OptIn(UnstableApi::class)
@Composable
fun SubtitlePreview(viewModel: SettingsViewModel) {
    val size by viewModel.value(SettingsOptions.subtitleSize)
        .collectAsStateWithLifecycle(SettingsOptions.subtitleSize.defaultValue)
    val textColor by viewModel.value(SettingsOptions.subtitleTextColor)
        .collectAsStateWithLifecycle(SettingsOptions.subtitleTextColor.defaultValue)
    val background by viewModel.value(SettingsOptions.subtitleBackground)
        .collectAsStateWithLifecycle(SettingsOptions.subtitleBackground.defaultValue)
    val edge by viewModel.value(SettingsOptions.subtitleEdge)
        .collectAsStateWithLifecycle(SettingsOptions.subtitleEdge.defaultValue)
    val sample = stringResource(R.string.settings_subtitle_preview_sample)

    AndroidView(
        factory = { context -> SubtitleView(context) },
        update = { view ->
            view.applyStyleSettings(SubtitleStyleSettings(size, textColor, background, edge))
            view.setFixedTextSize(TypedValue.COMPLEX_UNIT_SP, PREVIEW_TEXT_SIZE_SP * size.scale)
            view.setCues(listOf(Cue.Builder().setText(sample).build()))
        },
        modifier = Modifier
            .fillMaxWidth()
            .height(96.dp)
            .clip(MaterialTheme.shapes.medium)
            .background(Color.DarkGray)
    )
}
