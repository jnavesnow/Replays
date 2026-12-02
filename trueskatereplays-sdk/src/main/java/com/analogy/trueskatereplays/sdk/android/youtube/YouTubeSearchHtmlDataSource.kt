package com.analogy.trueskatereplays.sdk.android.youtube

import com.analogy.trueskatereplays.sdk.core.youtube.YouTubeFetchAudit
import com.analogy.trueskatereplays.sdk.core.youtube.YouTubeSearchDataSource
import com.analogy.trueskatereplays.sdk.core.youtube.YouTubeSearchPage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

class YouTubeSearchHtmlDataSource(
    private val parser: YouTubeInnertubeDataSource,
    private val apiKey: String = DEFAULT_KEY,
    private val clientVersion: String = CLIENT_VERSION,
) : YouTubeSearchDataSource {
    override suspend fun search(query: String): YouTubeSearchPage = withContext(Dispatchers.IO) {
        try {
            val encodedQuery = URLEncoder.encode(query, "UTF-8").replace("+", "%20")
            val html = get("https://www.youtube.com/results?search_query=$encodedQuery&sp=$VIDEO_FILTER")
            val json = extractInitialData(html)
                ?: return@withContext failedPage("ytInitialData not found in search HTML")
            val data = JSONObject(json)
            withMode(parser.parse(data, query, "search"), MODE)
        } catch (error: Exception) {
            failedPage(error.message ?: "YouTube Search HTML failed")
        }
    }

    override suspend fun loadMore(query: String, nextPageToken: String): YouTubeSearchPage = withContext(Dispatchers.IO) {
        try {
            val body = JSONObject()
                .put(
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
                .put("continuation", nextPageToken)
            val response = post(
                "https://www.youtube.com/youtubei/v1/search?key=$apiKey&prettyPrint=false",
                body.toString(),
            )
            withMode(parser.parse(JSONObject(response), query, "continuation"), MODE)
        } catch (error: Exception) {
            failedPage(error.message ?: "YouTube continuation failed")
        }
    }

    private fun withMode(page: YouTubeSearchPage, mode: String): YouTubeSearchPage =
        page.copy(audit = page.audit.copy(mode = mode))

    private fun failedPage(message: String): YouTubeSearchPage = YouTubeSearchPage(
        audit = YouTubeFetchAudit(mode = MODE, error = message),
    )

    private fun get(url: String): String {
        val connection = URL(url).openConnection() as HttpURLConnection
        connection.requestMethod = "GET"
        connection.connectTimeout = CONNECT_TIMEOUT
        connection.readTimeout = READ_TIMEOUT
        connection.setRequestProperty("User-Agent", USER_AGENT)
        connection.setRequestProperty("Accept-Language", "en-US,en;q=0.9")
        return connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
    }

    private fun post(url: String, body: String): String {
        val bytes = body.toByteArray(Charsets.UTF_8)
        val connection = URL(url).openConnection() as HttpURLConnection
        connection.requestMethod = "POST"
        connection.connectTimeout = CONNECT_TIMEOUT
        connection.readTimeout = READ_TIMEOUT
        connection.doOutput = true
        connection.setRequestProperty("Content-Type", "application/json")
        connection.setRequestProperty("User-Agent", USER_AGENT)
        connection.outputStream.use { it.write(bytes) }
        return connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
    }

    private fun extractInitialData(html: String): String? {
        val marker = when {
            html.contains("var ytInitialData = ") -> "var ytInitialData = "
            html.contains("ytInitialData = ") -> "ytInitialData = "
            else -> return null
        }
        val markerIndex = html.indexOf(marker)
        val open = html.indexOf('{', markerIndex + marker.length)
        if (open < 0) return null

        var depth = 0
        var inString = false
        var escaped = false
        for (index in open until html.length) {
            val char = html[index]
            if (inString) {
                when {
                    escaped -> escaped = false
                    char == '\\' -> escaped = true
                    char == '"' -> inString = false
                }
                continue
            }
            when (char) {
                '"' -> inString = true
                '{' -> depth++
                '}' -> {
                    depth--
                    if (depth == 0) return html.substring(open, index + 1)
                }
            }
        }
        return null
    }

    private companion object {
        const val MODE = "YouTube Search HTML"
        const val DEFAULT_KEY = "AIzaSyAO_FJ2SlqU8Q4STEHLGCilw_Y9_11qcW8"
        const val CLIENT_VERSION = "2.20250312.04.00"
        const val VIDEO_FILTER = "EgIQAQ%253D%253D"
        const val CONNECT_TIMEOUT = 15_000
        const val READ_TIMEOUT = 25_000
        const val USER_AGENT =
            "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36"
    }
}
