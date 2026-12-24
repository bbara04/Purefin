package hu.bbara.purefin.core.feature.content.person

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import hu.bbara.purefin.core.data.NetworkMonitor
import hu.bbara.purefin.core.data.PersonMedia
import hu.bbara.purefin.core.data.PersonMediaRepository
import hu.bbara.purefin.core.navigation.MovieDto
import hu.bbara.purefin.core.navigation.NavigationManager
import hu.bbara.purefin.core.navigation.Route
import hu.bbara.purefin.core.navigation.SeriesDto
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import timber.log.Timber
import java.util.UUID
import javax.inject.Inject

sealed interface PersonMediaState {
    data object Loading : PersonMediaState
    data class Loaded(val media: PersonMedia) : PersonMediaState
    data object Failed : PersonMediaState
}

@HiltViewModel
class PersonViewModel @Inject constructor(
    private val personMediaRepository: PersonMediaRepository,
    private val navigationManager: NavigationManager,
    networkMonitor: NetworkMonitor,
) : ViewModel() {

    val isOnline: StateFlow<Boolean> = networkMonitor.isOnline
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false)

    private val _media = MutableStateFlow<PersonMediaState>(PersonMediaState.Loading)
    val media: StateFlow<PersonMediaState> = _media.asStateFlow()

    private var loadJob: Job? = null

    fun load(personId: UUID) {
        loadJob?.cancel()
        _media.value = PersonMediaState.Loading
        loadJob = viewModelScope.launch {
            _media.value = try {
                PersonMediaState.Loaded(personMediaRepository.getPersonMedia(personId))
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                Timber.w(error, "Failed to load media of person $personId")
                PersonMediaState.Failed
            }
        }
    }

    fun onMovieClick(movieId: UUID) {
        navigationManager.navigate(Route.MovieRoute(MovieDto(id = movieId)))
    }

    fun onSeriesClick(seriesId: UUID) {
        navigationManager.navigate(Route.SeriesRoute(SeriesDto(id = seriesId)))
    }
}
