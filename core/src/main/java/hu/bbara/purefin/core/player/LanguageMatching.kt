package hu.bbara.purefin.core.player

import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import androidx.media3.common.util.Util

/** Compares the languages of two ISO 639 codes, so that "ger", "deu" and "de-AT" all match "de". */
@OptIn(UnstableApi::class)
fun isSameLanguage(trackLanguage: String?, preferredLanguage: String): Boolean {
    val language = Util.normalizeLanguageCode(trackLanguage ?: return false) ?: return false
    return language.substringBefore('-') ==
        Util.normalizeLanguageCode(preferredLanguage)?.substringBefore('-')
}
