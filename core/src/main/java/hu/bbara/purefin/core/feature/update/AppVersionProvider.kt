package hu.bbara.purefin.core.feature.update

interface AppVersionProvider {
    val versionCode: Long
    val versionName: String?
    val updateManifestUrl: String
}
