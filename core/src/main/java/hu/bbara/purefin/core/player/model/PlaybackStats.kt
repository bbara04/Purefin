package hu.bbara.purefin.core.player.model

import hu.bbara.purefin.core.data.PlaybackMethod

data class PlaybackStats(
    val playMethod: PlaybackMethod? = null,
    val transcodeReasons: List<String> = emptyList(),
    val videoCodec: String? = null,
    val videoWidth: Int? = null,
    val videoHeight: Int? = null,
    val videoFrameRate: Float? = null,
    val videoBitrate: Int? = null,
    val audioCodec: String? = null,
    val audioChannels: Int? = null,
    val audioBitrate: Int? = null,
)
