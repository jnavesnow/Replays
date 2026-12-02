package com.analogy.trueskatereplays

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import com.analogy.trueskatereplays.ui.TrueSkateReplaysApp

class MainActivity : ComponentActivity() {
    private val appContainer: AppContainer
        get() = (application as TrueSkateReplaysApplication).container

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            TrueSkateReplaysApp(container = appContainer)
        }
    }
}
