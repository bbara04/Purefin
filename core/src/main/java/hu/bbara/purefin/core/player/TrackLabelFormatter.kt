package hu.bbara.purefin.core.player

import android.content.Context
import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import androidx.media3.common.util.Util
import dagger.hilt.android.qualifiers.ApplicationContext
import hu.bbara.purefin.core.download.R
import java.util.Locale
import javax.inject.Inject

/** Formats the labels of audio, subtitle and video tracks. */
class TrackLabelFormatter @Inject constructor(
    @param:ApplicationContext private val context: Context,
) {

    /** E.g. "Hungarian · AC3 5.1". [codec] may be a codec name or a mime type. */
    fun audio(
        language: String?,
        title: String?,
        codec: String?,
        channelCount: Int?,
    ): String {
        val format = listOfNotNull(codecName(codec), channelName(channelCount)).joinToString(" ")
        val label = listOf(languageName(language), format)
            .filter { it.isNotEmpty() }
            .joinToString(SEPARATOR)
        return withTitle(label, title, language, channelCount = channelCount)
    }

    /** E.g. "English · Forced · SRT". */
    fun subtitle(
        language: String?,
        title: String?,
        codec: String?,
        forced: Boolean,
        external: Boolean = false,
        hearingImpaired: Boolean = false,
    ): String {
        val label = listOfNotNull(
            languageName(language),
            context.getString(R.string.track_forced).takeIf { forced },
            context.getString(R.string.track_sdh).takeIf { hearingImpaired },
            codecName(codec),
            context.getString(R.string.track_external).takeIf { external },
        ).joinToString(SEPARATOR)
        return withTitle(label, title, language, forced = forced, hearingImpaired = hearingImpaired)
    }

    /** E.g. "1080p"; falls back to the title, then to "Video [number]". */
    fun video(height: Int?, title: String?, number: Int): String =
        height?.let { context.getString(R.string.track_video_height, it) }
            ?: title?.takeIf { it.isNotBlank() }
            ?: context.getString(R.string.track_video_number, number)

    fun off(): String = context.getString(R.string.track_off)

    /** Display name of an ISO 639-1 or 639-2 (terminological or bibliographic) language code. */
    @OptIn(UnstableApi::class)
    fun languageName(language: String?): String {
        val code = language?.trim().orEmpty()
        if (code.isEmpty() || code.equals("und", ignoreCase = true)) {
            return context.getString(R.string.track_unknown)
        }
        val displayLocale = context.resources.configuration.locales[0]
        val name = Locale.forLanguageTag(Util.normalizeLanguageCode(code))
            .getDisplayLanguage(displayLocale)
        return name.ifBlank { code }.replaceFirstChar { it.titlecase(displayLocale) }
    }

    private fun channelName(channelCount: Int?): String? = when {
        channelCount == null || channelCount <= 0 -> null
        channelCount == 1 -> context.getString(R.string.track_mono)
        channelCount == 2 -> context.getString(R.string.track_stereo)
        channelCount == 6 -> context.getString(R.string.track_surround_5_1)
        channelCount == 8 -> context.getString(R.string.track_surround_7_1)
        else -> context.getString(R.string.track_channel_count, channelCount)
    }

    private fun codecName(codec: String?): String? {
        val value = codec?.lowercase(Locale.US)?.takeIf { it.isNotBlank() } ?: return null
        return CODEC_NAMES.firstOrNull { (keys, _) -> keys.any { it in value } }?.second
    }

    /** Appends the track's own title, but only when it says something the label does not. */
    private fun withTitle(
        label: String,
        title: String?,
        language: String?,
        channelCount: Int? = null,
        forced: Boolean = false,
        hearingImpaired: Boolean = false,
    ): String {
        val cleanTitle = title?.trim()?.takeIf { it.isNotEmpty() } ?: return label
        val covered = buildSet {
            addAll(tokens(label))
            addAll(IGNORED_TITLE_TOKENS)
            addAll(languageTokens(language))
            addAll(channelTokens(channelCount))
            CODEC_NAMES.filter { (_, name) -> name in label }.forEach { (keys, name) ->
                addAll(tokens(name))
                keys.forEach { addAll(tokens(it)) }
                addAll(CODEC_TITLE_ALIASES[name].orEmpty())
            }
            if (forced) add("forced")
            if (hearingImpaired) addAll(listOf("sdh", "cc", "hearing", "impaired"))
        }
        if (tokens(cleanTitle).all { it in covered }) return label
        return context.getString(R.string.track_label_with_title, label, cleanTitle)
    }

    @OptIn(UnstableApi::class)
    private fun languageTokens(language: String?): List<String> {
        val code = language?.trim()?.takeIf { it.isNotEmpty() } ?: return emptyList()
        val locale = Locale.forLanguageTag(Util.normalizeLanguageCode(code))
        val iso3 = runCatching { locale.isO3Language }.getOrNull()
        return listOfNotNull(code, locale.language, iso3).map { it.lowercase(Locale.US) } +
            tokens(locale.getDisplayLanguage(Locale.ENGLISH)) +
            tokens(locale.getDisplayLanguage(locale))
    }

    private fun channelTokens(channelCount: Int?): List<String> = when (channelCount) {
        1 -> listOf("mono", "1.0")
        2 -> listOf("stereo", "2.0")
        6 -> listOf("5.1", "surround")
        8 -> listOf("7.1", "surround")
        else -> emptyList()
    } + listOf("ch", "channel", "channels")

    // Dots are kept inside tokens so that "5.1" stays one token.
    private fun tokens(text: String): List<String> =
        text.lowercase(Locale.getDefault())
            .split(TOKEN_SEPARATOR)
            .map { it.trim('.') }
            .filter { it.isNotEmpty() }

    private companion object {
        const val SEPARATOR = " · "
        val TOKEN_SEPARATOR = Regex("[^\\p{L}\\p{M}\\p{N}.]+")
        val IGNORED_TITLE_TOKENS =
            listOf("default", "external", "und", "undefined", "unknown", "sub", "subs", "subtitle", "subtitles")

        // Ordered: the more specific keys have to come first (e.g. "eac3" before "ac3").
        val CODEC_NAMES: List<Pair<List<String>, String>> = listOf(
            listOf("truehd", "true-hd") to "TrueHD",
            listOf("eac3", "e-ac-3", "e-ac3", "ec-3", "ec+3") to "E-AC3",
            listOf("ac3", "ac-3") to "AC3",
            listOf("dts-hd", "dtshd", "dts.hd", "dts hd") to "DTS-HD",
            listOf("dts", "dca") to "DTS",
            listOf("alac") to "ALAC",
            listOf("flac") to "FLAC",
            listOf("opus") to "Opus",
            listOf("vorbis") to "Vorbis",
            listOf("mp3", "mpeg-l3", "audio/mpeg") to "MP3",
            listOf("aac", "mp4a") to "AAC",
            listOf("pcm", "audio/raw") to "PCM",
            listOf("subrip", "srt") to "SRT",
            listOf("ssa", "ass") to "ASS",
            listOf("pgs") to "PGS",
            listOf("dvbsub", "dvbsubs") to "DVB",
            listOf("dvdsub", "dvd_subtitle", "vobsub") to "DVD",
            listOf("vtt") to "VTT",
        )
        val CODEC_TITLE_ALIASES: Map<String, List<String>> = mapOf(
            "AC3" to listOf("dolby", "digital", "dd"),
            "E-AC3" to listOf("dolby", "digital", "plus", "dd"),
            "TrueHD" to listOf("dolby", "true", "hd"),
            "DTS-HD" to listOf("dts", "hd", "ma", "master"),
            "PGS" to listOf("pgssub", "hdmv"),
            "SRT" to listOf("subrip"),
        )
    }
}
