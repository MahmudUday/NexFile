package com.nexfile.app.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nexfile.app.data.ApkDetails
import com.nexfile.app.data.ApkTools
import com.nexfile.app.data.AppEntry
import com.nexfile.app.data.FileRepository
import com.nexfile.app.data.LanShareServer
import com.nexfile.app.data.QrGen
import com.nexfile.app.ui.components.ChoiceChip
import com.nexfile.app.ui.components.GlassCard
import com.nexfile.app.ui.components.NexTextField
import com.nexfile.app.ui.components.OperationOverlay
import com.nexfile.app.ui.components.ToolHeader
import com.nexfile.app.ui.components.ToolScreenFrame
import com.nexfile.app.ui.theme.NexColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

// ============================================================
// APK manager and inspector
// ============================================================

@Composable
fun ApkManagerScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var tab by remember { mutableStateOf(0) } // 0 = installed apps, 1 = APK inspector
    var apps by remember { mutableStateOf<List<AppEntry>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var query by remember { mutableStateOf("") }
    var selected by remember { mutableStateOf(setOf<String>()) }
    var detailApp by remember { mutableStateOf<AppEntry?>(null) }
    var busy by remember { mutableStateOf<String?>(null) }
    var notice by remember { mutableStateOf<String?>(null) }
    var noticeOk by remember { mutableStateOf(true) }

    // APK inspector state
    var pickingApk by remember { mutableStateOf(false) }
    var apkFile by remember { mutableStateOf<File?>(null) }
    var apkDetails by remember { mutableStateOf<ApkDetails?>(null) }
    var apkError by remember { mutableStateOf<String?>(null) }
    var inspecting by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        loading = true
        apps = withContext(Dispatchers.IO) { ApkTools.installedApps(context) }
        loading = false
    }

    if (pickingApk) {
        ToolFilePicker(
            title = "Inspect APK",
            subtitle = "Pick an .apk file to read its package details",
            accept = { it.extension.equals("apk", ignoreCase = true) },
            onBack = { pickingApk = false },
            onPick = { list ->
                pickingApk = false
                apkFile = list.firstOrNull()
                apkDetails = null
                apkError = null
            }
        )
        return
    }

    LaunchedEffect(apkFile) {
        val f = apkFile ?: return@LaunchedEffect
        inspecting = true
        val result = withContext(Dispatchers.IO) { ApkTools.inspectApk(context, f) }
        apkDetails = result
        if (result == null) apkError = "This file is not a valid APK package"
        inspecting = false
    }

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            ToolHeader(
                title = "APK manager",
                subtitle = "Inspect and back up apps · ${apps.size} apps installed",
                onBack = onBack
            )
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ChoiceChip("Installed apps", tab == 0) { tab = 0 }
                ChoiceChip("APK inspector", tab == 1) { tab = 1 }
            }
            notice?.let {
                Text(it, color = if (noticeOk) NexColors.Mint else NexColors.Amber, fontSize = 12.5.sp, modifier = Modifier.padding(horizontal = 18.dp, vertical = 4.dp))
            }
            if (tab == 0) {
                Column(Modifier.fillMaxSize()) {
                    NexTextField(
                        value = query,
                        onValueChange = { query = it },
                        placeholder = "Search apps by name or package",
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                    )
                    val filtered = remember(apps, query) {
                        if (query.isBlank()) apps else apps.filter {
                            it.label.contains(query, ignoreCase = true) || it.packageName.contains(query, ignoreCase = true)
                        }
                    }
                    if (loading) {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Text("Reading installed apps…", color = NexColors.TextSecondary, fontSize = 13.sp)
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier.weight(1f).fillMaxWidth(),
                            contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 4.dp, bottom = 110.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(filtered, key = { it.packageName }) { app ->
                                val sel = app.packageName in selected
                                GlassCard(
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(20.dp),
                                    tint = if (sel) NexColors.Mint.copy(alpha = 0.5f) else Color.Transparent,
                                    onClick = {
                                        if (selected.isNotEmpty()) {
                                            selected = if (sel) selected - app.packageName else selected + app.packageName
                                        } else {
                                            detailApp = app
                                        }
                                    },
                                    onLongClick = {
                                        selected = if (sel) selected - app.packageName else selected + app.packageName
                                    },
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp)
                                ) {
                                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                        Box(
                                            Modifier
                                                .size(40.dp)
                                                .clip(RoundedCornerShape(12.dp))
                                                .background(NexColors.Mint.copy(alpha = 0.16f)),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                app.label.take(1).uppercase(),
                                                color = NexColors.Mint,
                                                fontSize = 17.sp,
                                                fontWeight = FontWeight.ExtraBold
                                            )
                                        }
                                        Spacer(Modifier.width(11.dp))
                                        Column(Modifier.weight(1f)) {
                                            Text(app.label, color = NexColors.TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            Text(
                                                "${app.packageName} · v${app.versionName.ifBlank { "?" }}${if (app.system) " · system" else ""}",
                                                color = NexColors.TextSecondary, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        Spacer(Modifier.width(8.dp))
                                        Text(FileRepository.formatSize(app.size), color = NexColors.TextSecondary, fontSize = 11.5.sp)
                                        if (sel) {
                                            Spacer(Modifier.width(6.dp))
                                            Text("✓", color = NexColors.Mint, fontWeight = FontWeight.Bold)
                                        }
                                    }
                                }
                            }
                        }
                        if (selected.isNotEmpty()) {
                            GlassCard(
                                modifier = Modifier.fillMaxWidth().padding(start = 12.dp, end = 12.dp, bottom = 12.dp),
                                shape = RoundedCornerShape(24.dp),
                                tint = NexColors.Mint,
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 9.dp)
                            ) {
                                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                    Text("${selected.size} selected", color = NexColors.TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                                    Spacer(Modifier.weight(1f))
                                    ToolButton(text = "Clear", onClick = { selected = emptySet() }, tint = NexColors.TextSecondary)
                                    Spacer(Modifier.width(6.dp))
                                    ToolButton(
                                        text = "Back up APKs",
                                        onClick = {
                                            if (busy != null) return@ToolButton
                                            val chosen = apps.filter { it.packageName in selected }
                                            busy = "Backing up APK files…"
                                            notice = null
                                            scope.launch {
                                                val dir = ApkTools.defaultBackupDir()
                                                val (copied, failed) = withContext(Dispatchers.IO) {
                                                    ApkTools.backupApks(chosen, dir) { p -> busy = p }
                                                }
                                                busy = null
                                                noticeOk = copied > 0
                                                notice = if (copied > 0) {
                                                    "Backed up $copied APK${if (copied == 1) "" else "s"} to Download/NexFile_APK_Backups" +
                                                        if (failed > 0) " · $failed failed" else ""
                                                } else "No APK could be backed up"
                                                selected = emptySet()
                                            }
                                        },
                                        tint = NexColors.Mint
                                    )
                                }
                            }
                        }
                    }
                }
            } else {
                ToolScreenFrame(title = "", onBack = { tab = 0 }) {
                    ToolCard(tint = NexColors.Mint.copy(alpha = 0.3f)) {
                        ToolTitle("Inspect an APK file", "Package name, version, SDK levels, signatures and permissions")
                        ToolButton(
                            text = apkFile?.let { it.name } ?: "Choose .apk file",
                            onClick = { pickingApk = true },
                            modifier = Modifier.fillMaxWidth(),
                            tint = NexColors.Sky
                        )
                        apkFile?.let { apk ->
                            ToolButton(
                                text = "Install APK",
                                onClick = {
                                    val err = FileRepository.installApk(context, apk)
                                    if (err != null) apkError = err else apkError = null
                                },
                                modifier = Modifier.fillMaxWidth(),
                                tint = NexColors.Mint
                            )
                        }
                        if (inspecting) ToolNote("Reading package…")
                        apkError?.let { ToolNote(it, NexColors.Amber) }
                        val details = apkDetails
                        if (details != null) {
                            PropertyLine("App name", details.label)
                            PropertyLine("Package", details.packageName)
                            PropertyLine("Version", "${details.versionName} (${details.versionCode})")
                            PropertyLine("Min SDK / Target SDK", "${details.minSdk} / ${details.targetSdk}")
                            PropertyLine("Size", "${FileRepository.formatSize(details.size)} (${details.size} bytes)")
                            PropertyLine("Activities", details.activities.toString())
                            PropertyLine("Signing certificates", if (details.signatures.isEmpty()) "Unsigned" else details.signatures.joinToString("\n"))
                            PropertyLine("Permissions (${details.permissions.size})", details.permissions.take(30).joinToString("\n") { "• $it" })
                        }
                    }
                }
            }
        }

        if (tab == 0 && detailApp != null) {
            val app = detailApp ?: return@Box
            androidx.compose.material3.AlertDialog(
                onDismissRequest = { detailApp = null },
                containerColor = Color(0xFF0B1017),
                shape = RoundedCornerShape(28.dp),
                title = { Text(app.label, color = NexColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 18.sp) },
                text = {
                    Column {
                        PropertyLine("Package", app.packageName)
                        PropertyLine("Version", "${app.versionName} (${app.versionCode})")
                        PropertyLine("APK size", FileRepository.formatSize(app.size))
                        PropertyLine("Type", if (app.system) "System app" else "User app")
                        PropertyLine("APK path", app.apkPath)
                    }
                },
                confirmButton = {
                    ToolButton(
                        text = "Back up APK",
                        onClick = {
                            if (busy != null) return@ToolButton
                            detailApp = null
                            busy = "Backing up ${app.label}…"
                            notice = null
                            scope.launch {
                                val dir = ApkTools.defaultBackupDir()
                                val (copied, _) = withContext(Dispatchers.IO) { ApkTools.backupApks(listOf(app), dir) }
                                busy = null
                                noticeOk = copied > 0
                                notice = if (copied > 0) "Saved to Download/NexFile_APK_Backups" else "Could not back up this APK"
                            }
                        },
                        tint = NexColors.Mint
                    )
                },
                dismissButton = {
                    ToolButton(text = "Close", onClick = { detailApp = null }, tint = NexColors.TextSecondary)
                }
            )
        }
        busy?.let { OperationOverlay(it) }
    }
}

