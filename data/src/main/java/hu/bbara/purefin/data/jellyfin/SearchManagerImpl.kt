package hu.bbara.purefin.data.jellyfin

import hu.bbara.purefin.core.data.SearchManager
import hu.bbara.purefin.core.data.UserSessionRepository
import hu.bbara.purefin.data.jellyfin.client.JellyfinApiClient
import hu.bbara.purefin.core.feature.search.SearchResult
import hu.bbara.purefin.core.image.ArtworkKind
import hu.bbara.purefin.core.image.ImageUrlBuilder
import hu.bbara.purefin.model.Genre
import hu.bbara.purefin.model.MediaKind
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import org.jellyfin.sdk.model.api.BaseItemDto
import org.jellyfin.sdk.model.api.BaseItemKind
import timber.log.Timber
import javax.inject.Inject
import javax.inject.Singleton

private const val TAG = "SearchManagerImpl"

@Singleton
class SearchManagerImpl @Inject constructor(
    private val jellyfinApiClient: JellyfinApiClient,
    private val userSessionRepository: UserSessionRepository
) : SearchManager {

    private suspend fun getServerUrl(): String {
        return userSessionRepository.serverUrl.first()
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val searchTerm = MutableStateFlow("")
    private val selectedGenres = MutableStateFlow<Set<String>>(emptySet())
    private val _genres = MutableStateFlow<Set<Genre>>(emptySet())

    override val searchResult: StateFlow<List<SearchResult>> =
        combine(searchTerm, selectedGenres) { searchTerm, genres ->
            search(searchTerm, genres)
        }.stateIn(scope, SharingStarted.Eagerly, emptyList())

    override val genres: StateFlow<Set<Genre>> = _genres.asStateFlow()

    init {
        scope.launch {
            try {
                _genres.value = jellyfinApiClient.getGenres()
                    .mapNotNull { it.name }
                    .map { Genre(name = it) }
                    .toSet()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.tag(TAG).w(e, "Loading genres failed")
            }
        }
    }

    fun clear() {
        searchTerm.value = ""
        selectedGenres.value = emptySet()
        _genres.value = emptySet()
    }

    override fun setGenres(genres: Set<String>) {
        selectedGenres.value = genres
    }

    override fun setSearchTerm(searchTerm: String) {
        this.searchTerm.value = searchTerm
    }

    private suspend fun search(searchTerm: String, genres: Set<String>): List<SearchResult> {
        return try {
            searchOrThrow(searchTerm, genres)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Timber.tag(TAG).w(e, "Search failed")
            emptyList()
        }
    }

    private suspend fun searchOrThrow(searchTerm: String, genres: Set<String>): List<SearchResult> {
        if (searchTerm.isNotEmpty()) {
            val searchBySearchTerm = jellyfinApiClient.searchBySearchTerm(searchTerm)
            return searchBySearchTerm.mapNotNull { it.toSearchResult() }
        }
        if (genres.isNotEmpty()) {
            val searchByGenre = jellyfinApiClient.searchByGenre(genres)
            return searchByGenre.mapNotNull { it.toSearchResult() }
        }
        return emptyList()
    }

    private suspend fun BaseItemDto.toSearchResult(): SearchResult? {
        val resultTitle = name ?: run {
            Timber.tag(TAG).w("Skipping search result without name: $id")
            return null
        }
        val mediaKind = when (type) {
            BaseItemKind.MOVIE -> MediaKind.MOVIE
            BaseItemKind.SERIES -> MediaKind.SERIES
            else -> {
                Timber.tag(TAG).w("Skipping search result with unsupported type $type: $id")
                return null
            }
        }
        return SearchResult(
            id = id,
            title = resultTitle,
            posterUrl = ImageUrlBuilder.toImageUrl(
                url = getServerUrl(),
                itemId = id,
                artworkKind = ArtworkKind.PRIMARY
            ),
            type = mediaKind
        )
    }


}
