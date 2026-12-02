package com.analogy.trueskatereplays.sdk.core

import kotlinx.coroutines.flow.Flow

interface TimeProvider {
    fun nowMillis(): Long
}

interface AppIdentityProvider {
    fun observeIdentity(): Flow<UserIdentity>
    suspend fun ensureSignedIn(): UserIdentity
    suspend fun signInWithGoogleToken(idToken: String): UserIdentity
    suspend fun signOut(): UserIdentity
}

interface YouTubeLinkProvider {
    fun observeLink(): Flow<YouTubeChannelLink?>
    suspend fun currentAccessToken(): String?
    suspend fun revoke()
}

enum class YouTubePrivacy { UNLISTED, PUBLIC }

data class ClipPublishRequest(
    val filePath: String,
    val title: String,
    val durationSeconds: Int,
    val privacy: YouTubePrivacy = YouTubePrivacy.UNLISTED,
    val categoryId: String = "20",
    val tags: List<String> = listOf("#True Skate ReplaysReplay"),
)

sealed interface PublishOutcome {
    data class Success(val videoId: String, val url: String) : PublishOutcome
    data class Failure(val message: String) : PublishOutcome
}

interface ClipPublishingService {
    suspend fun publish(request: ClipPublishRequest): PublishOutcome
}
