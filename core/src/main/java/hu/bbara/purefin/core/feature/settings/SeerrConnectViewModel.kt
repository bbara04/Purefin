package hu.bbara.purefin.core.feature.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import hu.bbara.purefin.core.data.SeerrError
import hu.bbara.purefin.core.data.SeerrException
import hu.bbara.purefin.core.data.SeerrRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class SeerrConnectViewModel @Inject constructor(
    private val seerrRepository: SeerrRepository,
) : ViewModel() {
    sealed interface Result {
        /** Connected successfully. */
        data object Success : Result
        data object Disconnected : Result
        data class Error(val error: SeerrError) : Result
    }

    val connectedServerUrl: StateFlow<String?> = seerrRepository.serverUrl
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = null
        )

    private val _url = MutableStateFlow("")
    val url: StateFlow<String> = _url.asStateFlow()
    private val _isSubmitting = MutableStateFlow(false)
    val isSubmitting: StateFlow<Boolean> = _isSubmitting.asStateFlow()
    private val _result = MutableStateFlow<Result?>(null)
    val result: StateFlow<Result?> = _result.asStateFlow()

    fun onUrlChange(value: String) {
        _url.value = value
        _result.value = null
    }

    fun connect() {
        val url = _url.value.trim()
        if (url.isBlank()) return
        submit(Result.Success) { seerrRepository.connect(url) }
    }

    fun disconnect() {
        submit(Result.Disconnected) { seerrRepository.disconnect() }
    }

    fun reset() {
        _url.value = ""
        _isSubmitting.value = false
        _result.value = null
    }

    private fun submit(successResult: Result, action: suspend () -> Unit) {
        if (_isSubmitting.value) return
        _isSubmitting.value = true
        _result.value = null
        viewModelScope.launch {
            _result.value = try {
                action()
                successResult
            } catch (e: SeerrException) {
                Result.Error(e.error)
            }
            _isSubmitting.value = false
        }
    }
}
