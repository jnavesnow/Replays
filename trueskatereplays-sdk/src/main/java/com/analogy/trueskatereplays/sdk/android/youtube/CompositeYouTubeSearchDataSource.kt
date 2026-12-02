package com.analogy.trueskatereplays.sdk.android.youtube

import com.analogy.trueskatereplays.sdk.core.youtube.YouTubeFetchAudit
import com.analogy.trueskatereplays.sdk.core.youtube.YouTubeSearchDataSource
import com.analogy.trueskatereplays.sdk.core.youtube.YouTubeSearchPage
import kotlinx.coroutines.CancellationException

class CompositeYouTubeSearchDataSource(
    private val primary: YouTubeSearchDataSource,
    private val fallback: YouTubeSearchDataSource,
) : YouTubeSearchDataSource {
    override suspend fun search(query: String): YouTubeSearchPage {
        var primaryPage: YouTubeSearchPage? = null
        var primaryError: String? = null
        try {
            primaryPage = primary.search(query)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            primaryError = error.message ?: error::class.java.simpleName
        }

        val chosen = primaryPage?.takeIf { it.clips.isNotEmpty() } ?: fallback.search(query)
        val usedFallback = chosen !== primaryPage
        val reason = when {
            primaryError != null -> "primary error [$query]: $primaryError"
            primaryPage != null -> "primary returned 0 clips [$query]"
            else -> "primary failed [$query]"
        }.takeIf { usedFallback }

        return chosen.copy(
            audit = chosen.audit.copy(
                mode = if (usedFallback) "Fallback/${chosen.audit.mode}" else chosen.audit.mode,
                error = listOfNotNull(chosen.audit.error, reason)
                    .distinct()
                    .joinToString("; ")
                    .ifBlank { null },
            ),
        )
    }

    override suspend fun loadMore(query: String, nextPageToken: String): YouTubeSearchPage =
        try {
            primary.loadMore(query, nextPageToken).let { page ->
                page.copy(audit = page.audit.copy(query = query, operation = "loadMore"))
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            YouTubeSearchPage(
                audit = YouTubeFetchAudit(
                    mode = "primary",
                    query = query,
                    operation = "loadMore",
                    error = error.message ?: error::class.java.simpleName,
                ),
            )
        }
}
