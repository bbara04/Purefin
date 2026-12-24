package hu.bbara.purefin.ui.common.media

import androidx.annotation.StringRes
import hu.bbara.purefin.core.ui.R

@StringRes
fun mediaPlayButtonText(progressPercent: Double?, watched: Boolean?): Int {
    return if ((progressPercent ?: 0.0) > 0.0 && watched?.not() == true) R.string.details_resume else R.string.details_play
}

fun mediaPlaybackProgress(progressPercent: Double?): Float {
    return progressPercent?.div(100)?.toFloat() ?: 0f
}
