package hu.bbara.purefin.core.feature.update

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import hu.bbara.purefin.core.download.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.Request
import javax.inject.Inject

class AppUpdateRepository @Inject constructor(
    private val appVersionProvider: AppVersionProvider,
    @ApplicationContext private val context: Context
) {
    private val client = OkHttpClient()
    private val json = Json { ignoreUnknownKeys = true }

    suspend fun checkForUpdate(): AppUpdateInfo? {
        val manifestUrl = appVersionProvider.updateManifestUrl
        if (manifestUrl.isBlank()) {
            throw IllegalStateException(context.getString(R.string.app_update_manifest_not_configured))
        }

        val manifest = withContext(Dispatchers.IO) { fetchManifest(manifestUrl) }
        if (manifest.versionCode <= appVersionProvider.versionCode) {
            return null
        }

        return AppUpdateInfo(
            versionCode = manifest.versionCode,
            versionName = manifest.versionName,
            releaseNotes = manifest.releaseNotes,
            apkUrl = manifest.apkUrl,
            manifestUrl = manifestUrl,
            sha256 = manifest.sha256,
            currentVersionCode = appVersionProvider.versionCode,
            currentVersionName = appVersionProvider.versionName
        )
    }

    private fun fetchManifest(manifestUrl: String): AppUpdateManifest {
        val request = Request.Builder()
            .url(manifestUrl)
            .build()
        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                throw IllegalStateException(context.getString(R.string.app_update_check_failed_http, response.code))
            }
            val body = response.body?.string() ?: throw IllegalStateException(context.getString(R.string.app_update_manifest_empty))
            return json.decodeFromString<AppUpdateManifest>(body)
        }
    }
}

@Serializable
private data class AppUpdateManifest(
    val versionCode: Long,
    val versionName: String? = null,
    val apkUrl: String,
    val releaseNotes: String? = null,
    val sha256: String? = null
)
