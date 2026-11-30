package com.analogy.clipdeck

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import com.analogy.clipdeck.ui.ClipDeckApp

class MainActivity : ComponentActivity() {
    private val appContainer: AppContainer
        get() = (application as ClipDeckApplication).container

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            ClipDeckApp(container = appContainer)
        }
    }
}
