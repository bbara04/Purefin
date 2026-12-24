package hu.bbara.purefin.core.feature.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import hu.bbara.purefin.core.download.R
import hu.bbara.purefin.core.data.AuthenticationRepository
import hu.bbara.purefin.core.text.UiText
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class QuickConnectAuthorizeViewModel @Inject constructor(
    private val authenticationRepository: AuthenticationRepository,
) : ViewModel() {
    sealed interface Result {
        data object Success : Result
        data class Error(val message: UiText) : Result
    }

    private val _code = MutableStateFlow("")
    val code: StateFlow<String> = _code.asStateFlow()
    private val _isSubmitting = MutableStateFlow(false)
    val isSubmitting: StateFlow<Boolean> = _isSubmitting.asStateFlow()
    private val _result = MutableStateFlow<Result?>(null)
    val result: StateFlow<Result?> = _result.asStateFlow()

    fun onCodeChange(value: String) {
        _code.value = value.filter { it.isDigit() }.take(CODE_LENGTH)
        _result.value = null
    }

    fun authorize() {
        if (_isSubmitting.value || _code.value.isBlank()) return
        _isSubmitting.value = true
        _result.value = null
        viewModelScope.launch {
            val authorized = authenticationRepository.authorizeQuickConnect(_code.value)
            _result.value = if (authorized) {
                Result.Success
            } else {
                Result.Error(UiText.Resource(R.string.login_error_quick_connect_code))
            }
            _isSubmitting.value = false
        }
    }

    fun reset() {
        _code.value = ""
        _isSubmitting.value = false
        _result.value = null
    }

    private companion object {
        const val CODE_LENGTH = 6
    }
}
