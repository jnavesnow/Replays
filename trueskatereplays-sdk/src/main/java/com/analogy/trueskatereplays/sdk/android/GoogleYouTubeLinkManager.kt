package com.analogy.trueskatereplays.sdk.android

import android.content.Context
import com.analogy.trueskatereplays.sdk.core.YouTubeChannelLink
import com.analogy.trueskatereplays.sdk.core.YouTubeLinkProvider
import com.google.android.gms.auth.GoogleAuthUtil
import com.google.android.gms.auth.api.signin.GoogleSignInAccount
import com.google.android.gms.auth.api.signin.GoogleSignInOptions
import com.google.android.gms.common.api.Scope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext

class GoogleYouTubeLinkManager(
    private val context: Context,
    private val webClientId: String,
) : YouTubeLinkProvider {

    private val preferences = context.getSharedPreferences("trueskatereplays_youtube_link", Context.MODE_PRIVATE)
    private val _link = MutableStateFlow(readStoredLink())

    override fun observeLink(): Flow<YouTubeChannelLink?> = _link.asStateFlow()

    override suspend fun currentAccessToken(): String? = withContext(Dispatchers.IO) {
        val accountName = preferences.getString(KEY_ACCOUNT, null) ?: return@withContext null
        try {
            @Suppress("DEPRECATION")
            GoogleAuthUtil.getToken(context, accountName, "oauth2:$YOUTUBE_UPLOAD_SCOPE")
        } catch (error: Exception) {
            null
        }
    }

    fun signInOptions(): GoogleSignInOptions = GoogleSignInOptions.Builder(GoogleSignInOptions.DEFAULT_SIGN_IN)
        .requestEmail()
        .requestIdToken(webClientId)
        .requestScopes(Scope(YOUTUBE_UPLOAD_SCOPE))
        .build()

    suspend fun linkAccount(account: GoogleSignInAccount): YouTubeChannelLink = withContext(Dispatchers.IO) {
        val accountName = account.email.orEmpty()
        try {
            @Suppress("DEPRECATION")
            GoogleAuthUtil.getToken(context, accountName, "oauth2:$YOUTUBE_UPLOAD_SCOPE")
        } catch (error: Exception) {
            null
        }
        val link = YouTubeChannelLink(
            channelId = account.id ?: accountName,
            channelTitle = account.displayName,
            linkedAtMillis = System.currentTimeMillis(),
        )
        preferences.edit()
            .putString(KEY_ACCOUNT, accountName)
            .putString(KEY_CHANNEL_ID, link.channelId)
            .putString(KEY_TITLE, link.channelTitle)
            .putLong(KEY_LINKED_AT, link.linkedAtMillis)
            .apply()
        _link.value = link
        link
    }

    override suspend fun revoke() {
        preferences.edit().clear().apply()
        _link.value = null
    }

    private fun readStoredLink(): YouTubeChannelLink? {
        val channelId = preferences.getString(KEY_CHANNEL_ID, null) ?: return null
        return YouTubeChannelLink(
            channelId = channelId,
            channelTitle = preferences.getString(KEY_TITLE, null),
            linkedAtMillis = preferences.getLong(KEY_LINKED_AT, 0L),
        )
    }

    companion object {
        const val YOUTUBE_UPLOAD_SCOPE = "https://www.googleapis.com/auth/youtube.upload"
        const val KEY_ACCOUNT = "account"
        const val KEY_CHANNEL_ID = "channel_id"
        const val KEY_TITLE = "channel_title"
        const val KEY_LINKED_AT = "linked_at"
    }
}
