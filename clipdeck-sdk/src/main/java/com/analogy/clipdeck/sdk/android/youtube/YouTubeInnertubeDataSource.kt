package com.analogy.clipdeck.sdk.android.youtube

import com.analogy.clipdeck.sdk.core.youtube.PublishedTimeParser
import com.analogy.clipdeck.sdk.core.youtube.YouTubeClip
import com.analogy.clipdeck.sdk.core.youtube.YouTubeFetchAudit
import com.analogy.clipdeck.sdk.core.youtube.YouTubePaginator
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
import java.net.URLEncoder
import java.net.URL

class YouTubeInnertubeDataSource(
    private val apiKey: String = DEFAULT_INNERTUBE_KEY,
    private val clientVersion: String = DEFAULT_CLIENT_VERSION,
) : YouTubeSearchDataSource {
    override suspend fun search(query: String): YouTubeSearchPage = withContext(Dispatchers.IO) {
        val request = clientContext()
            .put("searchQuery", query)
            .put("safeSearch", "MODERATE")
            .put("maxResults", 20)
        parse(postJson(request), query, "search")
    }

    override suspend fun loadMore(query: String, nextPageToken: String): YouTubeSearchPage =
        withContext(Dispatchers.IO) {
            val request = clientContext()
                .put("continuation", nextPageToken)
                .put("maxResults", 20)
            parse(postJson(request), query, "loadMore")
        }

    private fun postJson(request: JSONObject): JSONObject {
        val encodedKey = URLEncoder.encode(apiKey, Charsets.UTF_8.name())
        val connection = URL("$SEARCH_ENDPOINT?key=$encodedKey&prettyPrint=false").openConnection() as HttpURLConnection
        return try {
            connection.requestMethod = "POST"
            connection.connectTimeout = 15_000
            connection.readTimeout = 20_000
            connection.doOutput = true
            connection.setRequestProperty("Content-Type", "application/json")
            connection.setRequestProperty("User-Agent", USER_AGENT)
            connection.outputStream.use { it.write(request.toString().toByteArray(Charsets.UTF_8)) }
            val code = connection.responseCode
            val stream = if (code in 200..299) connection.inputStream else connection.errorStream
            val body = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
            if (code !in 200..299) throw IOException("Innertube HTTP $code: ${body.take(300)}")
            JSONObject(body)
        } finally {
            connection.disconnect()
        }
    }

    internal fun parse(root: JSONObject, query: String, operation: String): YouTubeSearchPage {
        val parsed = mutableListOf<YouTubeClip>()
        var rawRendererCount = 0
        var invalidRendererCount = 0
        collectClips(
            node = root,
            query = query,
            clips = parsed,
            onRenderer = { rawRendererCount++ },
            onInvalid = { invalidRendererCount++ },
        )
        val distinct = YouTubePaginator.mergeByVideoId(emptyList(), parsed)
        val token = findNextPageToken(root)
        return YouTubeSearchPage(
            clips = distinct,
            nextPageToken = token,
            audit = YouTubeFetchAudit(
                mode = MODE,
                query = query,
                operation = operation,
                rawRendererCount = rawRendererCount,
                parsedCount = distinct.size,
                invalidRendererCount = invalidRendererCount,
                duplicateInPageCount = parsed.size - distinct.size,
                tokenPresent = !token.isNullOrBlank(),
            ),
        )
    }

    private fun collectClips(
        node: Any?,
        query: String,
        clips: MutableList<YouTubeClip>,
        onRenderer: () -> Unit,
        onInvalid: () -> Unit,
    ) {
        when (node) {
            is JSONArray -> {
                for (i in 0 until node.length()) collectClips(node.opt(i), query, clips, onRenderer, onInvalid)
            }
            is JSONObject -> {
                if (hasClipRenderer(node)) {
                    onRenderer()
                    val clip = parseClipNode(node, query)
                    if (clip == null) onInvalid() else clips.add(clip)
                    return
                }
                val keys = node.keys()
                while (keys.hasNext()) {
                    collectClips(node.opt(keys.next()), query, clips, onRenderer, onInvalid)
                }
            }
        }
    }

    private fun hasClipRenderer(node: JSONObject): Boolean = listOf(
        "videoRenderer",
        "richItemRenderer",
        "reelItemRenderer",
        "shortsLockupViewModel",
    ).any(node::has)

    private fun parseClipNode(node: JSONObject, query: String): YouTubeClip? =
        node.optJSONObject("videoRenderer")?.let { parseVideo(it, query) }
            ?: node.optJSONObject("richItemRenderer")
                ?.optJSONObject("content")
                ?.let { parseClipNode(it, query) }
            ?: node.optJSONObject("reelItemRenderer")?.let { parseReel(it, query) }
            ?: node.optJSONObject("shortsLockupViewModel")?.let { parseShortsLockup(it, query) }

    private fun findNextPageToken(node: Any?): String? =
        findContinuationToken(node, insideContinuationRenderer = false)

    private fun findContinuationToken(node: Any?, insideContinuationRenderer: Boolean): String? {
        when (node) {
            is JSONArray -> {
                for (i in 0 until node.length()) {
                    findContinuationToken(node.opt(i), insideContinuationRenderer)?.let { return it }
                }
            }
            is JSONObject -> {
                val inside = insideContinuationRenderer || node.has("continuationItemRenderer")
                if (inside) tokenFromContinuationNode(node)?.let { return it }
                val keys = node.keys()
                while (keys.hasNext()) {
                    findContinuationToken(node.opt(keys.next()), inside)?.let { return it }
                }
            }
        }
        return null
    }

    private fun tokenFromContinuationNode(node: JSONObject): String? = listOf(
        node.optJSONObject("continuationCommand")?.optString("token"),
        node.optJSONObject("continuationEndpoint")
            ?.optJSONObject("continuationCommand")
            ?.optString("token"),
        node.optJSONObject("button")
            ?.optJSONObject("buttonRenderer")
            ?.optJSONObject("command")
            ?.optJSONObject("continuationCommand")
            ?.optString("token"),
        node.optJSONObject("command")
            ?.optJSONObject("continuationCommand")
            ?.optString("token"),
    ).firstOrNull { !it.isNullOrBlank() }

    private fun parseVideo(renderer: JSONObject, query: String): YouTubeClip? {
        val videoId = renderer.optString("videoId").ifBlank { return null }
        return buildClip(
            videoId = videoId,
            title = text(renderer.optJSONObject("title")),
            channel = text(renderer.optJSONObject("ownerText"))
                .ifBlank { text(renderer.optJSONObject("longBylineText")) },
            description = text(
                renderer.optJSONArray("detailedMetadataSnippets")
                    ?.optJSONObject(0)
                    ?.optJSONObject("snippetText")
                    ?: renderer.optJSONObject("descriptionSnippet"),
            ),
            durationText = text(renderer.optJSONObject("lengthText")).ifBlank { overlayDuration(renderer) },
            publishedText = text(renderer.optJSONObject("publishedTimeText")),
            viewCountText = text(renderer.optJSONObject("viewCountText")),
            query = query,
        )
    }

    private fun parseReel(reel: JSONObject, query: String): YouTubeClip? {
        val videoId = firstVideoId(reel) ?: return null
        val accessibility = accessibilityText(reel)
        return buildClip(
            videoId = videoId,
            title = text(reel.optJSONObject("headline")).ifBlank { accessibility },
            channel = text(reel.optJSONObject("ownerText"))
                .ifBlank { text(reel.optJSONObject("bylineText")) }
                .ifBlank { channelFromAccessibility(accessibility) },
            description = accessibility,
            durationText = "",
            publishedText = text(reel.optJSONObject("publishedTimeText"))
                .ifBlank { publishedFromAccessibility(accessibility) },
            viewCountText = text(reel.optJSONObject("viewCountText")),
            query = query,
        )
    }

    private fun parseShortsLockup(vm: JSONObject, query: String): YouTubeClip? {
        val videoId = firstVideoId(vm) ?: return null
        val metadata = vm.optJSONObject("overlayMetadata")
        val accessibility = accessibilityText(vm)
        return buildClip(
            videoId = videoId,
            title = text(metadata?.optJSONObject("primaryText")).ifBlank { accessibility },
            channel = text(vm.optJSONObject("ownerText"))
                .ifBlank { text(vm.optJSONObject("bylineText")) }
                .ifBlank { channelFromAccessibility(accessibility) },
            description = accessibility,
            durationText = "",
            publishedText = publishedFromAccessibility(accessibility),
            viewCountText = text(metadata?.optJSONObject("secondaryText")),
            query = query,
        )
    }

    private fun buildClip(
        videoId: String,
        title: String,
        channel: String,
        description: String,
        durationText: String,
        publishedText: String,
        viewCountText: String,
        query: String,
    ): YouTubeClip {
        val viewCount = YouTubeViewCount.parse(viewCountText)
        val (rating, commentCountText) = estimateStats(viewCount)
        val base = YouTubeClip(
            videoId = videoId,
            title = title,
            channel = channel,
            description = description,
            durationText = durationText,
            publishedText = publishedText,
            publishedAtMillis = PublishedTimeParser.parse(publishedText),
            viewCountText = viewCountText,
            viewCount = viewCount,
            commentCountText = commentCountText,
            rating = rating,
        )
        val matched = YouTubeTrueSkateQuery.matchedTags(base)
        return base.copy(
            tags = (matched + query).distinct(),
            matchedTrueSkateTags = matched,
        )
    }

    private fun firstVideoId(node: JSONObject): String? {
        val direct = listOf("videoId", "entityId", "contentId")
            .asSequence()
            .map { node.optString(it).orEmpty() }
            .firstOrNull { it.isNotBlank() }
        if (direct != null) return direct

        val commands = listOf(
            node.optJSONObject("navigationEndpoint"),
            node.optJSONObject("onTap")?.optJSONObject("innertubeCommand"),
            node.optJSONObject("command"),
        )
        for (command in commands) {
            for (endpoint in listOf("watchEndpoint", "reelWatchEndpoint")) {
                val id = command?.optJSONObject(endpoint)?.optString("videoId").orEmpty()
                if (id.isNotBlank()) return id
            }
        }
        return null
    }

    private fun accessibilityText(node: JSONObject): String {
        val label = node.optJSONObject("accessibility")
            ?.optJSONObject("accessibilityData")
            ?.optString("label")
            .orEmpty()
        return label.ifBlank { node.optString("accessibilityText").orEmpty() }
    }

    private fun publishedFromAccessibility(label: String): String =
        Regex(
            "(\\d+\\s+(?:second|minute|hour|day|week|month|year)s?\\s+ago)",
            RegexOption.IGNORE_CASE,
        ).find(label)?.groupValues?.get(1).orEmpty()

    private fun channelFromAccessibility(label: String): String =
        Regex("\\bby\\s+([^.]+)", RegexOption.IGNORE_CASE)
            .find(label)?.groupValues?.get(1)?.trim().orEmpty()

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
        for (key in listOf("simpleText", "content", "label", "text")) {
            val value = container.optString(key).orEmpty()
            if (value.isNotBlank()) return value
            container.optJSONObject(key)?.let { nested ->
                val nestedValue = text(nested)
                if (nestedValue.isNotBlank()) return nestedValue
            }
        }
        val runs: JSONArray = container.optJSONArray("runs") ?: return ""
        return buildString {
            for (i in 0 until runs.length()) {
                append(runs.optJSONObject(i)?.optString("text").orEmpty())
            }
        }
    }

    private fun clientContext(): JSONObject = JSONObject().put(
        "context",
        JSONObject().put(
            "client",
            JSONObject()
                .put("clientName", "WEB")
                .put("clientVersion", clientVersion)
                .put("hl", "en")
                .put("gl", "US"),
        ),
    )

    private companion object {
        const val MODE = "Innertube Live"
        const val SEARCH_ENDPOINT = "https://www.youtube.com/youtubei/v1/search"
        const val DEFAULT_CLIENT_VERSION = "2.20250312.04.00"
        const val DEFAULT_INNERTUBE_KEY = "AIzaSyAO_FJ2SlqU8Q4STEHLGCilw_Y9_11qcW8"
        const val USER_AGENT =
            "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 Chrome/120 Mobile Safari/537.36"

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
    }
}
