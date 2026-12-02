package com.analogy.trueskatereplays.sdk.android

import com.analogy.trueskatereplays.sdk.core.ClipComment
import com.analogy.trueskatereplays.sdk.core.ClipItem
import com.analogy.trueskatereplays.sdk.core.RemoteFeedDataSource
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore

class FirestoreFeedDataSource(private val firestore: FirebaseFirestore) : RemoteFeedDataSource {

    override suspend fun loadClips(): Result<List<ClipItem>> = try {
        val snapshot = firestore.collection("clips").get().awaitTask()
        Result.success(snapshot.documents.mapNotNull { document ->
            val data = document.data ?: return@mapNotNull null
            val creatorId = data["creatorId"] as? String ?: return@mapNotNull null
            val videoId = data["videoId"] as? String ?: return@mapNotNull null
            ClipItem(
                id = document.id,
                creatorId = creatorId,
                creatorName = data["creatorName"] as? String ?: "Creator",
                title = data["title"] as? String ?: "Untitled replay",
                videoId = videoId,
                durationSeconds = (data["durationSeconds"] as? Number)?.toInt() ?: 0,
                categoryId = data["categoryId"] as? String ?: "20",
                tags = (data["tags"] as? List<*>)?.filterIsInstance<String>() ?: emptyList(),
                likeCount = (data["likeCount"] as? Number)?.toInt() ?: 0,
                commentCount = (data["commentCount"] as? Number)?.toInt() ?: 0,
                flagCount = (data["flagCount"] as? Number)?.toInt() ?: 0,
                postedAtMillis = (data["createdAt"] as? Number)?.toLong() ?: 0L,
                isCurated = data["isCurated"] as? Boolean ?: false,
                hidden = data["hidden"] as? Boolean ?: false,
            )
        })
    } catch (error: Exception) {
        Result.failure(error)
    }

    override suspend fun saveClip(clip: ClipItem): Result<Unit> = try {
        firestore.collection("clips").document(clip.id).set(
            mapOf(
                "creatorId" to clip.creatorId,
                "creatorName" to clip.creatorName,
                "title" to clip.title,
                "videoId" to clip.videoId,
                "durationSeconds" to clip.durationSeconds,
                "categoryId" to clip.categoryId,
                "tags" to clip.tags,
                "likeCount" to clip.likeCount,
                "commentCount" to clip.commentCount,
                "flagCount" to clip.flagCount,
                "createdAt" to clip.postedAtMillis,
                "isCurated" to clip.isCurated,
                "hidden" to clip.hidden,
            ),
        ).awaitTask()
        Result.success(Unit)
    } catch (error: Exception) {
        Result.failure(error)
    }

    override suspend fun recordLike(clipId: String, delta: Int): Result<Unit> = try {
        firestore.collection("clips").document(clipId)
            .update("likeCount", FieldValue.increment(delta.toLong())).awaitTask()
        Result.success(Unit)
    } catch (error: Exception) {
        Result.failure(error)
    }

    override suspend fun addComment(clipId: String, comment: ClipComment): Result<Unit> = try {
        firestore.collection("clips").document(clipId).collection("comments")
            .document(comment.id).set(
                mapOf(
                    "authorId" to comment.authorId,
                    "authorName" to comment.authorName,
                    "text" to comment.text,
                    "createdAt" to comment.createdAtMillis,
                ),
            ).awaitTask()
        Result.success(Unit)
    } catch (error: Exception) {
        Result.failure(error)
    }

    override suspend fun recordFlag(clipId: String, flagCount: Int): Result<Unit> = try {
        val updates = mutableMapOf<String, Any>("flagCount" to flagCount)
        if (flagCount >= 3) updates["hidden"] = true
        firestore.collection("clips").document(clipId).update(updates).awaitTask()
        Result.success(Unit)
    } catch (error: Exception) {
        Result.failure(error)
    }
}
