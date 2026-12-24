package hu.bbara.purefin.core.settings

import hu.bbara.purefin.core.download.R
import hu.bbara.purefin.core.text.UiText
import hu.bbara.purefin.model.Settings

/** Library ids in the order the user arranged the home screen, comma separated. */
val homeLibraryOrder = StringSetting(
    key = "home_library_order",
    title = UiText.Resource(R.string.settings_section_home_screen),
    defaultValue = ""
)

/** Sorts [items] by the saved home library order; unknown ids keep their place at the end. */
fun <T> Settings.sortByHomeLibraryOrder(items: List<T>, id: (T) -> String): List<T> {
    val order = stringSettings[homeLibraryOrder.key]
        ?.split(',')
        ?.withIndex()
        ?.associate { (index, libraryId) -> libraryId to index }
        ?: return items
    return items.sortedBy { order[id(it)] ?: Int.MAX_VALUE }
}
