package com.example.fable.data.local

import android.content.Context
import coil3.SingletonImageLoader
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

interface ImageCacheManager {
    suspend fun diskUsageBytes(): Long
    suspend fun clearCache(): Result<Unit>
}

class CoilImageCacheManager(
    private val context: Context,
    private val cacheDirName: String = DEFAULT_CACHE_DIR_NAME
) : ImageCacheManager {
    override suspend fun diskUsageBytes(): Long = withContext(Dispatchers.IO) {
        val dir = File(context.cacheDir, cacheDirName)
        if (!dir.exists()) return@withContext 0L
        dir.walkTopDown().filter(File::isFile).sumOf(File::length)
    }

    override suspend fun clearCache(): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val imageLoader = SingletonImageLoader.get(context)
            imageLoader.memoryCache?.clear()
            imageLoader.diskCache?.clear()
            val dir = File(context.cacheDir, cacheDirName)
            if (dir.exists()) {
                dir.deleteRecursively()
            }
            Unit
        }
    }

    companion object {
        const val DEFAULT_CACHE_DIR_NAME = "image_cache"
    }
}
