package hu.bbara.purefin.core.data

import hu.bbara.purefin.model.Episode
import java.util.UUID

interface NextEpisodeResolver {
    /**
     * The episode "Play" on a series should start: the in-progress episode, else Next Up,
     * else the first unwatched, else the first episode. Null when no episode is known.
     */
    suspend fun resolve(seriesId: UUID): Episode?
}
