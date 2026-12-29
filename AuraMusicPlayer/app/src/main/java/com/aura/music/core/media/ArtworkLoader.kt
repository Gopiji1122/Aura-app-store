package com.aura.music.core.media

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.LruCache
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest

/**
 * Pure offline artwork extractor & cache (memory LRU + local disk cache).
 * Zero network libraries or remote fetches.
 */
class ArtworkLoader(
    private val context: Context,
    private val metadataExtractor: MetadataExtractor
) {
    private val cacheDir: File = File(context.cacheDir, "artwork").apply { mkdirs() }

    private val memoryCache: LruCache<String, Bitmap> = object : LruCache<String, Bitmap>(
        ((Runtime.getRuntime().maxMemory() / 1024L).toInt() / 12).coerceAtLeast(4096)
    ) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.byteCount / 1024
    }

    private fun cacheKey(trackId: String, maxSizePx: Int): String = "${trackId}_$maxSizePx"

    private fun cacheFile(trackId: String): File {
        val digest = MessageDigest.getInstance("SHA-1").digest(trackId.toByteArray())
        val hex = digest.joinToString("") { "%02x".format(it) }
        return File(cacheDir, "$hex.jpg")
    }

    suspend fun loadArtwork(trackId: String, contentUri: String, maxSizePx: Int = 512): Bitmap? {
        val memKey = cacheKey(trackId, maxSizePx)
        memoryCache.get(memKey)?.let { return it }

        return withContext(Dispatchers.IO) {
            cacheDir.mkdirs()
            val file = cacheFile(trackId)
            val missingMarker = File(cacheDir, "${file.name}.none")

            val bitmap = when {
                file.exists() && file.length() > 0L -> {
                    decodeSampledFile(file, maxSizePx)
                }
                missingMarker.exists() -> null
                else -> {
                    val bytes = metadataExtractor.extractEmbeddedArtBytes(Uri.parse(contentUri))
                    if (bytes != null && bytes.isNotEmpty()) {
                        val decoded = decodeSampledBytes(bytes, maxSizePx)
                        if (decoded != null) {
                            runCatching {
                                FileOutputStream(file).use { out ->
                                    decoded.compress(Bitmap.CompressFormat.JPEG, 88, out)
                                }
                            }
                        }
                        decoded
                    } else {
                        runCatching { missingMarker.createNewFile() }
                        null
                    }
                }
            }

            if (bitmap != null) {
                memoryCache.put(memKey, bitmap)
            }
            bitmap
        }
    }

    fun getCachedArtworkFile(trackId: String): File? {
        val f = cacheFile(trackId)
        return if (f.exists() && f.length() > 0L) f else null
    }

    suspend fun getCacheSizeBytes(): Long = withContext(Dispatchers.IO) {
        if (!cacheDir.exists()) return@withContext 0L
        cacheDir.walkTopDown().filter { it.isFile }.sumOf { it.length() }
    }

    suspend fun clearCache(): Long = withContext(Dispatchers.IO) {
        memoryCache.evictAll()
        val freed = getCacheSizeBytes()
        if (cacheDir.exists()) {
            cacheDir.listFiles()?.forEach { it.deleteRecursively() }
        }
        cacheDir.mkdirs()
        freed
    }

    private fun decodeSampledBytes(bytes: ByteArray, maxSizePx: Int): Bitmap? {
        return runCatching {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
            val sample = calculateInSampleSize(bounds.outWidth, bounds.outHeight, maxSizePx)
            val opts = BitmapFactory.Options().apply { inSampleSize = sample }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)
        }.getOrNull()
    }

    private fun decodeSampledFile(file: File, maxSizePx: Int): Bitmap? {
        return runCatching {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(file.absolutePath, bounds)
            val sample = calculateInSampleSize(bounds.outWidth, bounds.outHeight, maxSizePx)
            val opts = BitmapFactory.Options().apply { inSampleSize = sample }
            BitmapFactory.decodeFile(file.absolutePath, opts)
        }.getOrNull()
    }

    private fun calculateInSampleSize(width: Int, height: Int, reqSize: Int): Int {
        var inSampleSize = 1
        if (height > reqSize || width > reqSize) {
            val halfH = height / 2
            val halfW = width / 2
            while ((halfH / inSampleSize) >= reqSize && (halfW / inSampleSize) >= reqSize) {
                inSampleSize *= 2
            }
        }
        return inSampleSize.coerceAtLeast(1)
    }
}
