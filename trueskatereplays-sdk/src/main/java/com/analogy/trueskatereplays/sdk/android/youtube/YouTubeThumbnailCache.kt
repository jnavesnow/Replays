package com.analogy.trueskatereplays.sdk.android.youtube

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import com.analogy.trueskatereplays.sdk.core.youtube.YouTubeClip
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL

class YouTubeThumbnailCache(context: Context) {
    private val applicationContext = context.applicationContext
    private val directory = File(applicationContext.cacheDir, "youtube_thumbnails").apply { mkdirs() }
    private val memory = object : android.util.LruCache<String, Bitmap>(MAX_MEMORY_ENTRIES) {}

    fun get(clip: YouTubeClip): Bitmap? {
        val key = clip.videoId.replace(Regex("[^A-Za-z0-9_-]"), "_").take(80)
        memory.get(key)?.let { return it }
        val file = File(directory, "$key.jpg")
        if (file.exists()) {
            BitmapFactory.decodeFile(file.absolutePath)?.let { bitmap ->
                memory.put(key, bitmap)
                return bitmap
            }
        }
        val frame = download(clip.maxResThumbnailUrl) ?: download(clip.thumbnailUrl) ?: return null
        try {
            FileOutputStream(file).use { frame.compress(Bitmap.CompressFormat.JPEG, 90, it) }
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

    private fun download(urlString: String): Bitmap? = try {
        val connection = URL(urlString).openConnection() as HttpURLConnection
        connection.connectTimeout = 10_000
        connection.readTimeout = 15_000
        connection.requestMethod = "GET"
        if (connection.responseCode !in 200..299) {
            null
        } else {
            connection.inputStream.use { BitmapFactory.decodeStream(it) }
        }
    } catch (error: Exception) {
        null
    }

    private companion object {
        const val MAX_MEMORY_ENTRIES = 24
    }
}
