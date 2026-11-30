package com.analogy.clipdeck

import android.app.Application

class ClipDeckApplication : Application() {
    val container: AppContainer by lazy { AppContainer(this) }

    override fun onCreate() {
        super.onCreate()
        container
    }
}
