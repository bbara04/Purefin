package hu.bbara.purefin.core.update

import android.app.PendingIntent
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.IntentSender
import android.content.pm.PackageInstaller
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import dagger.hilt.android.qualifiers.ApplicationContext
import hu.bbara.purefin.core.download.R
import hu.bbara.purefin.core.feature.update.AppUpdateInfo
import hu.bbara.purefin.core.feature.update.AppUpdateInstaller
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import timber.log.Timber
import java.io.File
import java.security.MessageDigest
import javax.inject.Inject

class AndroidAppUpdateInstaller @Inject constructor(
    @ApplicationContext context: Context
) : AppUpdateInstaller {
    private val appContext = context.applicationContext
    private val client = OkHttpClient()

    override suspend fun installUpdate(update: AppUpdateInfo): String {
        if (!appContext.packageManager.canRequestPackageInstalls()) {
            openInstallPermissionSettings()
            return appContext.getString(R.string.app_update_allow_installs)
        }

        val apkFile = withContext(Dispatchers.IO) {
            downloadApk(update)
                .also { validateApk(it, update) }
        }

        withContext(Dispatchers.IO) {
            commitInstallSession(apkFile, update.versionCode)
        }

        val versionLabel = update.versionName?.takeIf { it.isNotBlank() } ?: update.versionCode.toString()
        return appContext.getString(R.string.app_update_downloaded, appLabel(), versionLabel)
    }

    private fun downloadApk(update: AppUpdateInfo): File {
        val apkUrl = update.manifestUrl.toHttpUrl().resolve(update.apkUrl)
            ?: throw IllegalStateException(appContext.getString(R.string.app_update_apk_url_invalid))
        if (!apkUrl.isHttps) {
            throw IllegalStateException(appContext.getString(R.string.app_update_https_required))
        }
        val request = Request.Builder()
            .url(apkUrl)
            .build()
        val updateDir = appContext.cacheDir.resolve("updates")
        updateDir.mkdirs()
        updateDir.listFiles()?.forEach { it.delete() }
        val apkFile = File(updateDir, "purefin-${update.versionCode}.apk")

        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                throw IllegalStateException(appContext.getString(R.string.app_update_download_failed_http, response.code))
            }
            if (!response.request.url.isHttps) {
                throw IllegalStateException(appContext.getString(R.string.app_update_https_required))
            }
            val body = response.body ?: throw IllegalStateException(appContext.getString(R.string.app_update_download_empty))
            body.byteStream().use { input ->
                apkFile.outputStream().use { output ->
                    input.copyTo(output)
                }
            }
        }

        return apkFile
    }

    private fun validateApk(apkFile: File, update: AppUpdateInfo) {
        try {
            val packageInfo = appContext.packageManager.getPackageArchiveInfo(apkFile.absolutePath, 0)
                ?: throw IllegalStateException(appContext.getString(R.string.app_update_invalid_apk))
            if (packageInfo.packageName != appContext.packageName) {
                throw IllegalStateException(appContext.getString(R.string.app_update_different_app))
            }
            val apkVersionCode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                packageInfo.longVersionCode
            } else {
                @Suppress("DEPRECATION")
                packageInfo.versionCode.toLong()
            }
            if (apkVersionCode != update.versionCode) {
                throw IllegalStateException(appContext.getString(R.string.app_update_version_mismatch))
            }
            if (apkVersionCode <= update.currentVersionCode) {
                throw IllegalStateException(appContext.getString(R.string.app_update_not_newer))
            }

            val expectedSha256 = update.sha256?.trim()?.takeIf { it.isNotEmpty() }
            if (expectedSha256 == null) {
                Timber.w("Update feed has no sha256, skipping checksum verification")
            } else if (!sha256(apkFile).equals(expectedSha256, ignoreCase = true)) {
                throw IllegalStateException(appContext.getString(R.string.app_update_checksum_mismatch))
            }
        } catch (e: Exception) {
            apkFile.delete()
            throw e
        }
    }

    private fun sha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
            while (true) {
                val read = input.read(buffer)
                if (read < 0) break
                digest.update(buffer, 0, read)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    private fun commitInstallSession(apkFile: File, versionCode: Long) {
        val installer = appContext.packageManager.packageInstaller
        val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL).apply {
            setAppPackageName(appContext.packageName)
            setInstallReason(PackageManager.INSTALL_REASON_USER)
            setSize(apkFile.length())
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_REQUIRED)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                setPackageSource(PackageInstaller.PACKAGE_SOURCE_DOWNLOADED_FILE)
            }
        }
        val sessionId = installer.createSession(params)
        try {
            installer.openSession(sessionId).use { session ->
                apkFile.inputStream().use { input ->
                    session.openWrite("purefin-$versionCode.apk", 0, apkFile.length()).use { output ->
                        input.copyTo(output)
                        session.fsync(output)
                    }
                }
                session.commit(statusReceiver(sessionId))
            }
        } catch (e: Exception) {
            installer.abandonSession(sessionId)
            throw e
        }
    }

    private fun statusReceiver(sessionId: Int): IntentSender {
        val intent = Intent(appContext, AppUpdateInstallReceiver::class.java)
        val pendingIntent = PendingIntent.getBroadcast(
            appContext,
            sessionId,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE
        )
        return pendingIntent.intentSender
    }

    private fun openInstallPermissionSettings() {
        val intent = Intent(
            Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
            Uri.parse("package:${appContext.packageName}")
        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        try {
            appContext.startActivity(intent)
        } catch (_: ActivityNotFoundException) {
            appContext.startActivity(
                Intent(Settings.ACTION_SECURITY_SETTINGS)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        }
    }

    private fun appLabel(): String =
        appContext.applicationInfo.loadLabel(appContext.packageManager).toString()
}
