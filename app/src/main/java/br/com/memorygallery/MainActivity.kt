package br.com.memorygallery

import android.Manifest
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import br.com.memorygallery.ui.MemoryGalleryApp

class MainActivity : ComponentActivity() {
    private var access by mutableStateOf(false)
    private var accessVersion by mutableStateOf(0)
    private var permissionSignature = ""
    private val permissions = registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        updateAccess()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        updateAccess()
        setContent {
            MemoryGalleryApp(access = access, accessVersion = accessVersion, requestAccess = {
                permissions.launch(requiredPermissions())
            }, openSettings = {
                startActivity(android.content.Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                    android.net.Uri.parse("package:$packageName")))
            })
        }
    }

    override fun onResume() {
        super.onResume()
        updateAccess()
    }

    private fun requiredPermissions(): Array<String> = when {
        Build.VERSION.SDK_INT >= 34 -> arrayOf(Manifest.permission.READ_MEDIA_IMAGES,
            Manifest.permission.READ_MEDIA_VIDEO, Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED)
        Build.VERSION.SDK_INT >= 33 -> arrayOf(Manifest.permission.READ_MEDIA_IMAGES, Manifest.permission.READ_MEDIA_VIDEO)
        else -> arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE)
    }

    private fun updateAccess() {
        val grants = requiredPermissions().map { checkSelfPermission(it) == android.content.pm.PackageManager.PERMISSION_GRANTED }
        val signature = grants.joinToString()
        if (signature != permissionSignature) {
            permissionSignature = signature
            accessVersion++
        }
        access = grants.any { it }
    }
}
