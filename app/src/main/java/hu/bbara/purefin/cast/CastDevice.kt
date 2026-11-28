package hu.bbara.purefin.cast

enum class CastDeviceType { Tv, Speaker, Group, Other }

/** A Cast receiver found on the network. */
data class CastDevice(
    val id: String,
    val name: String,
    val description: String?,
    val type: CastDeviceType,
    val isSelected: Boolean,
    val isConnecting: Boolean,
)

sealed interface CastConnectionState {
    data object Disconnected : CastConnectionState
    data class Connecting(val deviceName: String) : CastConnectionState
    data class Connected(val deviceName: String) : CastConnectionState
}
