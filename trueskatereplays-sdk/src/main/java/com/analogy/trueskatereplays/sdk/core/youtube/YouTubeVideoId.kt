package com.analogy.trueskatereplays.sdk.core.youtube

object YouTubeVideoId {
    private val idPattern = Regex("^[A-Za-z0-9_-]{11}$")

    fun extract(value: String): String? {
        val trimmed = value.trim()
        if (idPattern.matches(trimmed)) return trimmed
        val uri = runCatching { java.net.URI.create(trimmed) }.getOrNull() ?: return null
        val host = uri.host?.lowercase()?.removePrefix("www.") ?: return null
        val path = uri.path.orEmpty().trim('/')
        val segments = path.split("/").filter { it.isNotBlank() }
        val queryId = uri.rawQuery
            ?.split("&")
            ?.firstOrNull { it.startsWith("v=") }
            ?.removePrefix("v=")
        val candidate = when (host) {
            "youtube.com", "m.youtube.com", "music.youtube.com", "youtube-nocookie.com" -> {
                if (path == "watch") queryId
                else segments.firstOrNull { it == "shorts" || it == "embed" || it == "v" }
                    ?.let { segments.getOrNull(segments.indexOf(it) + 1) }
            }
            "youtu.be" -> segments.firstOrNull()
            else -> null
        }
        return candidate?.takeIf(idPattern::matches)
    }
}
