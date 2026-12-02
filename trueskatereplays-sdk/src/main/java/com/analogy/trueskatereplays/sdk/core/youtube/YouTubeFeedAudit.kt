package com.analogy.trueskatereplays.sdk.core.youtube

data class YouTubeFetchAudit(
    val mode: String = "unknown",
    val query: String = "",
    val operation: String = "",
    val rawRendererCount: Int = 0,
    val parsedCount: Int = 0,
    val invalidRendererCount: Int = 0,
    val duplicateInPageCount: Int = 0,
    val tokenPresent: Boolean = false,
    val error: String? = null,
    val durationMillis: Long = 0,
)

data class YouTubeDropCounts(
    val nonTrueSkate: Int = 0,
    val falsePositive: Int = 0,
    val duplicate: Int = 0,
    val blacklist: Int = 0,
    val sortWindow: Int = 0,
) {
    val total: Int
        get() = nonTrueSkate + falsePositive + duplicate + blacklist + sortWindow
}

data class YouTubeFeedAudit(
    val operation: String = "idle",
    val fetcherMode: String = "idle",
    val lastQuery: String = "",
    val initialPages: Int = 0,
    val pagesFetched: Int = 0,
    val pageLimit: Int = 4,
    val targetVisible: Int = 20,
    val rawRendererCount: Int = 0,
    val parsedCount: Int = 0,
    val trueSkateKept: Int = 0,
    val drops: YouTubeDropCounts = YouTubeDropCounts(),
    val visiblePostFilter: Int = 0,
    val queuedPostFilter: Int = 0,
    val visibleCap: Int = 0,
    val tokensLive: Int = 0,
    val tokensTotal: Int = 0,
    val tokenStates: List<String> = emptyList(),
    val errors: List<String> = emptyList(),
    val durationMillis: Long = 0,
) {
    val rawFetched: Int
        get() = if (rawRendererCount > 0) rawRendererCount else parsedCount

    val tokenStatus: String
        get() = "$tokensLive/$tokensTotal live"

    fun summary(): String =
        "$visiblePostFilter clips loaded · $rawFetched fetched · ${drops.total} filtered"

    fun details(): String = buildString {
        appendLine("True Skate ReplaysFeedAudit")
        appendLine("operation=$operation fetcher=$fetcherMode query=$lastQuery")
        appendLine(summary())
        appendLine("initialPages=$initialPages continuationPages=$pagesFetched/$pageLimit")
        appendLine("rawFetched=$rawFetched parsed=$parsedCount trueSkateKept=$trueSkateKept")
        appendLine(
            "drops=trueSkate:${drops.nonTrueSkate}, falsePositive:${drops.falsePositive}, " +
                "duplicate:${drops.duplicate}, blacklist:${drops.blacklist}, sortWindow:${drops.sortWindow}",
        )
        appendLine(
            "finalVisible=$visiblePostFilter queuedPostFilter=$queuedPostFilter visibleCap=$visibleCap",
        )
        appendLine("nextPageToken=$tokenStatus durationMs=$durationMillis")
        tokenStates.forEach { appendLine("  $it") }
        if (errors.isNotEmpty()) appendLine("errors=${errors.joinToString(" | ")}")
    }
}
