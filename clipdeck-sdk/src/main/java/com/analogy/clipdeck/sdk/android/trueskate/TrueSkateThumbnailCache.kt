package com.analogy.clipdeck.sdk.android.trueskate

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import com.analogy.clipdeck.sdk.core.trueskate.TrueSkateClip
import java.io.File
import java.io.FileOutputStream

class TrueSkateThumbnailCache(context: Context) {
    private val applicationContext = context.applicationContext
    private val directory = File(applicationContext.cacheDir, "trueskate_thumbnails").apply { mkdirs() }
    private val memory = object : android.util.LruCache<String, Bitmap>(MAX_MEMORY_ENTRIES) {}

    fun get(clip: TrueSkateClip): Bitmap? {
        val key = cacheKey(clip)
        memory.get(key)?.let { return it }
        val file = File(directory, "$key.jpg")
        if (file.exists()) {
            BitmapFactory.decodeFile(file.absolutePath)?.let { bitmap ->
                memory.put(key, bitmap)
                return bitmap
            }
        }
        val frame = captureFrame(clip) ?: return null
        try {
            FileOutputStream(file).use { frame.compress(Bitmap.CompressFormat.JPEG, 88, it) }
        } catch (error: Exception) {
            Unit
        }
        memory.put(key, frame)
        return frame
    }

    fun clear() {
        memory.evictAll()
        directory.deleteRecursively()
        directory.mkdirs()
    }

    fun cachedCount(): Int =
        (directory.listFiles { file -> file.name.endsWith(".jpg") }?.size ?: 0) + memory.size()

    private fun captureFrame(clip: TrueSkateClip): Bitmap? {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(applicationContext, Uri.parse(clip.uri))
            val sampleAtMs = when {
                clip.durationMs > 5_000L -> 3_000L
                clip.durationMs > 0L -> clip.durationMs / 3L
                else -> 1_000L
            }
            val timeUs = sampleAtMs * 1_000L
            val frame = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                retriever.getScaledFrameAtTime(timeUs, MediaMetadataRetriever.OPTION_CLOSEST_SYNC, 480, 270)
            } else {
                retriever.getFrameAtTime(timeUs, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
            }
            frame ?: retriever.frameAtTime
        } catch (error: Exception) {
            null
        } finally {
            retriever.release()
        }
    }

    private fun cacheKey(clip: TrueSkateClip): String =
        clip.id.replace(Regex("[^A-Za-z0-9_-]"), "_").take(80)

    private companion object {
        const val MAX_MEMORY_ENTRIES = 24
    }
}
