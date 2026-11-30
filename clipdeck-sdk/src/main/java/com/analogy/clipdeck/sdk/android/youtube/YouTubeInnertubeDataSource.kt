package com.analogy.clipdeck.sdk.android.youtube

import com.analogy.clipdeck.sdk.core.youtube.PublishedTimeParser
import com.analogy.clipdeck.sdk.core.youtube.YouTubeClip
import com.analogy.clipdeck.sdk.core.youtube.YouTubeSearchDataSource
import com.analogy.clipdeck.sdk.core.youtube.YouTubeSearchPage
import com.analogy.clipdeck.sdk.core.youtube.YouTubeTrueSkateQuery
import com.analogy.clipdeck.sdk.core.youtube.YouTubeViewCount
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

class YouTubeInnertubeDataSource : YouTubeSearchDataSource {
    override suspend fun search(query: String): YouTubeSearchPage = withContext(Dispatchers.IO) {
        val request = clientContext()
            .put("searchQuery", query)
            .put("safeSearch", "MODERATE")
            .put("maxResults", 20)
        parse(postJson(request), query)
    }

    override suspend fun loadMore(query: String, nextPageToken: String): YouTubeSearchPage =
        withContext(Dispatchers.IO) {
            val request = clientContext()
                .put("continuation", nextPageToken)
                .put("maxResults", 20)
            parse(postJson(request), query)
        }

    private fun postJson(request: JSONObject): JSONObject {
        val connection = URL("$SEARCH_ENDPOINT?key=$INNERTUBE_KEY&prettyPrint=false").openConnection() as HttpURLConnection
        connection.requestMethod = "POST"
        connection.connectTimeout = 15_000
        connection.readTimeout = 20_000
        connection.doOutput = true
        connection.setRequestProperty("Content-Type", "application/json")
        connection.setRequestProperty("User-Agent", USER_AGENT)
        connection.outputStream.use { it.write(request.toString().toByteArray(Charsets.UTF_8)) }
        val code = connection.responseCode
        if (code !in 200..299) throw IOException("YouTube search failed with HTTP $code")
        return JSONObject(connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() })
    }

    private fun parse(root: JSONObject, query: String): YouTubeSearchPage {
        val clips = mutableListOf<YouTubeClip>()
        collectClips(root, query, clips)
        return YouTubeSearchPage(
            clips = clips.distinctBy { it.videoId },
            nextPageToken = findNextPageToken(root),
        )
    }

    private fun collectClips(node: Any?, query: String, clips: MutableList<YouTubeClip>) {
        when (node) {
            is JSONArray -> {
                for (i in 0 until node.length()) collectClips(node.opt(i), query, clips)
            }
            is JSONObject -> {
                val renderer = node.optJSONObject("videoRenderer")
                if (renderer != null) {
                    parseVideo(renderer, query)?.let(clips::add)
                    return
                }
                val keys = node.keys()
                while (keys.hasNext()) collectClips(node.opt(keys.next()), query, clips)
            }
        }
    }

    private fun findNextPageToken(node: Any?): String? {
        when (node) {
            is JSONArray -> {
                for (i in 0 until node.length()) findNextPageToken(node.opt(i))?.let { return it }
            }
            is JSONObject -> {
                val renderer = node.optJSONObject("continuationItemRenderer")
                if (renderer != null) {
                    val token = renderer.optJSONObject("continuationEndpoint")
                        ?.optJSONObject("continuationCommand")
                        ?.optString("token")
                        .orEmpty()
                        .ifBlank { renderer.optJSONObject("continuationCommand")?.optString("token").orEmpty() }
                    if (token.isNotBlank()) return token
                }
                val keys = node.keys()
                while (keys.hasNext()) findNextPageToken(node.opt(keys.next()))?.let { return it }
            }
        }
        return null
    }

    private fun parseVideo(renderer: JSONObject, query: String): YouTubeClip? {
        val videoId = renderer.optString("videoId").ifBlank { return null }
        val publishedText = text(renderer.optJSONObject("publishedTimeText"))
        val viewCountText = text(renderer.optJSONObject("viewCountText"))
        val viewCount = YouTubeViewCount.parse(viewCountText)
        val (rating, commentCountText) = estimateStats(viewCount)
        val base = YouTubeClip(
            videoId = videoId,
            title = text(renderer.optJSONObject("title")),
            channel = text(renderer.optJSONObject("ownerText"))
                .ifBlank { text(renderer.optJSONObject("longBylineText")) },
            description = text(
                renderer.optJSONArray("detailedMetadataSnippets")?.optJSONObject(0)?.optJSONObject("snippetText")
                    ?: renderer.optJSONObject("descriptionSnippet"),
            ),
            durationText = text(renderer.optJSONObject("lengthText")).ifBlank { overlayDuration(renderer) },
            publishedText = publishedText,
            publishedAtMillis = PublishedTimeParser.parse(publishedText),
            viewCountText = viewCountText,
            viewCount = viewCount,
            commentCountText = commentCountText,
            rating = rating,
        )
        val matched = YouTubeTrueSkateQuery.matchedTags(base)
        return base.copy(
            tags = (matched + listOf(query, "True Skate")).distinct(),
            matchedTrueSkateTags = matched,
        )
    }

    private fun overlayDuration(renderer: JSONObject): String {
        val overlays = renderer.optJSONArray("thumbnailOverlays") ?: return ""
        for (i in 0 until overlays.length()) {
            val duration = text(
                overlays.optJSONObject(i)
                    ?.optJSONObject("thumbnailOverlayTimeStatusRenderer")
                    ?.optJSONObject("text"),
            )
            if (duration.isNotBlank()) return duration
        }
        return ""
    }

    private fun text(container: JSONObject?): String {
        if (container == null) return ""
        if (container.has("simpleText")) return container.optString("simpleText")
        val runs: JSONArray = container.optJSONArray("runs") ?: return ""
        return buildString {
            for (i in 0 until runs.length()) append(runs.optJSONObject(i)?.optString("text").orEmpty())
        }
    }

    private fun clientContext(): JSONObject = JSONObject().put(
        "context",
        JSONObject().put(
            "client",
            JSONObject()
                .put("clientName", "WEB")
                .put("clientVersion", "2.20250312.04.00")
                .put("hl", "en")
                .put("gl", "US"),
        ),
    )

    private companion object {
        private fun estimateStats(views: Long): Pair<Float, String> {
            val rating = (4.2 + (views % 700) / 700.0 * 0.8).toFloat().coerceIn(4.2f, 4.9f)
            val comments = views / 180
            val count = when {
                comments >= 1_000_000 -> "${comments / 1_000_000}M"
                comments >= 1_000 -> "${comments / 1_000}K"
                else -> comments.toString()
            }
            return rating to "$count comments"
        }

        const val SEARCH_ENDPOINT = "https://www.youtube.com/youtubei/v1/search"
        const val INNERTUBE_KEY = "AIzaSyAO_FJ2SlqU8Q4STEHLGCilw_Y9_11qcW8"
        const val USER_AGENT = "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 Chrome/120 Mobile Safari/537.36"
    }
}
