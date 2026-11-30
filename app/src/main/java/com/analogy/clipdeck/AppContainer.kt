package com.analogy.clipdeck

import android.content.Context
import com.analogy.clipdeck.sdk.android.trueskate.TrueSkateChatRepository
import com.analogy.clipdeck.sdk.android.trueskate.TrueSkateLibrary
import com.analogy.clipdeck.sdk.android.trueskate.TrueSkateMediaScanner
import com.analogy.clipdeck.sdk.android.trueskate.TrueSkateThumbnailCache

class AppContainer(context: Context) {
    private val appContext = context.applicationContext

    val scanner = TrueSkateMediaScanner(appContext)
    val thumbnails = TrueSkateThumbnailCache(appContext)
    val library = TrueSkateLibrary(appContext, scanner)
    val chat = TrueSkateChatRepository()
}
