package com.analogy.clipdeck

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContracts
import com.analogy.clipdeck.sdk.android.ClipCaptureService
import com.analogy.clipdeck.ui.ClipDeckApp
import com.google.android.gms.auth.api.signin.GoogleSignIn

class MainActivity : ComponentActivity() {
    private val appContainer: AppContainer
        get() = (application as ClipDeckApplication).container

    private val googleLauncher: ActivityResultLauncher<Intent> =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            appContainer.googleResults.tryEmit(result.data)
        }

    private val captureLauncher: ActivityResultLauncher<Intent> =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            appContainer.captureResults.tryEmit(result.data)
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            ClipDeckApp(
                container = appContainer,
                onRequestCapture = { requestCapture() },
                onRequestGoogleLink = { requestGoogleLink() },
            )
        }
    }

    private fun requestCapture() {
        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 77)
        }
        startForegroundService(Intent(this, ClipCaptureService::class.java))
        captureLauncher.launch(appContainer.recorder.captureIntent)
    }

    private fun requestGoogleLink() {
        val client = GoogleSignIn.getClient(this, appContainer.youtubeLinks.signInOptions())
        googleLauncher.launch(client.signInIntent)
    }
}