@Composable
private fun PropertyLine(label: String, value: String) {
    Column(Modifier.padding(vertical = 4.dp)) {
        Text(label, color = NexColors.TextSecondary, fontSize = 11.sp, fontWeight = FontWeight.Medium)
        Text(value, color = NexColors.TextPrimary, fontSize = 13.sp, lineHeight = 18.sp)
    }
}

// ============================================================
// QR & Wi-Fi share
// ============================================================

@Composable
fun QrShareScreen(onBack: () -> Unit) {
    val scope = rememberCoroutineScope()
    var picking by remember { mutableStateOf(true) }
    var folder by remember { mutableStateOf<File?>(null) }
    var server by remember { mutableStateOf<LanShareServer?>(null) }
    var url by remember { mutableStateOf<String?>(null) }
    var qr by remember { mutableStateOf<android.graphics.Bitmap?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var running by remember { mutableStateOf(false) }

    fun stop() {
        server?.stop()
        running = false
        url = null
        qr = null
    }

    DisposableEffect(Unit) {
        onDispose { server?.stop() }
    }

    fun startShare(f: File) {
        server?.stop()
        val srv = LanShareServer(f)
        server = srv
        val err = srv.start()
        if (err != null) {
            error = err
            running = false
            return
        }
        val link = srv.url()
        if (link == null) {
            error = "Wi-Fi is not connected. Connect to a Wi-Fi network and try again."
            srv.stop()
            running = false
            return
        }
        url = link
        qr = QrGen.bitmap(link, 640)
        running = true
        error = null
    }

    if (picking) {
        ToolFilePicker(
            title = "QR & Wi-Fi share",
            subtitle = "Pick the folder you want to share on your Wi-Fi",
            foldersOnly = true,
            onBack = { stop(); onBack() },
            onPick = {
                val f = it.firstOrNull()
                folder = f
                picking = false
                if (f != null) startShare(f)
            }
        )
        return
    }

    ToolScreenFrame(
        title = "QR & Wi-Fi share",
        subtitle = "Others can scan the QR code and download over your local Wi-Fi. Nothing goes to the internet.",
        onBack = { stop(); onBack() },
        onClose = null,
        trailing = { ToolButton(text = "Folder", onClick = { stop(); picking = true }, tint = NexColors.Sky) }
    ) {
        ToolCard(tint = NexColors.Blue.copy(alpha = 0.35f)) {
            ToolTitle("Sharing folder", folder?.absolutePath ?: "")
            if (running && qr != null) {
                Box(
                    Modifier.fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        Modifier
                            .clip(RoundedCornerShape(18.dp))
                            .background(Color.White)
                            .padding(10.dp)
                    ) {
                        Image(
                            bitmap = qr!!.asImageBitmap(),
                            contentDescription = "Sharing QR code",
                            modifier = Modifier.size(230.dp)
                        )
                    }
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    url ?: "",
                    color = NexColors.Mint,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.fillMaxWidth()
                )
                ToolNote("Open this link or scan the QR code from another device on the same Wi-Fi. The link has a random private token and stops working when you stop sharing.")
                ToolButton(text = "Stop sharing", onClick = { stop() }, modifier = Modifier.fillMaxWidth(), tint = NexColors.Red)
            } else {
                error?.let { ToolNote(it, NexColors.Amber) }
                ToolButton(
                    text = "Start sharing again",
                    onClick = { folder?.let { startShare(it) } },
                    modifier = Modifier.fillMaxWidth(),
                    tint = NexColors.Mint
                )
            }
        }
        ToolNote("Keep this screen open while sharing. Close it to stop the server.", NexColors.TextSecondary)
    }

    @Suppress("unused")
    val unusedScope = scope
}
