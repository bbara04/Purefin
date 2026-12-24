package hu.bbara.purefin.data.jellyfin.playback

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import dagger.hilt.android.qualifiers.ApplicationContext
import hu.bbara.purefin.core.settings.SettingsOptions
import hu.bbara.purefin.core.settings.SettingsRepository
import kotlinx.coroutines.flow.first
import javax.inject.Inject
import javax.inject.Singleton

/** Resolves the streaming quality limit that applies to the current network. */
@Singleton
class StreamingQualityProvider @Inject constructor(
    @ApplicationContext context: Context,
    private val settingsRepository: SettingsRepository,
) {
    private val connectivityManager = context.getSystemService(ConnectivityManager::class.java)

    /** The limit in bits per second, or null when the user chose no limit. */
    suspend fun maxBitrate(): Int? {
        val isMobileData = connectivityManager
            .getNetworkCapabilities(connectivityManager.activeNetwork)
            ?.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) == true
        val option = if (isMobileData) {
            SettingsOptions.maxStreamingQualityMobile
        } else {
            SettingsOptions.maxStreamingQualityWifi
        }
        return settingsRepository.value(option).first().bitrate
    }
}
