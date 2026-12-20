package com.nexfile.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nexfile.app.BuildConfig
import com.nexfile.app.data.UpdateInfo
import com.nexfile.app.data.UpdateManager
import com.nexfile.app.ui.components.NexButton
import com.nexfile.app.ui.theme.NexColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Shown when the app opens and a newer build is on GitHub Releases.
 * "Update now" downloads the APK and opens the system installer without leaving the app.
 */
@Composable
fun UpdatePromptDialog(info: UpdateInfo, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var progress by remember { mutableIntStateOf(-1) }
    var error by remember { mutableStateOf<String?>(null) }

    fun startUpdate() {
        if (progress >= 0) return
        error = null
        val existing = UpdateManager.existingDownload(context)
        if (existing != null) {
            val err = UpdateManager.install(context, existing)
            if (err != null) error = err
            return
        }
        progress = 0
        scope.launch {
            try {
                val file = withContext(Dispatchers.IO) {
                    UpdateManager.download(context, info.apkUrl) { p -> progress = p }
                }
                progress = -1
                val err = UpdateManager.install(context, file)
                if (err != null) error = err
            } catch (e: Exception) {
                progress = -1
                error = e.message ?: "Download failed"
            }
        }
    }

    AlertDialog(
        onDismissRequest = { if (progress < 0) onDismiss() },
        containerColor = Color(0xFF0B1017),
        shape = RoundedCornerShape(28.dp),
        title = {
            Column {
                Text("New update available", color = NexColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                Text(
                    "NexFile ${info.versionName} (build ${info.build}) · you have build ${BuildConfig.VERSION_CODE}",
                    color = NexColors.TextSecondary,
                    fontSize = 12.sp
                )
            }
        },
        text = {
            Column {
                if (info.notes.isNotBlank()) {
                    Text(
                        info.notes.take(420),
                        color = NexColors.TextSecondary,
                        fontSize = 12.5.sp,
                        lineHeight = 18.sp
                    )
                    Spacer(Modifier.height(12.dp))
                }
                if (progress >= 0) {
                    Text(
                        "Downloading update… $progress%",
                        color = NexColors.TextPrimary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(Modifier.height(8.dp))
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(RoundedCornerShape(50))
                            .background(Color.White.copy(alpha = 0.10f))
                    ) {
                        Box(
                            Modifier
                                .fillMaxWidth((progress.coerceIn(0, 100)) / 100f)
                                .height(8.dp)
                                .clip(RoundedCornerShape(50))
                                .background(NexColors.iridescent)
                        )
                    }
                } else {
                    NexButton(
                        text = "Update now",
                        onClick = { startUpdate() },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                if (error != null) {
                    Spacer(Modifier.height(10.dp))
                    Text(
                        error ?: "",
                        color = NexColors.Amber,
                        fontSize = 12.5.sp,
                        lineHeight = 17.sp
                    )
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    "The update downloads from GitHub Releases. Your files and settings stay as they are.",
                    color = NexColors.TextSecondary.copy(alpha = 0.85f),
                    fontSize = 11.5.sp,
                    lineHeight = 16.sp
                )
            }
        },
        confirmButton = {},
        dismissButton = {
            if (progress < 0) {
                TextButton(onClick = onDismiss) {
                    Text("Later", color = NexColors.TextSecondary)
                }
            }
        }
    )
}
