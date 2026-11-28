package hu.bbara.purefin.cast

import androidx.lifecycle.ViewModel
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.StateFlow
import javax.inject.Inject

/** Exposes the app-wide [CastManager] to composables. */
@HiltViewModel
class CastViewModel @Inject constructor(
    val castManager: CastManager,
) : ViewModel() {
    val devices: StateFlow<List<CastDevice>> = castManager.devices
    val connectionState: StateFlow<CastConnectionState> = castManager.connectionState
    val volume: StateFlow<Float> = castManager.volume

    fun startDiscovery() = castManager.startDiscovery()
    fun stopDiscovery() = castManager.stopDiscovery()
    fun selectDevice(id: String) = castManager.selectDevice(id)
    fun setVolume(volume: Float) = castManager.setVolume(volume)
    fun disconnect(stopCasting: Boolean) = castManager.disconnect(stopCasting)
}
