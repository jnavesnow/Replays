package com.analogy.clipdeck.sdk.android.youtube

import com.analogy.clipdeck.sdk.core.youtube.YouTubeClip
import com.analogy.clipdeck.sdk.core.youtube.YouTubeFetchAudit
import com.analogy.clipdeck.sdk.core.youtube.YouTubeSearchDataSource
import com.analogy.clipdeck.sdk.core.youtube.YouTubeSearchPage
import com.analogy.clipdeck.sdk.core.youtube.YouTubeTrueSkateQuery
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URLEncoder
import java.net.URL
import java.time.Instant

class YouTubeDataApiDataSource(
    private val apiKey: String,
) : YouTubeSearchDataSource {
    override suspend fun search(query: String): YouTubeSearchPage = withContext(Dispatchers.IO) {
        parse(getJson(buildUrl(query, null)), query, "search")
    }

    override suspend fun loadMore(query: String, nextPageToken: String): YouTubeSearchPage =
        withContext(Dispatchers.IO) {
            parse(getJson(buildUrl(query, nextPageToken)), query, "loadMore")
        }

    private fun buildUrl(query: String, pageToken: String?): String {
        val encodedQuery = URLEncoder.encode(query, Charsets.UTF_8.name())
        val encodedKey = URLEncoder.encode(apiKey, Charsets.UTF_8.name())
        val token = pageToken?.let { "&pageToken=${URLEncoder.encode(it, Charsets.UTF_8.name())}" }.orEmpty()
        return "$SEARCH_ENDPOINT?part=snippet&type=video&maxResults=20&q=$encodedQuery$token&key=$encodedKey"
    }

    private fun getJson(url: String): JSONObject {
        val connection = URL(url).openConnection() as HttpURLConnection
        return try {
            connection.requestMethod = "GET"
            connection.connectTimeout = 15_000
            connection.readTimeout = 20_000
            connection.setRequestProperty("User-Agent", USER_AGENT)
            val code = connection.responseCode
            val stream = if (code in 200..299) connection.inputStream else connection.errorStream
            val body = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
            if (code !in 200..299) throw IOException("YouTube Data API HTTP $code: ${body.take(300)}")
            JSONObject(body)
        } finally {
            connection.disconnect()
        }
    }

    private fun parse(root: JSONObject, query: String, operation: String): YouTubeSearchPage {
        val items = root.optJSONArray("items")
        val clips = mutableListOf<YouTubeClip>()
        if (items != null) {
            for (i in 0 until items.length()) {
                val item = items.optJSONObject(i) ?: continue
                val videoId = item.optJSONObject("id")?.optString("videoId").orEmpty()
                if (videoId.isBlank()) continue
                val snippet = item.optJSONObject("snippet") ?: continue
                val publishedAt = snippet.optString("publishedAt").orEmpty()
                val publishedMillis = runCatching { Instant.parse(publishedAt).toEpochMilli() }.getOrNull()
                val base = YouTubeClip(
                    videoId = videoId,
                    title = snippet.optString("title").orEmpty(),
                    channel = snippet.optString("channelTitle").orEmpty(),
                    description = snippet.optString("description").orEmpty(),
                    publishedText = publishedAt.substringBefore('T'),
                    publishedAtMillis = publishedMillis,
                )
                val matched = YouTubeTrueSkateQuery.matchedTags(base)
                clips.add(base.copy(tags = matched, matchedTrueSkateTags = matched))
            }
        }
        val distinct = clips.distinctBy { it.videoId }
        val token = root.optString("nextPageToken").orEmpty().ifBlank { null }
        return YouTubeSearchPage(
            clips = distinct,
            nextPageToken = token,
            audit = YouTubeFetchAudit(
                mode = MODE,
                query = query,
                operation = operation,
                rawRendererCount = items?.length() ?: 0,
                parsedCount = distinct.size,
                invalidRendererCount = (items?.length() ?: 0) - clips.size,
                duplicateInPageCount = clips.size - distinct.size,
                tokenPresent = token != null,
            ),
        )
    }

    private companion object {
        const val MODE = "YouTube Data API"
        const val SEARCH_ENDPOINT = "https://www.googleapis.com/youtube/v3/search"
        const val USER_AGENT =
            "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 Chrome/120 Mobile Safari/537.36"
    }
}
