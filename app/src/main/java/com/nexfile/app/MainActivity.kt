package com.nexfile.app

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.provider.Settings
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.fragment.app.FragmentActivity
import com.nexfile.app.data.AppLock
import com.nexfile.app.data.Prefs
import com.nexfile.app.data.UpdateManager
import com.nexfile.app.ui.screens.LockScreen
import com.nexfile.app.ui.screens.NexFileRoot
import com.nexfile.app.ui.screens.PermissionScreen
import com.nexfile.app.ui.theme.NexColors
import com.nexfile.app.ui.theme.NexFileTheme

class MainActivity : FragmentActivity() {

    private var granted by mutableStateOf(false)
    private var unlocked by mutableStateOf(false)
    private var lockRequired by mutableStateOf(false)

    private val legacyPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
            granted = hasAccess(this)
        }

    private val notificationPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        )
        applyHighestRefreshRate()
        UpdateManager.ensureChannel(this)
        UpdateManager.schedule(this, Prefs(this).autoUpdateCheck)
        askNotificationPermission()
        granted = hasAccess(this)
        lockRequired = AppLock.isEnabled(this)
        unlocked = !lockRequired
        setContent {
            NexFileTheme {
                Surface(Modifier.fillMaxSize(), color = NexColors.Bg) {
                    if (!granted) {
                        PermissionScreen(onGrant = ::requestAccess)
                    } else if (lockRequired && !unlocked) {
                        LockScreen(onUnlock = {
                            unlocked = true
                            lockRequired = false
                        })
                    } else {
                        NexFileRoot()
                    }
                }
            }
        }
    }

    override fun onStop() {
        super.onStop()
        // Ask for the PIN again when the app comes back from the background.
        if (AppLock.isEnabled(this)) {
            unlocked = false
            lockRequired = true
        }
    }

    override fun onStart() {
        super.onStart()
        if (!AppLock.isEnabled(this)) {
            unlocked = true
            lockRequired = false
        }
    }

    /** Ask the display for its fastest mode so 90/120/144 Hz screens stay smooth. */
    @Suppress("DEPRECATION")
    private fun applyHighestRefreshRate() {
        try {
            val display = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                display
            } else {
                windowManager.defaultDisplay
            } ?: return
            val best = display.supportedModes?.maxByOrNull { it.refreshRate } ?: return
            window.attributes = window.attributes.apply {
                preferredDisplayModeId = best.modeId
            }
            WindowCompat.setDecorFitsSystemWindows(window, false)
        } catch (_: Exception) {
        }
    }

    override fun onResume() {
        super.onResume()
        granted = hasAccess(this)
    }

    /** Android 13+ needs the user's OK before an "update available" notification can show. */
    private fun askNotificationPermission() {
        try {
            if (Build.VERSION.SDK_INT >= 33 &&
                ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) !=
                PackageManager.PERMISSION_GRANTED
            ) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        } catch (_: Exception) {
        }
    }

    private fun requestAccess() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            try {
                startActivity(
                    Intent(
                        Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION,
                        Uri.parse("package:$packageName")
                    )
                )
            } catch (_: Exception) {
                try {
                    startActivity(Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION))
                } catch (_: Exception) {
                }
            }
        } else {
            legacyPermissionLauncher.launch(
                arrayOf(
                    Manifest.permission.READ_EXTERNAL_STORAGE,
                    Manifest.permission.WRITE_EXTERNAL_STORAGE
                )
            )
        }
    }

    companion object {
        fun hasAccess(context: Context): Boolean {
            return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                Environment.isExternalStorageManager()
            } else {
                ContextCompat.checkSelfPermission(context, Manifest.permission.WRITE_EXTERNAL_STORAGE) ==
                    PackageManager.PERMISSION_GRANTED
            }
        }
    }
}
