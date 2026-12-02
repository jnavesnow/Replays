package com.analogy.trueskatereplays.sdk.core

interface RemoteFeedDataSource {
    suspend fun loadClips(): Result<List<ClipItem>>
    suspend fun saveClip(clip: ClipItem): Result<Unit>
    suspend fun recordLike(clipId: String, delta: Int): Result<Unit>
    suspend fun addComment(clipId: String, comment: ClipComment): Result<Unit>
    suspend fun recordFlag(clipId: String, flagCount: Int): Result<Unit>
}
