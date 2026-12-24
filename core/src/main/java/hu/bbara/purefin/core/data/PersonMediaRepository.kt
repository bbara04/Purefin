package hu.bbara.purefin.core.data

import hu.bbara.purefin.model.Movie
import hu.bbara.purefin.model.Series
import java.util.UUID

interface PersonMediaRepository {
    /** Movies and series the person took part in. Throws on failure. */
    suspend fun getPersonMedia(personId: UUID): PersonMedia
}

data class PersonMedia(
    val movies: List<Movie>,
    val series: List<Series>,
)
