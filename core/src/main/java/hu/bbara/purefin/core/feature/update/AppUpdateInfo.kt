package hu.bbara.purefin.core.feature.update

data class AppUpdateInfo(
    val versionCode: Long,
    val versionName: String?,
    val releaseNotes: String?,
    val apkUrl: String,
    val manifestUrl: String,
    val sha256: String? = null,
    val currentVersionCode: Long = 0L,
    val currentVersionName: String? = null
)
