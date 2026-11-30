package com.analogy.clipdeck

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContracts
import com.analogy.clipdeck.ui.ClipDeckApp

class MainActivity : ComponentActivity() {
    private val appContainer: AppContainer
        get() = (application as ClipDeckApplication).container

    private val permissionLauncher: ActivityResultLauncher<String> =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            if (granted) appContainer.library.refresh()
            appContainer.library.setPermissionGranted(granted)
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            ClipDeckApp(
                container = appContainer,
                onRequestImport = { requestVideoAccess() },
            )
        }
        requestVideoAccess()
    }

    private fun requestVideoAccess() {
        val permission = if (Build.VERSION.SDK_INT >= 33) {
            Manifest.permission.READ_MEDIA_VIDEO
        } else {
            Manifest.permission.READ_EXTERNAL_STORAGE
        }
        if (checkSelfPermission(permission) == PackageManager.PERMISSION_GRANTED) {
            appContainer.library.setPermissionGranted(true)
            appContainer.library.refresh()
        } else {
            permissionLauncher.launch(permission)
        }
    }
}
