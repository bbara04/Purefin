package hu.bbara.purefin.core.text

import hu.bbara.purefin.core.download.R
import hu.bbara.purefin.model.Season
import hu.bbara.purefin.model.isUncategorizedSeason

/** The synthetic uncategorized season is stored with an English name, so it is localized here. */
fun Season.displayName(): UiText =
    if (isUncategorizedSeason(id, seriesId)) UiText.Resource(R.string.season_uncategorized)
    else UiText.Raw(name)
