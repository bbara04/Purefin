package hu.bbara.purefin.model

/** The only format used for episode numbers, e.g. "S1 · E5". */
fun episodeLabel(seasonIndex: Int, episodeIndex: Int): String = "S$seasonIndex · E$episodeIndex"
