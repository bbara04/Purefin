package hu.bbara.purefin.data.jellyfin.playback

import org.jellyfin.sdk.model.api.DeviceProfile
import org.jellyfin.sdk.model.api.DirectPlayProfile
import org.jellyfin.sdk.model.api.DlnaProfileType
import org.jellyfin.sdk.model.api.MediaStreamProtocol
import org.jellyfin.sdk.model.api.SubtitleDeliveryMethod
import org.jellyfin.sdk.model.api.SubtitleProfile
import org.jellyfin.sdk.model.api.TranscodingProfile

internal object JellyfinChromecastDeviceProfile {
    private const val profileName = "Purefin Chromecast"
    private const val maxStreamingBitrate = 20_000_000
    private const val maxStaticBitrate = 20_000_000
    private const val maxMusicTranscodingBitrate = 384_000

    private val directPlayProfiles = listOf(
        DirectPlayProfile(
            type = DlnaProfileType.VIDEO,
            container = "mp4,m4v",
            videoCodec = "h264",
            audioCodec = "aac,mp3,opus,flac,vorbis",
        ),
        DirectPlayProfile(
            type = DlnaProfileType.VIDEO,
            container = "webm",
            videoCodec = "h264,vp8,vp9",
            audioCodec = "aac,mp3,opus,flac,vorbis",
        ),
    )

    private val transcodingProfiles = listOf(
        TranscodingProfile(
            type = DlnaProfileType.VIDEO,
            container = "ts",
            videoCodec = "h264",
            audioCodec = "aac",
            protocol = MediaStreamProtocol.HLS,
            maxAudioChannels = "2",
            conditions = emptyList(),
        ),
    )

    private val subtitleProfiles = listOf(
        SubtitleProfile(format = "vtt", method = SubtitleDeliveryMethod.EXTERNAL),
        SubtitleProfile(format = "pgssub", method = SubtitleDeliveryMethod.ENCODE),
        SubtitleProfile(format = "dvdsub", method = SubtitleDeliveryMethod.ENCODE),
        SubtitleProfile(format = "dvbsub", method = SubtitleDeliveryMethod.ENCODE),
    )

    fun create(): DeviceProfile = DeviceProfile(
        name = profileName,
        directPlayProfiles = directPlayProfiles,
        transcodingProfiles = transcodingProfiles,
        containerProfiles = emptyList(),
        codecProfiles = emptyList(),
        subtitleProfiles = subtitleProfiles,
        maxStreamingBitrate = maxStreamingBitrate,
        maxStaticBitrate = maxStaticBitrate,
        musicStreamingTranscodingBitrate = maxMusicTranscodingBitrate,
    )
}
