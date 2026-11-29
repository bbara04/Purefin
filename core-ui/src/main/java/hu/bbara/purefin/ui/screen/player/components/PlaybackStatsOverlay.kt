package hu.bbara.purefin.ui.screen.player.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import hu.bbara.purefin.core.data.PlaybackMethod
import hu.bbara.purefin.core.player.model.PlaybackStats
import hu.bbara.purefin.core.ui.R

@Composable
fun PlaybackStatsOverlay(
    stats: PlaybackStats,
    modifier: Modifier = Modifier
) {
    val unknown = stringResource(R.string.stats_unknown)
    val method = when (stats.playMethod) {
        PlaybackMethod.DIRECT_PLAY -> stringResource(R.string.stats_method_direct_play)
        PlaybackMethod.DIRECT_STREAM -> stringResource(R.string.stats_method_direct_stream)
        PlaybackMethod.TRANSCODE -> stringResource(R.string.stats_method_transcode)
        null -> unknown
    }
    val resolution = if (stats.videoWidth != null && stats.videoHeight != null) {
        "${stats.videoWidth}x${stats.videoHeight}"
    } else {
        unknown
    }
    val frameRate = stats.videoFrameRate?.let { "%.2f fps".format(it) } ?: unknown
    val videoBitrate = stats.videoBitrate?.let { "${it / 1000} kbps" } ?: unknown
    val audioChannels = stats.audioChannels?.let { "${it}ch" } ?: unknown
    val audioBitrate = stats.audioBitrate?.let { "${it / 1000} kbps" } ?: unknown

    Surface(
        modifier = modifier,
        shape = MaterialTheme.shapes.small,
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.7f),
        contentColor = MaterialTheme.colorScheme.onSurface
    ) {
        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
            StatsLine(stringResource(R.string.stats_method, method))
            if (stats.transcodeReasons.isNotEmpty()) {
                StatsLine(stringResource(R.string.stats_reasons, stats.transcodeReasons.joinToString(", ")))
            }
            StatsLine(
                stringResource(
                    R.string.stats_video,
                    stats.videoCodec ?: unknown,
                    resolution,
                    frameRate,
                    videoBitrate
                )
            )
            StatsLine(
                stringResource(
                    R.string.stats_audio,
                    stats.audioCodec ?: unknown,
                    audioChannels,
                    audioBitrate
                )
            )
        }
    }
}

@Composable
private fun StatsLine(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelSmall,
        fontFamily = FontFamily.Monospace
    )
}
