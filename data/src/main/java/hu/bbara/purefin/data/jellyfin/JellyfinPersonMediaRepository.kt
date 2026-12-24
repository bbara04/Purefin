package hu.bbara.purefin.data.jellyfin

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import hu.bbara.purefin.core.data.PersonMedia
import hu.bbara.purefin.core.data.PersonMediaRepository
import hu.bbara.purefin.core.data.UserSessionRepository
import hu.bbara.purefin.data.converter.toMovie
import hu.bbara.purefin.data.converter.toSeries
import hu.bbara.purefin.data.jellyfin.client.JellyfinApiClient
import kotlinx.coroutines.flow.first
import org.jellyfin.sdk.model.api.BaseItemKind
import java.util.UUID
import javax.inject.Inject

class JellyfinPersonMediaRepository @Inject constructor(
    private val jellyfinApiClient: JellyfinApiClient,
    private val userSessionRepository: UserSessionRepository,
    @ApplicationContext private val context: Context,
) : PersonMediaRepository {

    override suspend fun getPersonMedia(personId: UUID): PersonMedia {
        val items = jellyfinApiClient.getItemsByPerson(personId)
        val serverUrl = userSessionRepository.serverUrl.first()
        return PersonMedia(
            movies = items.filter { it.type == BaseItemKind.MOVIE }.mapNotNull { it.toMovie(context, serverUrl) },
            series = items.filter { it.type == BaseItemKind.SERIES }.mapNotNull { it.toSeries(context, serverUrl) },
        )
    }
}
