package hu.bbara.purefin.data.offline

private val LEGACY_PLACEHOLDERS = setOf("NR", "No synopsis available", "No synopsis available.")

/** Older versions stored placeholder texts for missing values; a missing value is empty now. */
internal fun String.withoutPlaceholder(): String = if (this in LEGACY_PLACEHOLDERS) "" else this
