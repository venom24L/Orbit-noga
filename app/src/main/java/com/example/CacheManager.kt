package com.example

import android.content.Context
import android.util.Log
import android.webkit.WebView
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * CacheManager for Orbit.
 *
 * Responsibilities:
 * 1. Accurately monitor total application cache size:
 *    - context.cacheDir (internal cache)
 *    - context.codeCacheDir (JIT/AOT code cache accounted by Android system settings)
 *    - context.externalCacheDir & context.externalCacheDirs (external/SD card cache)
 *    - Device-protected cache dirs
 *    - Third-party library caches (e.g. Coil disk cache)
 * 2. Run all disk size calculations exclusively on Dispatchers.IO to prevent UI thread stutter.
 * 3. Provide a reactive StateFlow so UI updates automatically on load, after clear, and after auto-clear.
 * 4. Ensure clearCacheNow purges the exact same set of counted directories and recalculates down to ~0.
 * 5. Ensure checkAndAutoClearCache triggers at the accurate threshold and refreshes the displayed size.
 */
object CacheManager {

    private const val TAG = "OrbitCacheManager"

    /**
     * Default threshold in Megabytes (100 MB) as requested.
     */
    const val DEFAULT_THRESHOLD_MB = 100.0

    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())

    private val _cacheSizeFormattedFlow = MutableStateFlow("...")
    val cacheSizeFormattedFlow: StateFlow<String> = _cacheSizeFormattedFlow.asStateFlow()

    /**
     * Returns the latest known formatted cache size string (e.g. "39.2 MB" or "0 B").
     */
    fun getLastKnownFormattedSize(): String = _cacheSizeFormattedFlow.value

    /**
     * Gathers all unique application cache root directories:
     * - context.cacheDir
     * - context.codeCacheDir
     * - context.externalCacheDir
     * - context.externalCacheDirs
     * - device-protected cache & code_cache
     * - library caches (e.g. Coil disk cache)
     *
     * Eliminates child subdirectories from the root list to avoid double-counting.
     */
    fun getAllCacheDirectories(context: Context): List<File> {
        val appContext = context.applicationContext
        val candidateDirs = mutableSetOf<File>()

        // 1. Internal cache
        try {
            appContext.cacheDir?.let { candidateDirs.add(it) }
        } catch (_: Throwable) {}

        // 2. Code cache (counted in system settings storage stats)
        try {
            appContext.codeCacheDir?.let { candidateDirs.add(it) }
        } catch (_: Throwable) {}

        // 3. Primary external cache
        try {
            appContext.externalCacheDir?.let { candidateDirs.add(it) }
        } catch (_: Throwable) {}

        // 4. Secondary external cache dirs (e.g. SD cards)
        try {
            appContext.externalCacheDirs?.forEach { dir ->
                if (dir != null) candidateDirs.add(dir)
            }
        } catch (_: Throwable) {}

        // 5. Device-protected cache dirs
        try {
            val deContext = appContext.createDeviceProtectedStorageContext()
            deContext.cacheDir?.let { candidateDirs.add(it) }
            deContext.codeCacheDir?.let { candidateDirs.add(it) }
        } catch (_: Throwable) {}

        // 6. Coil image loader disk cache
        try {
            val coilDisk = coil.Coil.imageLoader(appContext).diskCache?.directory?.toFile()
            if (coilDisk != null && coilDisk.exists()) {
                candidateDirs.add(coilDisk)
            }
        } catch (_: Throwable) {}

        val existingDirs = candidateDirs.filter { it.exists() }
        val canonicalFiles = existingDirs.map {
            try { it.canonicalFile } catch (_: Throwable) { it.absoluteFile }
        }.distinct()

        // Filter out child directories whose parent is already in canonicalFiles
        return canonicalFiles.filter { dir ->
            val dirPath = dir.path + File.separator
            canonicalFiles.none { other ->
                other != dir && dirPath.startsWith(other.path + File.separator)
            }
        }
    }

    /**
     * Recursively sums the bytes of all files within a file or directory.
     */
    fun getFolderSizeBytes(file: File?): Long {
        if (file == null || !file.exists()) return 0L
        var length = 0L
        try {
            if (file.isDirectory) {
                file.listFiles()?.forEach { child ->
                    length += getFolderSizeBytes(child)
                }
            } else if (file.isFile) {
                length += file.length()
            }
        } catch (e: Exception) {
            Log.w(TAG, "Error measuring size for ${file.path}: ${e.message}")
        }
        return length
    }

    /**
     * Synchronous internal byte summation of all cache directories.
     * Always invoked from Dispatchers.IO.
     */
    fun calculateCacheSizeBytesInternal(context: Context): Long {
        var totalBytes = 0L
        try {
            val dirs = getAllCacheDirectories(context)
            for (dir in dirs) {
                totalBytes += getFolderSizeBytes(dir)
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error calculating total cache size", e)
        }
        return totalBytes
    }

    /**
     * Computes the total cache size in bytes on Dispatchers.IO.
     */
    suspend fun getCacheSizeBytes(context: Context): Long = withContext(Dispatchers.IO) {
        calculateCacheSizeBytesInternal(context)
    }

    /**
     * Returns the current cache size in Megabytes (MB) on Dispatchers.IO.
     */
    suspend fun getCacheSizeMb(context: Context): Double = withContext(Dispatchers.IO) {
        getCacheSizeBytes(context) / (1024.0 * 1024.0)
    }

    /**
     * Formats bytes into a human-readable string (e.g. "512 B", "320.5 KB", "39.2 MB", "1.25 GB").
     */
    fun formatBytes(bytes: Long): String {
        if (bytes <= 0L) return "0 B"
        val kb = bytes / 1024.0
        val mb = kb / 1024.0
        val gb = mb / 1024.0
        return when {
            gb >= 1.0 -> String.format(Locale.US, "%.2f GB", gb)
            mb >= 1.0 -> String.format(Locale.US, "%.1f MB", mb)
            kb >= 1.0 -> String.format(Locale.US, "%.1f KB", kb)
            else -> "$bytes B"
        }
    }

    /**
     * Calculates and formats the cache size on Dispatchers.IO, updating the reactive state flow.
     */
    suspend fun getFormattedCacheSize(context: Context): String = withContext(Dispatchers.IO) {
        val bytes = calculateCacheSizeBytesInternal(context)
        val formatted = formatBytes(bytes)
        _cacheSizeFormattedFlow.value = formatted
        formatted
    }

    /**
     * Triggers asynchronous recalculation on Dispatchers.IO and updates the StateFlow.
     * Optionally notifies onComplete on the Main thread.
     */
    fun refreshCacheSize(context: Context, onComplete: ((String) -> Unit)? = null) {
        val appContext = context.applicationContext
        scope.launch {
            val formatted = getFormattedCacheSize(appContext)
            withContext(Dispatchers.Main) {
                onComplete?.invoke(formatted)
            }
        }
    }

    /**
     * Asynchronously checks the cache size using the complete recursive measurement.
     * If it reaches or exceeds [thresholdMb] (default 100 MB), it triggers an auto-clear
     * and refreshes the displayed cache size.
     */
    fun checkAndAutoClearCache(
        context: Context,
        thresholdMb: Double = DEFAULT_THRESHOLD_MB,
        onComplete: ((clearedMb: Double) -> Unit)? = null
    ) {
        val appContext = context.applicationContext
        scope.launch {
            try {
                val totalBytes = calculateCacheSizeBytesInternal(appContext)
                val currentSizeMb = totalBytes / (1024.0 * 1024.0)
                val formatted = formatBytes(totalBytes)
                _cacheSizeFormattedFlow.value = formatted

                if (currentSizeMb >= thresholdMb) {
                    Log.i(TAG, "[CacheManager] Cache size ($formatted) exceeds threshold (${thresholdMb} MB). Initiating auto-clear...")
                    val freedMb = performClear(appContext)
                    withContext(Dispatchers.Main) {
                        onComplete?.invoke(freedMb)
                    }
                } else {
                    Log.d(TAG, "[CacheManager] Cache size is $formatted (below ${thresholdMb} MB threshold). No action needed.")
                }
            } catch (e: Exception) {
                Log.e(TAG, "Failed during checkAndAutoClearCache", e)
            }
        }
    }

    /**
     * Manually forces a complete cache clear on demand (e.g. user taps "Clear" in Settings).
     * Deletes the exact set of counted directories and recalculates the cache size.
     */
    fun clearCacheNow(
        context: Context,
        onComplete: ((clearedMb: Double) -> Unit)? = null
    ) {
        val appContext = context.applicationContext
        scope.launch {
            try {
                val freedMb = performClear(appContext)
                withContext(Dispatchers.Main) {
                    onComplete?.invoke(freedMb)
                }
            } catch (e: Exception) {
                Log.e(TAG, "Failed during clearCacheNow", e)
                withContext(Dispatchers.Main) {
                    onComplete?.invoke(0.0)
                }
            }
        }
    }

    /**
     * Core routine that performs the clearing operation.
     * Runs strictly on Dispatchers.IO.
     */
    private suspend fun performClear(context: Context): Double = withContext(Dispatchers.IO) {
        val appContext = context.applicationContext
        val bytesBefore = calculateCacheSizeBytesInternal(appContext)
        val startTime = System.currentTimeMillis()

        // 1. Clear Coil memory and disk caches
        try {
            val imageLoader = coil.Coil.imageLoader(appContext)
            imageLoader.memoryCache?.clear()
            imageLoader.diskCache?.clear()
        } catch (t: Throwable) {
            Log.w(TAG, "Coil clearCache issue: ${t.message}")
        }

        // 2. Clear WebView cache via temporary instance on Main thread
        withContext(Dispatchers.Main) {
            try {
                val tempWebView = WebView(appContext)
                tempWebView.clearCache(true)
                tempWebView.destroy()
            } catch (t: Throwable) {
                Log.w(TAG, "WebView.clearCache issue: ${t.message}")
            }
        }

        // 3. Clear contents of ALL counted cache directories
        val cacheDirs = getAllCacheDirectories(appContext)
        for (dir in cacheDirs) {
            clearDirectoryContents(dir)
        }

        // 4. Recalculate remaining bytes after clearing on IO
        val bytesAfter = calculateCacheSizeBytesInternal(appContext)
        val freedBytes = (bytesBefore - bytesAfter).coerceAtLeast(0L)
        val freedMb = freedBytes / (1024.0 * 1024.0)

        val newFormattedSize = formatBytes(bytesAfter)
        _cacheSizeFormattedFlow.value = newFormattedSize

        val timeFormatted = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault()).format(Date())
        Log.i(
            TAG,
            "✅ [CacheManager Clear] Completed at $timeFormatted in ${System.currentTimeMillis() - startTime}ms. " +
                "Freed: ${formatBytes(freedBytes)} (Remaining: $newFormattedSize)"
        )

        freedMb
    }

    /**
     * Recursively deletes all files and folders inside a given directory,
     * leaving the directory itself intact so system directory handles remain valid.
     */
    private fun clearDirectoryContents(dir: File?) {
        if (dir == null || !dir.exists() || !dir.isDirectory) return
        dir.listFiles()?.forEach { child ->
            deleteRecursive(child)
        }
    }

    private fun deleteRecursive(fileOrDir: File): Boolean {
        if (fileOrDir.isDirectory) {
            fileOrDir.listFiles()?.forEach { child ->
                deleteRecursive(child)
            }
        }
        return fileOrDir.delete()
    }
}
