package com.analogy.trueskatereplays.sdk.android.youtube

import com.analogy.trueskatereplays.sdk.core.youtube.YouTubeClip
import com.analogy.trueskatereplays.sdk.core.youtube.YouTubeFetchAudit
import com.analogy.trueskatereplays.sdk.core.youtube.YouTubeSearchDataSource
import com.analogy.trueskatereplays.sdk.core.youtube.YouTubeSearchPage
import com.analogy.trueskatereplays.sdk.core.youtube.YouTubeTrueSkateQuery
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URLEncoder
import java.net.URL
import java.time.Instant
import java.util.Locale

class YouTubeDataApiDataSource(
    private val apiKey: String,
) : YouTubeSearchDataSource {
    override suspend fun search(query: String): YouTubeSearchPage = withContext(Dispatchers.IO) {
        parse(getJson(buildSearchUrl(query, null)), query, "search")
    }

    override suspend fun loadMore(query: String, nextPageToken: String): YouTubeSearchPage =
        withContext(Dispatchers.IO) {
            parse(getJson(buildSearchUrl(query, nextPageToken)), query, "loadMore")
        }

    private fun buildSearchUrl(query: String, pageToken: String?): String {
        val encodedQuery = URLEncoder.encode(query, Charsets.UTF_8.name())
        val encodedKey = URLEncoder.encode(apiKey, Charsets.UTF_8.name())
        val token = pageToken?.let { "&pageToken=${URLEncoder.encode(it, Charsets.UTF_8.name())}" }.orEmpty()
        return "$SEARCH_ENDPOINT?part=snippet&type=video&maxResults=20&q=$encodedQuery$token&key=$encodedKey"
    }

    private fun fetchVideoDetails(ids: List<String>): Map<String, VideoDetails> {
        if (ids.isEmpty()) return emptyMap()
        val encodedIds = URLEncoder.encode(ids.joinToString(","), Charsets.UTF_8.name())
        val encodedKey = URLEncoder.encode(apiKey, Charsets.UTF_8.name())
        val url = "$VIDEOS_ENDPOINT?part=statistics,contentDetails,snippet&id=$encodedIds&key=$encodedKey"
        val root = runCatching { getJson(url) }.getOrNull() ?: return emptyMap()
        val items = root.optJSONArray("items") ?: return emptyMap()
        val details = mutableMapOf<String, VideoDetails>()
        for (i in 0 until items.length()) {
            val item = items.optJSONObject(i) ?: continue
            val id = item.optString("id").orEmpty()
            if (id.isBlank()) continue
            val stats = item.optJSONObject("statistics")
            val snippet = item.optJSONObject("snippet")
            val content = item.optJSONObject("contentDetails")
            val viewCount = stats?.optString("viewCount")?.toLongOrNull()
            val likeCount = stats?.optString("likeCount")?.toLongOrNull()
            val commentCount = stats?.optString("commentCount")?.toLongOrNull()
            details[id] = VideoDetails(
                viewCount = viewCount,
                viewCountText = viewCount?.let { "${formatCount(it)} views" }.orEmpty(),
                likeCountText = likeCount?.let { "${formatCount(it)} likes" }.orEmpty(),
                commentCountText = commentCount?.let { "${formatCount(it)} comments" }.orEmpty(),
                channel = snippet?.optString("channelTitle").orEmpty(),
                durationText = parseIsoDuration(content?.optString("duration").orEmpty()),
            )
        }
        return details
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
        val baseClips = mutableListOf<YouTubeClip>()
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
                baseClips.add(base.copy(tags = matched, matchedTrueSkateTags = matched))
            }
        }
        val details = fetchVideoDetails(baseClips.map { it.videoId })
        val enriched = baseClips.map { clip ->
            val detail = details[clip.videoId] ?: return@map clip
            clip.copy(
                channel = detail.channel.ifBlank { clip.channel },
                durationText = detail.durationText.ifBlank { clip.durationText },
                viewCountText = detail.viewCountText,
                viewCount = detail.viewCount ?: clip.viewCount,
                likeCountText = detail.likeCountText,
                commentCountText = detail.commentCountText,
            )
        }
        val distinct = enriched.distinctBy { it.videoId }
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
                invalidRendererCount = (items?.length() ?: 0) - baseClips.size,
                duplicateInPageCount = baseClips.size - distinct.size,
                tokenPresent = token != null,
            ),
        )
    }

    private data class VideoDetails(
        val viewCount: Long?,
        val viewCountText: String,
        val likeCountText: String,
        val commentCountText: String,
        val channel: String,
        val durationText: String,
    )

    private companion object {
        const val MODE = "YouTube Data API"
        const val SEARCH_ENDPOINT = "https://www.googleapis.com/youtube/v3/search"
        const val VIDEOS_ENDPOINT = "https://www.googleapis.com/youtube/v3/videos"
        const val USER_AGENT =
            "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 Chrome/120 Mobile Safari/537.36"

        private fun formatCount(value: Long): String = when {
            value >= 1_000_000_000L -> String.format(Locale.US, "%.1fB", value / 1_000_000_000.0)
            value >= 1_000_000L -> String.format(Locale.US, "%.1fM", value / 1_000_000.0)
            value >= 1_000L -> String.format(Locale.US, "%.1fK", value / 1_000.0)
            else -> value.toString()
        }.replace(".0", "")

        private fun parseIsoDuration(raw: String): String {
            val match = Regex("^PT(?:(\\d+)H)?(?:(\\d+)M)?(?:(\\d+)S)?$").find(raw) ?: return ""
            val h = match.groupValues[1].toLongOrNull() ?: 0L
            val m = match.groupValues[2].toLongOrNull() ?: 0L
            val s = match.groupValues[3].toLongOrNull() ?: 0L
            if (h == 0L && m == 0L && s == 0L) return ""
            return if (h > 0L) "%d:%02d:%02d".format(h, m, s) else "%d:%02d".format(m, s)
        }
    }
}
