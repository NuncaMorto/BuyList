package com.buylist.app.data.update

import androidx.compose.runtime.Immutable

@Immutable
data class AppReleaseInfo(
    val tagName: String,
    val versionName: String,
    val releaseNotes: String,
    val apkDownloadUrl: String,
    val apkFileName: String,
    val expectedSha256: String?,
    val htmlUrl: String,
)

@Immutable
sealed interface AppUpdateState {
    data object Idle : AppUpdateState
    data object Checking : AppUpdateState
    data class UpToDate(val currentVersion: String) : AppUpdateState
    data class Available(val release: AppReleaseInfo) : AppUpdateState
    data class Downloading(
        val release: AppReleaseInfo,
        val progressPercent: Int?,
    ) : AppUpdateState
    data class PermissionRequired(
        val release: AppReleaseInfo,
        val apkPath: String,
    ) : AppUpdateState
    data class Installing(val release: AppReleaseInfo) : AppUpdateState
    data class Error(val message: String) : AppUpdateState
}

object SemVerComparator {
    fun normalize(raw: String): String =
        raw.trim().removePrefix("v").removePrefix("V")

    fun parseNumericParts(raw: String): List<Int> {
        val core = normalize(raw).substringBefore('-').substringBefore('+')
        if (core.isBlank()) return listOf(0, 0, 0)
        val parts = core.split('.').map { token -> token.toIntOrNull() ?: 0 }
        return when {
            parts.size >= 3 -> parts.take(3)
            parts.size == 2 -> listOf(parts[0], parts[1], 0)
            parts.size == 1 -> listOf(parts[0], 0, 0)
            else -> listOf(0, 0, 0)
        }
    }

    fun isNewer(remoteVersion: String, currentVersion: String): Boolean {
        val remote = parseNumericParts(remoteVersion)
        val current = parseNumericParts(currentVersion)
        for (i in 0 until 3) {
            if (remote[i] != current[i]) {
                return remote[i] > current[i]
            }
        }
        return false
    }
}

object Sha256SumsParser {
    private val SHA256_REGEX = Regex("^[0-9a-fA-F]{64}$")

    fun findSha256ForFile(sumsContent: String, targetFileName: String): String? {
        val normalizedTarget = targetFileName.trim()
        if (normalizedTarget.isEmpty()) return null

        for (rawLine in sumsContent.lineSequence()) {
            val line = rawLine.trim()
            if (line.isEmpty() || line.startsWith("#")) continue
            val parts = line.split(Regex("\\s+"), limit = 2)
            if (parts.size < 2) continue
            val hash = parts[0].trim()
            val fileName = parts[1].trim().removePrefix("*").substringAfterLast('/')
            if (fileName.equals(normalizedTarget, ignoreCase = true) && SHA256_REGEX.matches(hash)) {
                return hash.lowercase()
            }
        }
        return null
    }
}
