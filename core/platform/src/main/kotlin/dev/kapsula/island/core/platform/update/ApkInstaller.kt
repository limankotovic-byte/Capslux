package dev.kapsula.island.core.platform.update

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.core.content.FileProvider
import dev.kapsula.island.core.common.log.KapsulaLog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.net.HttpURLConnection
import java.net.URL

/** Итог попытки установки обновления. */
sealed interface InstallResult {
    /** Установщик запущен: дальше пользователь подтверждает в системе. */
    data object Started : InstallResult

    /** Нужно разрешение «Установка неизвестных приложений». */
    data class NeedsPermission(
        val intent: Intent,
    ) : InstallResult

    data class Failed(
        val reason: String,
    ) : InstallResult
}

/**
 * Загрузка и установка APK обновления (P-9). Файл живёт только в кеше приложения
 * и отдаётся установщику; ничего не сохраняется в общих папках.
 */
class ApkInstaller(
    context: Context,
) {
    private val appContext: Context = context.applicationContext

    /** Скачать APK во временный файл с прогрессом 0…1 (колбэк приходит на главном потоке). */
    suspend fun download(
        info: UpdateInfo,
        onProgress: (Float) -> Unit = {},
    ): Result<File> = withContext(Dispatchers.IO) {
        val url = info.apkUrl ?: return@withContext Result.failure(IllegalStateException("Missing release APK"))
        if (UpdateChannel.isStoreManaged(appContext) || !UpdateConfig.isOfficialApkUrl(url)) {
            return@withContext Result.failure(SecurityException("Update source not allowed"))
        }
        val directory = File(appContext.cacheDir, UPDATE_DIR).apply { mkdirs() }
        directory.listFiles()?.forEach { stale -> stale.delete() }
        val target = File(directory, UPDATE_FILE)
        val connection =
            try {
                URL(url).openConnection() as? HttpURLConnection
            } catch (failure: IOException) {
                return@withContext Result.failure(failure)
            } ?: return@withContext Result.failure(IllegalArgumentException("Некорректная ссылка на APK"))
        try {
            connection.connectTimeout = UpdateConfig.CONNECT_TIMEOUT_MS
            connection.readTimeout = UpdateConfig.READ_TIMEOUT_MS
            connection.setRequestProperty("User-Agent", UpdateConfig.USER_AGENT_PREFIX)
            val code = connection.responseCode
            if (code != HTTP_OK) {
                return@withContext Result.failure(IllegalStateException("Сервер ответил кодом $code"))
            }
            connection.inputStream.use { input ->
                target.outputStream().use { output ->
                    copyWithProgress(input, output, connection.contentLengthLong, onProgress)
                }
            }
            if (!isCompatibleUpdate(target)) {
                target.delete()
                return@withContext Result.failure(SecurityException("APK package, version or signature mismatch"))
            }
            notifyProgress(onProgress, 1f)
            Result.success(target)
        } catch (failure: IOException) {
            target.delete()
            KapsulaLog.w(TAG, "не удалось скачать обновление", failure)
            Result.failure(failure)
        } finally {
            connection.disconnect()
        }
    }

    private suspend fun copyWithProgress(
        input: InputStream,
        output: OutputStream,
        total: Long,
        onProgress: (Float) -> Unit,
    ) {
        var copied = 0L
        var lastPercent = -1
        val buffer = ByteArray(BUFFER_BYTES)
        while (true) {
            val read = input.read(buffer)
            if (read <= 0) break
            output.write(buffer, 0, read)
            copied += read
            if (copied > MAX_APK_BYTES) throw IOException("APK exceeds size limit")
            val percent = if (total > 0) (copied * PERCENT / total).toInt() else lastPercent
            if (percent != lastPercent) {
                lastPercent = percent
                notifyProgress(onProgress, percent / PERCENT.toFloat())
            }
        }
    }

    /** Verify identity and version before handing a downloaded APK to Android. */
    private fun isCompatibleUpdate(file: File): Boolean = runCatching {
        val pm = appContext.packageManager
        val flags = PackageManager.PackageInfoFlags.of(PackageManager.GET_SIGNING_CERTIFICATES.toLong())
        val installed = pm.getPackageInfo(appContext.packageName, flags)
        val candidate = pm.getPackageArchiveInfo(file.absolutePath, flags)
        val installedSigners = installed.signingInfo?.apkContentsSigners?.toSet().orEmpty()
        candidate != null && candidate.packageName == appContext.packageName &&
            candidate.longVersionCode > installed.longVersionCode &&
            installedSigners.isNotEmpty() &&
            candidate.signingInfo?.apkContentsSigners?.toSet() == installedSigners
    }.getOrDefault(false)

    /** Always leave the final installation decision to the Android installer. */
    suspend fun install(file: File): InstallResult {
        val compatible = withContext(Dispatchers.IO) {
            !UpdateChannel.isStoreManaged(appContext) && isCompatibleUpdate(file)
        }
        return when {
            !compatible -> InstallResult.Failed("Incompatible update")
            !appContext.packageManager.canRequestPackageInstalls() ->
                InstallResult.NeedsPermission(unknownSourcesIntent())
            else -> openPackageInstaller(file)
        }
    }

    private fun openPackageInstaller(file: File): InstallResult =
        runCatching {
            val uri = FileProvider.getUriForFile(appContext, authority(), file)
            val intent =
                Intent(Intent.ACTION_VIEW)
                    .setDataAndType(uri, APK_MIME)
                    .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            appContext.startActivity(intent)
            InstallResult.Started
        }.getOrElse { failure ->
            InstallResult.Failed(failure.message ?: "Установщик не открылся")
        }

    /** Экран «Установка неизвестных приложений» (07 §4). */
    fun unknownSourcesIntent(): Intent =
        Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES)
            .setData(Uri.parse("package:${appContext.packageName}"))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

    fun openPage(url: String): Boolean =
        runCatching {
            appContext.startActivity(
                Intent(Intent.ACTION_VIEW).setData(Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            )
            true
        }.getOrDefault(false)

    private fun authority(): String = "${appContext.packageName}.fileprovider"

    private suspend fun notifyProgress(
        onProgress: (Float) -> Unit,
        value: Float,
    ) {
        withContext(Dispatchers.Main.immediate) { onProgress(value) }
    }

    companion object {
        private const val TAG = "KapsulaUpdate"
        private const val HTTP_OK = 200
        private const val BUFFER_BYTES = 64 * 1024
        private const val PERCENT = 100
        private const val UPDATE_DIR = "updates"
        private const val UPDATE_FILE = "kapsula-update.apk"
        private const val MAX_APK_BYTES = 128L * 1024 * 1024
        private const val APK_MIME = "application/vnd.android.package-archive"
    }
}
