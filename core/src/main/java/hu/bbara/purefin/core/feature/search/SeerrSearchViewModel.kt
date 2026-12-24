package hu.bbara.purefin.core.feature.search

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import hu.bbara.purefin.core.data.SeerrError
import hu.bbara.purefin.core.data.SeerrException
import hu.bbara.purefin.core.data.SeerrMedia
import hu.bbara.purefin.core.data.SeerrRepository
import hu.bbara.purefin.core.data.SeerrSeason
import hu.bbara.purefin.core.data.SeerrStatus
import hu.bbara.purefin.model.MediaKind
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class SeerrSearchState(
    val isConnected: Boolean = false,
    val isLoading: Boolean = false,
    val results: List<SeerrMedia> = emptyList(),
    val error: SeerrError? = null,
)

/** State of the request sheet. The sheet is open while [media] is not null. */
data class SeerrRequestState(
    val media: SeerrMedia? = null,
    val isLoadingSeasons: Boolean = false,
    val seasons: List<SeerrSeason> = emptyList(),
    val seasonsError: SeerrError? = null,
    val selectedSeasons: Set<Int> = emptySet(),
    val isRequesting: Boolean = false,
    val requestError: SeerrError? = null,
)

@HiltViewModel
class SeerrSearchViewModel @Inject constructor(
    private val seerrRepository: SeerrRepository,
) : ViewModel() {

    private val query = MutableStateFlow("")
    private val retryCount = MutableStateFlow(0)

    private val _results = MutableStateFlow(SeerrSearchState())
    val results: StateFlow<SeerrSearchState> = _results.asStateFlow()

    private val _requestState = MutableStateFlow(SeerrRequestState())
    val requestState: StateFlow<SeerrRequestState> = _requestState.asStateFlow()

    /** Emits the title of the media after it has been requested. */
    private val _snackbarMessages = MutableSharedFlow<String>()
    val snackbarMessages: SharedFlow<String> = _snackbarMessages.asSharedFlow()

    private var seasonsJob: Job? = null

    init {
        viewModelScope.launch {
            combine(
                query,
                seerrRepository.serverUrl.distinctUntilChanged(),
                retryCount,
            ) { query, serverUrl, retryCount -> Triple(query, serverUrl, retryCount) }
                .collectLatest { (query, serverUrl, _) -> load(query, isConnected = serverUrl != null) }
        }
    }

    fun search(query: String) {
        this.query.value = query.trim()
    }

    fun retry() {
        retryCount.update { it + 1 }
    }

    fun select(media: SeerrMedia) {
        seasonsJob?.cancel()
        val isSeries = media.type == MediaKind.SERIES
        _requestState.value = SeerrRequestState(media = media, isLoadingSeasons = isSeries)
        if (!isSeries) return
        seasonsJob = viewModelScope.launch {
            try {
                val seasons = seerrRepository.getSeasons(media.id)
                _requestState.update { state ->
                    state.copy(
                        isLoadingSeasons = false,
                        seasons = seasons,
                        selectedSeasons = seasons.selectableNumbers(),
                    )
                }
            } catch (e: SeerrException) {
                _requestState.update { it.copy(isLoadingSeasons = false, seasonsError = e.error) }
            }
        }
    }

    fun dismiss() {
        seasonsJob?.cancel()
        _requestState.value = SeerrRequestState()
    }

    fun toggleSeason(number: Int) {
        _requestState.update { state ->
            if (state.isRequesting || number !in state.seasons.selectableNumbers()) return@update state
            val selected = if (number in state.selectedSeasons) {
                state.selectedSeasons - number
            } else {
                state.selectedSeasons + number
            }
            state.copy(selectedSeasons = selected, requestError = null)
        }
    }

    fun toggleAllSeasons() {
        _requestState.update { state ->
            if (state.isRequesting) return@update state
            val selectable = state.seasons.selectableNumbers()
            val selected = if (state.selectedSeasons.containsAll(selectable)) emptySet() else selectable
            state.copy(selectedSeasons = selected, requestError = null)
        }
    }

    fun request() {
        val state = _requestState.value
        val media = state.media ?: return
        if (state.isRequesting) return
        val isSeries = media.type == MediaKind.SERIES
        if (isSeries && state.selectedSeasons.isEmpty()) return
        if (!isSeries && media.status == SeerrStatus.REQUESTED) return

        _requestState.value = state.copy(isRequesting = true, requestError = null)
        viewModelScope.launch {
            try {
                seerrRepository.request(media, state.selectedSeasons.sorted())
                markRequested(media)
                if (_requestState.value.media?.isSameAs(media) == true) dismiss()
                _snackbarMessages.emit(media.title)
            } catch (e: SeerrException) {
                if (e.error == SeerrError.ALREADY_REQUESTED && !isSeries) markRequested(media)
                _requestState.update {
                    if (it.media?.isSameAs(media) == true) {
                        it.copy(isRequesting = false, requestError = e.error)
                    } else {
                        it
                    }
                }
            }
        }
    }

    private suspend fun load(query: String, isConnected: Boolean) {
        if (!isConnected || query.length < MIN_QUERY_LENGTH) {
            _results.value = SeerrSearchState(isConnected = isConnected)
            return
        }
        _results.value = SeerrSearchState(isConnected = true, isLoading = true)
        delay(DEBOUNCE_MILLIS)
        _results.value = try {
            SeerrSearchState(isConnected = true, results = seerrRepository.search(query))
        } catch (e: SeerrException) {
            SeerrSearchState(isConnected = true, error = e.error)
        }
    }

    private fun markRequested(media: SeerrMedia) {
        _results.update { state ->
            state.copy(
                results = state.results.map {
                    if (it.isSameAs(media)) it.copy(status = SeerrStatus.REQUESTED) else it
                }
            )
        }
        _requestState.update { state ->
            if (state.media?.isSameAs(media) == true) {
                state.copy(media = state.media.copy(status = SeerrStatus.REQUESTED))
            } else {
                state
            }
        }
    }

    // TMDB ids are only unique per media type.
    private fun SeerrMedia.isSameAs(other: SeerrMedia) = id == other.id && type == other.type

    private fun List<SeerrSeason>.selectableNumbers(): Set<Int> =
        filter { it.status == SeerrStatus.NOT_REQUESTED }.map { it.number }.toSet()

    private companion object {
        const val MIN_QUERY_LENGTH = 2
        const val DEBOUNCE_MILLIS = 500L
    }
}
