package com.analogy.trueskatereplays.sdk.core

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map

data class ClipDraft(
    val creatorId: String,
    val creatorName: String,
    val title: String,
    val videoId: String,
    val durationSeconds: Int,
    val categoryId: String = YouTubeMetadataValidator.REQUIRED_CATEGORY_ID,
    val tags: List<String> = listOf(YouTubeMetadataValidator.REQUIRED_HASHTAG),
)

class ClipFeedRepository(
    private val timeProvider: TimeProvider,
    val moderation: ModerationManager = ModerationManager(),
    private val remote: RemoteFeedDataSource? = null,
    seedClips: List<ClipItem> = CuratedSeed.clips,
    seedComments: List<ClipComment> = CuratedSeed.comments,
) {
    private val _clips = MutableStateFlow(seedClips)
    val allClips: StateFlow<List<ClipItem>> = _clips.asStateFlow()

    private val _comments = MutableStateFlow(seedComments)

    suspend fun refresh(): Result<Unit> {
        val source = remote ?: return Result.success(Unit)
        val result = source.loadClips()
        result.onSuccess { loaded ->
            if (loaded.isNotEmpty()) _clips.value = loaded
        }
        return result.map { Unit }
    }

    suspend fun submit(draft: ClipDraft): ClipItem {
        val now = timeProvider.nowMillis()
        val item = ClipItem(
            id = "clip-$now-${draft.videoId.take(6)}",
            creatorId = draft.creatorId,
            creatorName = draft.creatorName,
            title = draft.title,
            videoId = draft.videoId,
            durationSeconds = draft.durationSeconds,
            categoryId = draft.categoryId,
            tags = draft.tags,
            postedAtMillis = now,
        )
        _clips.value = listOf(item) + _clips.value
        remote?.saveClip(item)
        return item
    }

    suspend fun like(clipId: String, delta: Int) {
        _clips.value = _clips.value.map { clip ->
            if (clip.id == clipId) clip.copy(likeCount = maxOf(0, clip.likeCount + delta)) else clip
        }
        remote?.recordLike(clipId, delta)
    }

    suspend fun addComment(clipId: String, authorId: String, authorName: String, text: String): ClipComment {
        val comment = ClipComment(
            id = "comment-${timeProvider.nowMillis()}",
            clipId = clipId,
            authorId = authorId,
            authorName = authorName,
            text = text,
            createdAtMillis = timeProvider.nowMillis(),
        )
        _comments.value = _comments.value + comment
        _clips.value = _clips.value.map { clip ->
            if (clip.id == clipId) clip.copy(commentCount = clip.commentCount + 1) else clip
        }
        remote?.addComment(clipId, comment)
        return comment
    }

    suspend fun flag(clipId: String, reporterId: String): ModerationDecision {
        val decision = moderation.flagClip(clipId, reporterId)
        _clips.value = _clips.value.map { clip ->
            if (clip.id == clipId) clip.copy(flagCount = decision.flagCount, hidden = decision.hidden) else clip
        }
        remote?.recordFlag(clipId, decision.flagCount)
        return decision
    }

    fun observe(tab: FeedTab): Flow<List<ClipItem>> = combine(_clips, moderation.snapshot) { clips, moderationState ->
        clips
            .filter { clip ->
                clip.matches(tab) &&
                    !clip.hidden &&
                    clip.creatorId !in moderationState.blockedCreatorIds &&
                    clip.id !in moderationState.hiddenClipIds
            }
            .sortedWith(
                when (tab) {
                    FeedTab.RECENT -> compareByDescending<ClipItem> { it.postedAtMillis }
                    FeedTab.TRENDING, FeedTab.CURATED_HIGHLIGHTS ->
                        compareByDescending<ClipItem> { it.likeCount }.thenByDescending { it.postedAtMillis }
                },
            )
    }

    fun observeComments(clipId: String): Flow<List<ClipComment>> = _comments.map { comments ->
        comments.filter { it.clipId == clipId }.sortedBy { it.createdAtMillis }
    }
}
