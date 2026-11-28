package hu.bbara.purefin.cast

import androidx.lifecycle.ViewModel
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject

/** Exposes the app-wide [CastManager] to composables. */
@HiltViewModel
class CastViewModel @Inject constructor(
    val castManager: CastManager,
) : ViewModel()
