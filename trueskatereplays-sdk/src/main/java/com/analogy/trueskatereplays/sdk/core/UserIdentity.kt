package com.analogy.trueskatereplays.sdk.core

enum class AppAuthProvider { FIREBASE, APPLE, LOCAL }

data class AppIdentity(
    val uid: String,
    val displayName: String? = null,
    val provider: AppAuthProvider = AppAuthProvider.FIREBASE,
    val isAnonymous: Boolean = true,
)

data class YouTubeChannelLink(
    val channelId: String,
    val channelTitle: String? = null,
    val linkedAtMillis: Long = 0L,
    val scope: String = "https://www.googleapis.com/auth/youtube.upload",
)

data class UserIdentity(
    val appIdentity: AppIdentity,
    val youtubeLink: YouTubeChannelLink? = null,
) {
    val canUploadToYouTube: Boolean
        get() = youtubeLink != null

    companion object {
        fun anonymous(uid: String = "local-user"): UserIdentity = UserIdentity(
            appIdentity = AppIdentity(uid = uid, provider = AppAuthProvider.LOCAL, isAnonymous = true),
        )
    }
}
