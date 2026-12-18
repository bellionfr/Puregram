package com.example.custom.performance

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import com.example.custom.storage.AnimationMode
import com.example.custom.storage.AutoPlayPolicy
import com.example.custom.storage.PuregramSettings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

data class CacheMetrics(
    val tdlibBytes: Long,
    val appCacheBytes: Long,
    val totalBytes: Long,
    val limitBytes: Long
) {
    val usageFraction: Float
        get() = if (limitBytes <= 0L) 0f else (totalBytes.toFloat() / limitBytes.toFloat()).coerceIn(0f, 1f)
}

class LightweightEngine(private val context: Context) {

    fun animationScale(settings: PuregramSettings): Float = when (settings.animationMode) {
        AnimationMode.FULL -> 1f
        AnimationMode.REDUCED -> 0.45f
        AnimationMode.OFF -> 0f
    }

    fun animationDurationMs(settings: PuregramSettings, baseMs: Int = 260): Int =
        (baseMs * animationScale(settings)).toInt()

    fun shouldAutoPlay(policy: AutoPlayPolicy): Boolean = when (policy) {
        AutoPlayPolicy.ALWAYS -> true
        AutoPlayPolicy.NEVER -> false
        AutoPlayPolicy.WIFI_ONLY -> isUnmeteredWifi()
    }

    fun shouldAutoDownload(settings: PuregramSettings): Boolean =
        if (isUnmeteredWifi()) settings.autoDownloadWifi else settings.autoDownloadMobile

    fun isUnmeteredWifi(): Boolean {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return false
        val network = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(network) ?: return false
        return caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) &&
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED)
    }

    suspend fun measureLocalCache(settings: PuregramSettings): CacheMetrics = withContext(Dispatchers.IO) {
        val tdFilesDir = File(context.filesDir, "tdlib/files")
        val tdBytes = folderSize(tdFilesDir)
        val appCacheBytes = folderSize(context.cacheDir)
        val limitBytes = settings.mediaCacheLimitMb.toLong() * 1024L * 1024L
        CacheMetrics(
            tdlibBytes = tdBytes,
            appCacheBytes = appCacheBytes,
            totalBytes = tdBytes + appCacheBytes,
            limitBytes = limitBytes
        )
    }

    suspend fun clearAppImageAndTempCache(): Long = withContext(Dispatchers.IO) {
        val before = folderSize(context.cacheDir)
        context.cacheDir.listFiles()?.forEach { child ->
            runCatching { child.deleteRecursively() }
        }
        before
    }

    fun formatBytes(bytes: Long): String {
        if (bytes < 1024L) return "$bytes B"
        val kb = bytes / 1024.0
        if (kb < 1024.0) return "%.1f KB".format(kb)
        val mb = kb / 1024.0
        if (mb < 1024.0) return "%.1f MB".format(mb)
        val gb = mb / 1024.0
        return "%.2f GB".format(gb)
    }

    private fun folderSize(dir: File): Long {
        if (!dir.exists()) return 0L
        if (dir.isFile) return dir.length()
        var total = 0L
        dir.listFiles()?.forEach { file ->
            total += if (file.isDirectory) folderSize(file) else file.length()
        }
        return total
    }
}
