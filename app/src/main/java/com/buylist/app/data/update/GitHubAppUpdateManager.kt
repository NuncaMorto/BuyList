package com.buylist.app.data.update

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.net.Uri
import android.os.Build
import com.buylist.app.BuildConfig
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import java.util.concurrent.atomic.AtomicBoolean

interface AppUpdateManager {
    val currentVersionName: String
    val state: StateFlow<AppUpdateState>

    suspend fun checkForUpdates()
    suspend fun downloadAndInstall(release: AppReleaseInfo)
    suspend fun resumePendingInstallIfPermitted()
    fun clearError()
}

class NoOpAppUpdateManager(
    override val currentVersionName: String = "0.1.0",
) : AppUpdateManager {
    private val _state = MutableStateFlow<AppUpdateState>(AppUpdateState.Idle)
    override val state: StateFlow<AppUpdateState> = _state.asStateFlow()

    override suspend fun checkForUpdates() {
        _state.value = AppUpdateState.UpToDate(currentVersionName)
    }

    override suspend fun downloadAndInstall(release: AppReleaseInfo) = Unit
    override suspend fun resumePendingInstallIfPermitted() = Unit
    override fun clearError() {
        _state.value = AppUpdateState.Idle
    }
}

class GitHubAppUpdateManager(
    context: Context,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    override val currentVersionName: String = BuildConfig.VERSION_NAME,
) : AppUpdateManager {

    private val appContext = context.applicationContext
    private val _state = MutableStateFlow<AppUpdateState>(AppUpdateState.Idle)
    override val state: StateFlow<AppUpdateState> = _state.asStateFlow()

    private val installInProgress = AtomicBoolean(false)

    @Volatile
    private var activeRelease: AppReleaseInfo? = null

    init {
        UpdateInstallCallbackRegistry.onStatusReceived = { status, message ->
            installInProgress.set(false)
            when (status) {
                PackageInstaller.STATUS_SUCCESS -> {
                    cleanupUpdatesDir()
                    _state.value = AppUpdateState.UpToDate(currentVersionName)
                }

                PackageInstaller.STATUS_FAILURE_ABORTED -> {
                    val release = activeRelease
                    _state.value = if (release != null) {
                        AppUpdateState.Available(release)
                    } else {
                        AppUpdateState.Idle
                    }
                }

                PackageInstaller.STATUS_FAILURE_CONFLICT,
                PackageInstaller.STATUS_FAILURE_INCOMPATIBLE,
                -> {
                    _state.value = AppUpdateState.Error(
                        "Conflito de assinatura ou versão incompatível com o APK instalado.",
                    )
                }

                else -> {
                    _state.value = AppUpdateState.Error(
                        message?.takeIf { it.isNotBlank() }
                            ?: "A instalação da atualização não foi concluída.",
                    )
                }
            }
        }
    }

    override suspend fun checkForUpdates() {
        if (_state.value is AppUpdateState.Checking ||
            _state.value is AppUpdateState.Downloading ||
            _state.value is AppUpdateState.Installing
        ) {
            return
        }

        _state.value = AppUpdateState.Checking
        withContext(ioDispatcher) {
            runCatching {
                val jsonText = fetchText(LATEST_RELEASE_API_URL)
                val release = parseReleaseJson(jsonText)
                if (release == null) {
                    _state.value = AppUpdateState.UpToDate(currentVersionName)
                    return@runCatching
                }

                if (SemVerComparator.isNewer(release.versionName, currentVersionName)) {
                    activeRelease = release
                    _state.value = AppUpdateState.Available(release)
                } else {
                    _state.value = AppUpdateState.UpToDate(currentVersionName)
                }
            }.onFailure {
                _state.value = AppUpdateState.Error(
                    "Não foi possível verificar atualizações. Confira sua conexão e tente novamente.",
                )
            }
        }
    }

    override suspend fun downloadAndInstall(release: AppReleaseInfo) {
        if (_state.value is AppUpdateState.Downloading || installInProgress.get()) {
            return
        }

        activeRelease = release
        _state.value = AppUpdateState.Downloading(release = release, progressPercent = 0)

        withContext(ioDispatcher) {
            runCatching {
                require(isTrustedGitHubUrl(release.apkDownloadUrl)) {
                    "Origem de download inválida."
                }

                cleanupUpdatesDir()
                val updatesDir = File(appContext.cacheDir, UPDATES_DIR_NAME).apply { mkdirs() }
                val safeName = release.apkFileName
                    .replace(Regex("[^A-Za-z0-9._-]"), "_")
                    .ifBlank { "BuyList-update.apk" }
                val targetFile = File(updatesDir, safeName)

                downloadFileWithProgress(
                    urlString = release.apkDownloadUrl,
                    targetFile = targetFile,
                ) { percent ->
                    _state.value = AppUpdateState.Downloading(
                        release = release,
                        progressPercent = percent,
                    )
                }

                val expectedSha = release.expectedSha256
                if (!expectedSha.isNullOrBlank()) {
                    val actualSha = computeSha256(targetFile)
                    if (!actualSha.equals(expectedSha, ignoreCase = true)) {
                        targetFile.delete()
                        error("Falha na verificação SHA-256 do APK baixado.")
                    }
                }

                launchOrRequestInstallPermission(release = release, apkFile = targetFile)
            }.onFailure { err ->
                installInProgress.set(false)
                _state.value = AppUpdateState.Error(
                    err.message?.takeIf { it.isNotBlank() }
                        ?: "Erro ao baixar a atualização.",
                )
            }
        }
    }

    override suspend fun resumePendingInstallIfPermitted() {
        val current = _state.value as? AppUpdateState.PermissionRequired ?: return
        if (!appContext.packageManager.canRequestPackageInstalls()) return

        withContext(ioDispatcher) {
            val apkFile = File(current.apkPath)
            if (!apkFile.isFile) {
                _state.value = AppUpdateState.Available(current.release)
                return@withContext
            }
            launchOrRequestInstallPermission(release = current.release, apkFile = apkFile)
        }
    }

    override fun clearError() {
        if (_state.value is AppUpdateState.Error) {
            _state.value = AppUpdateState.Idle
        }
    }

    private fun launchOrRequestInstallPermission(release: AppReleaseInfo, apkFile: File) {
        if (!appContext.packageManager.canRequestPackageInstalls()) {
            _state.value = AppUpdateState.PermissionRequired(
                release = release,
                apkPath = apkFile.absolutePath,
            )
            return
        }

        if (!installInProgress.compareAndSet(false, true)) {
            return
        }

        _state.value = AppUpdateState.Installing(release)
        runCatching {
            commitPackageInstallerSession(apkFile)
        }.onFailure { err ->
            installInProgress.set(false)
            _state.value = AppUpdateState.Error(
                err.message?.takeIf { it.isNotBlank() }
                    ?: "Não foi possível iniciar o instalador do Android.",
            )
        }
    }

    private fun commitPackageInstallerSession(apkFile: File) {
        val packageInstaller = appContext.packageManager.packageInstaller
        val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL).apply {
            setAppPackageName(appContext.packageName)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_NOT_REQUIRED)
            }
        }

        val sessionId = packageInstaller.createSession(params)
        packageInstaller.openSession(sessionId).use { session ->
            session.openWrite("buylist_update", 0, apkFile.length()).use { out ->
                FileInputStream(apkFile).use { input ->
                    input.copyTo(out, bufferSize = 32 * 1024)
                }
                session.fsync(out)
            }

            val callbackIntent = Intent(appContext, UpdateInstallReceiver::class.java).apply {
                action = UpdateInstallReceiver.ACTION_INSTALL_COMMIT
            }
            val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE
            val pendingIntent = PendingIntent.getBroadcast(
                appContext,
                sessionId,
                callbackIntent,
                flags,
            )
            session.commit(pendingIntent.intentSender)
        }
    }

    private fun parseReleaseJson(jsonText: String): AppReleaseInfo? {
        val root = JSONObject(jsonText)
        if (root.optBoolean("draft", false) || root.optBoolean("prerelease", false)) {
            return null
        }

        val tagName = root.optString("tag_name", "").trim()
        if (tagName.isEmpty()) return null
        val versionName = SemVerComparator.normalize(tagName)
        val htmlUrl = root.optString("html_url", RELEASES_PAGE_URL).trim()
        val body = root.optString("body", "").trim()

        val assets = root.optJSONArray("assets") ?: return null
        var apkUrl: String? = null
        var apkName: String? = null
        var shaSumsUrl: String? = null

        for (i in 0 until assets.length()) {
            val asset = assets.optJSONObject(i) ?: continue
            val name = asset.optString("name", "").trim()
            val downloadUrl = asset.optString("browser_download_url", "").trim()
            if (name.endsWith(".apk", ignoreCase = true) && apkUrl == null) {
                apkName = name
                apkUrl = downloadUrl
            } else if (name.equals("SHA256SUMS.txt", ignoreCase = true)) {
                shaSumsUrl = downloadUrl
            }
        }

        val resolvedApkUrl = apkUrl?.takeIf { isTrustedGitHubUrl(it) } ?: return null
        val resolvedApkName = apkName ?: "BuyList-$tagName.apk"
        val expectedSha256 = shaSumsUrl
            ?.takeIf { isTrustedGitHubUrl(it) }
            ?.let { url -> runCatching { fetchText(url) }.getOrNull() }
            ?.let { sums -> Sha256SumsParser.findSha256ForFile(sums, resolvedApkName) }

        return AppReleaseInfo(
            tagName = tagName,
            versionName = versionName,
            releaseNotes = body,
            apkDownloadUrl = resolvedApkUrl,
            apkFileName = resolvedApkName,
            expectedSha256 = expectedSha256,
            htmlUrl = htmlUrl,
        )
    }

    private fun fetchText(urlString: String): String {
        val connection = openConnection(urlString, timeoutMs = 15_000)
        try {
            val code = connection.responseCode
            if (code !in 200..299) {
                error("HTTP $code")
            }
            return connection.inputStream.bufferedReader().use { it.readText() }
        } finally {
            connection.disconnect()
        }
    }

    private fun downloadFileWithProgress(
        urlString: String,
        targetFile: File,
        onProgress: (Int?) -> Unit,
    ) {
        val connection = openConnection(urlString, timeoutMs = 30_000)
        try {
            val code = connection.responseCode
            if (code !in 200..299) {
                error("Download falhou (HTTP $code).")
            }
            val totalBytes = connection.contentLengthLong
            var downloaded = 0L
            var lastReported = -1

            connection.inputStream.use { input ->
                FileOutputStream(targetFile).use { output ->
                    val buffer = ByteArray(16 * 1024)
                    while (true) {
                        val read = input.read(buffer)
                        if (read <= 0) break
                        output.write(buffer, 0, read)
                        downloaded += read
                        if (totalBytes > 0L) {
                            val percent = ((downloaded * 100L) / totalBytes).toInt().coerceIn(0, 100)
                            if (percent != lastReported) {
                                lastReported = percent
                                onProgress(percent)
                            }
                        } else if (lastReported == -1) {
                            lastReported = 0
                            onProgress(null)
                        }
                    }
                }
            }
        } finally {
            connection.disconnect()
        }
    }

    private fun openConnection(urlString: String, timeoutMs: Int): HttpURLConnection {
        val connection = URL(urlString).openConnection() as HttpURLConnection
        connection.requestMethod = "GET"
        connection.instanceFollowRedirects = true
        connection.connectTimeout = timeoutMs
        connection.readTimeout = timeoutMs
        connection.setRequestProperty("Accept", "application/vnd.github+json")
        connection.setRequestProperty("User-Agent", "BuyList-Android/$currentVersionName")
        return connection
    }

    private fun computeSha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        FileInputStream(file).use { input ->
            val buffer = ByteArray(16 * 1024)
            while (true) {
                val read = input.read(buffer)
                if (read <= 0) break
                digest.update(buffer, 0, read)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    private fun cleanupUpdatesDir() {
        val dir = File(appContext.cacheDir, UPDATES_DIR_NAME)
        if (dir.isDirectory) {
            dir.listFiles()?.forEach { it.delete() }
        }
    }

    private fun isTrustedGitHubUrl(rawUrl: String): Boolean {
        val uri = runCatching { Uri.parse(rawUrl) }.getOrNull() ?: return false
        if (!"https".equals(uri.scheme, ignoreCase = true)) return false
        val host = uri.host?.lowercase() ?: return false
        return host == "github.com" ||
            host.endsWith(".github.com") ||
            host == "githubusercontent.com" ||
            host.endsWith(".githubusercontent.com")
    }

    private companion object {
        const val LATEST_RELEASE_API_URL =
            "https://api.github.com/repos/NuncaMorto/BuyList/releases/latest"
        const val RELEASES_PAGE_URL = "https://github.com/NuncaMorto/BuyList/releases"
        const val UPDATES_DIR_NAME = "updates"
    }
}
