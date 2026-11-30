package com.analogy.clipdeck

import android.content.Context
import android.content.Intent
import java.io.File
import com.analogy.clipdeck.sdk.android.AndroidClipRecorder
import com.analogy.clipdeck.sdk.android.AndroidTimeProvider
import com.analogy.clipdeck.sdk.android.AndroidYouTubeUploader
import com.analogy.clipdeck.sdk.android.FirebaseIdentityProvider
import com.analogy.clipdeck.sdk.android.FirestoreFeedDataSource
import com.analogy.clipdeck.sdk.android.GoogleYouTubeLinkManager
import com.analogy.clipdeck.sdk.core.ClipFeedRepository
import com.analogy.clipdeck.sdk.core.FeedStateHolder
import com.analogy.clipdeck.sdk.core.ModerationManager
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.flow.MutableSharedFlow

class AppContainer(private val context: Context) {
    private val firebaseApp: FirebaseApp by lazy {
        try {
            FirebaseApp.initializeApp(context, firebaseOptions(), FIREBASE_APP_NAME)
                ?: FirebaseApp.getInstance(FIREBASE_APP_NAME)
        } catch (error: IllegalStateException) {
            FirebaseApp.getInstance(FIREBASE_APP_NAME)
        }
    }

    private val auth: FirebaseAuth by lazy { FirebaseAuth.getInstance(firebaseApp) }
    private val firestore: FirebaseFirestore by lazy { FirebaseFirestore.getInstance(firebaseApp) }

    val timeProvider = AndroidTimeProvider()
    val moderation = ModerationManager()
    val repository = ClipFeedRepository(
        timeProvider = timeProvider,
        moderation = moderation,
        remote = FirestoreFeedDataSource(firestore),
    )
    val feedState = FeedStateHolder(repository, moderation)
    val recorder = AndroidClipRecorder(context)
    val identityProvider = FirebaseIdentityProvider(context, auth)
    val youtubeLinks = GoogleYouTubeLinkManager(context, context.getString(R.string.default_web_client_id))
    val uploader = AndroidYouTubeUploader(youtubeLinks)
    val outputDirectory: File by lazy { File(context.cacheDir, "clips").apply { mkdirs() } }

    val captureResults = MutableSharedFlow<Intent?>(extraBufferCapacity = 1)
    val googleResults = MutableSharedFlow<Intent?>(extraBufferCapacity = 1)

    private fun firebaseOptions(): FirebaseOptions = FirebaseOptions.Builder()
        .setApplicationId(context.getString(R.string.firebase_app_id))
        .setApiKey(context.getString(R.string.firebase_api_key))
        .setProjectId(context.getString(R.string.firebase_project_id))
        .build()

    private companion object {
        const val FIREBASE_APP_NAME = "clipdeck"
    }
}
