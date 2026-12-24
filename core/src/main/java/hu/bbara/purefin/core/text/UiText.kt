package hu.bbara.purefin.core.text

import android.content.Context
import androidx.annotation.PluralsRes
import androidx.annotation.StringRes

/** A user-visible text that is resolved against resources only where it is displayed. */
sealed interface UiText {
    data class Raw(val value: String) : UiText
    data class Resource(@param:StringRes val id: Int, val args: List<Any> = emptyList()) : UiText
    data class Plural(
        @param:PluralsRes val id: Int,
        val count: Int,
        val args: List<Any> = listOf(count),
    ) : UiText
}

fun UiText.resolve(context: Context): String = when (this) {
    is UiText.Raw -> value
    is UiText.Resource ->
        if (args.isEmpty()) context.getString(id)
        else context.getString(id, *args.resolveArgs(context))
    is UiText.Plural -> context.resources.getQuantityString(id, count, *args.resolveArgs(context))
}

private fun List<Any>.resolveArgs(context: Context): Array<Any> =
    map { if (it is UiText) it.resolve(context) else it }.toTypedArray()
