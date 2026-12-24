package hu.bbara.purefin.core.data

import hu.bbara.purefin.model.Library
import hu.bbara.purefin.model.Media
import kotlinx.coroutines.flow.StateFlow
import java.util.UUID

enum class HomeLoadState {
    LOADING,
    LOADED,

    /** The last refresh failed; content from the cache may still be there. */
    FAILED,
}

interface HomeRepository {
    val libraries: StateFlow<List<Library>>
    val suggestions: StateFlow<List<Media>>
    val continueWatching: StateFlow<List<Media>>
    val nextUp: StateFlow<List<Media>>
    val latestLibraryContent: StateFlow<Map<UUID, List<Media>>>
    val loadState: StateFlow<HomeLoadState>
    fun ensureReady()
    suspend fun refreshHomeData()
}
