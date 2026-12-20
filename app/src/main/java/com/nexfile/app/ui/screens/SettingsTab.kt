package com.nexfile.app.ui.screens

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.ViewAgenda
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.Icon
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.nexfile.app.BuildConfig
import com.nexfile.app.R
import com.nexfile.app.data.SortMode
import com.nexfile.app.data.UpdateCheck
import com.nexfile.app.data.UpdateInfo
import com.nexfile.app.data.UpdateManager
import com.nexfile.app.ui.BrowserUiState
import com.nexfile.app.ui.FilesViewModel
import com.nexfile.app.ui.components.ChoiceChip
import com.nexfile.app.ui.components.Glass
import com.nexfile.app.ui.components.GlassCard
import com.nexfile.app.ui.components.GlassPill
import com.nexfile.app.ui.components.NexButton
import com.nexfile.app.ui.theme.NexColors
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

private const val CREATOR_NAME = "Mahmud Uday"
private const val CREATOR_LINK = "https://itsuday.vercel.app"

@Composable
fun SettingsTab(vm: FilesViewModel) {
    val state by vm.state.collectAsState()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var confirmClearTrash by remember { mutableStateOf(false) }
    var confirmReset by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 0.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item { ScreenHeader("Settings", "Make NexFile work the way you like") }

        item {
            UpdatesSection(state = state, onAutoChange = vm::setAutoUpdateCheck, scope = scope)
        }

        item {
            SettingsSection("BROWSER", Icons.Rounded.Folder, NexColors.Mint) {
                SwitchRow(
                    icon = Icons.Rounded.Visibility,
                    title = "Show hidden files",
                    subtitle = "Show files and folders whose name starts with a dot",
                    checked = state.showHidden,
                    onCheckedChange = vm::setShowHidden
                )
                RowDivider()
                SwitchRow(
                    icon = Icons.Rounded.GridView,
                    title = "Grid view",
                    subtitle = "Show files as glass cards in two columns",
                    checked = state.grid,
                    onCheckedChange = vm::setGrid
                )
                RowDivider()
                SwitchRow(
                    icon = Icons.Rounded.ViewAgenda,
                    title = "Compact list",
                    subtitle = "Fit more files on screen with tighter rows",
                    checked = state.compact,
                    onCheckedChange = vm::setCompact
                )
                RowDivider()
                SwitchRow(
                    icon = Icons.Rounded.Image,
                    title = "Image thumbnails",
                    subtitle = "Show photo previews in grid view and in the file list",
                    checked = state.thumbnails,
                    onCheckedChange = vm::setThumbnails
                )
                RowDivider()
                SwitchRow(
                    icon = Icons.Rounded.WarningAmber,
                    title = "Confirm before deleting",
                    subtitle = "Ask before items are moved to the Recycle Bin",
                    checked = state.confirmDelete,
                    onCheckedChange = vm::setConfirmDelete
                )
                RowDivider()
                Column(Modifier.padding(vertical = 12.dp)) {
                    Text("Sort files by", color = NexColors.TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SortMode.entries.forEach { mode ->
                            ChoiceChip(mode.label, state.sort == mode) { vm.setSort(mode) }
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    Text("Order", color = NexColors.TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ChoiceChip("Ascending", state.ascending) { vm.setAscending(true) }
                        ChoiceChip("Descending", !state.ascending) { vm.setAscending(false) }
                    }
                }
            }
        }

        item {
            SettingsSection("APPEARANCE", Icons.Rounded.Palette, NexColors.Violet) {
                InfoRow(
                    icon = Icons.Rounded.AutoAwesome,
                    tint = NexColors.Violet,
                    title = "Obsidian AMOLED theme",
                    subtitle = "True black surfaces, deep sapphire glass cards, hairline ice edges and smooth spring motion"
                )
            }
        }

        item {
            SettingsSection("MEDIA PLAYER", Icons.Rounded.MusicNote, NexColors.Amber) {
                SwitchRow(
                    icon = Icons.Rounded.MusicNote,
                    title = "Auto-play next song",
                    subtitle = "Play the next audio file in the folder when one ends",
                    checked = state.autoPlayNext,
                    onCheckedChange = vm::setAutoPlayNext,
                    tint = NexColors.Amber
                )
                RowDivider()
                SwitchRow(
                    icon = Icons.Rounded.Visibility,
                    title = "Keep screen on while viewing",
                    subtitle = "Stop the screen from sleeping during photos, videos, music and PDFs",
                    checked = state.keepScreenOn,
                    onCheckedChange = vm::setKeepScreenOn,
                    tint = NexColors.Amber
                )
            }
        }

        item {
            SettingsSection("STORAGE & DATA", Icons.Rounded.Storage, NexColors.Sky) {
                Column(Modifier.padding(vertical = 10.dp)) {
                    ActionRow(
                        icon = Icons.Rounded.DeleteSweep,
                        tint = NexColors.Red,
                        title = "Empty Recycle Bin",
                        subtitle = "Permanently delete all items in the Recycle Bin",
                        label = "Empty",
                        labelColor = NexColors.Red,
                        onClick = { confirmClearTrash = true }
                    )
                    Spacer(Modifier.height(10.dp))
                    ActionRow(
                        icon = Icons.Rounded.RestartAlt,
                        tint = NexColors.Amber,
                        title = "Reset preferences",
                        subtitle = "Back to default sort, view and playback settings",
                        label = "Reset",
                        labelColor = NexColors.Amber,
                        onClick = { confirmReset = true }
                    )
                }
            }
        }

        item {
            SettingsSection("FILE ACCESS", Icons.Rounded.Storage, NexColors.Sky) {
                Column(Modifier.padding(vertical = 10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconBadge(Icons.Rounded.Storage, NexColors.Sky)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text("All files access", color = NexColors.TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                            Text(
                                "Needed to browse and manage files on your device",
                                color = NexColors.TextSecondary,
                                fontSize = 12.sp,
                                lineHeight = 16.sp
                            )
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(Glass.fill)
                            .border(1.dp, Glass.border, RoundedCornerShape(16.dp))
                            .clickable { openAllFilesSettings(context) }
                            .padding(vertical = 12.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.Tune, contentDescription = null, tint = NexColors.Mint, modifier = Modifier.size(17.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Open system settings", color = NexColors.Mint, fontSize = 13.5.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        item {
            SettingsSection("ABOUT", Icons.Rounded.Info, NexColors.Cyan) {
                Row(Modifier.padding(vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        Modifier
                            .size(54.dp)
                            .clip(RoundedCornerShape(17.dp))
                            .background(Color.Black.copy(alpha = 0.15f))
                            .border(1.dp, Glass.border, RoundedCornerShape(17.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Image(
                            painter = painterResource(R.mipmap.ic_launcher),
                            contentDescription = "NexFile",
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text("NexFile", color = NexColors.TextPrimary, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                        Text(
                            "Version ${BuildConfig.VERSION_NAME} (build ${BuildConfig.VERSION_CODE})",
                            color = NexColors.Mint,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "A fast file manager with built-in viewers, a junk cleaner and a storage analyzer. Your files never leave this device.",
                            color = NexColors.TextSecondary,
                            fontSize = 12.sp,
                            lineHeight = 17.sp
                        )
                    }
                }
                RowDivider()
                InfoRow(
                    icon = Icons.Rounded.WifiOff,
                    tint = NexColors.Green,
                    title = "Private by design",
                    subtitle = "The app connects to the internet only to check GitHub for app updates. Your files are never uploaded."
                )
            }
        }

        item {
            SettingsSection("CREDITS", Icons.Rounded.Person, NexColors.Pink) {
                Column(Modifier.padding(vertical = 12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            Modifier
                                .size(50.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .background(Brush.linearGradient(listOf(NexColors.Pink.copy(alpha = 0.55f), NexColors.Violet.copy(alpha = 0.55f))))
                                .border(1.dp, Glass.borderFor(NexColors.Pink), RoundedCornerShape(16.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Rounded.Person, contentDescription = null, tint = Color.White, modifier = Modifier.size(26.dp))
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text("Designed & developed by", color = NexColors.TextSecondary, fontSize = 11.5.sp)
                            Text(CREATOR_NAME, color = NexColors.TextPrimary, fontSize = 17.sp, fontWeight = FontWeight.ExtraBold)
                            Spacer(Modifier.height(2.dp))
                            Text(
                                CREATOR_LINK.removePrefix("https://"),
                                color = NexColors.Mint,
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                textDecoration = TextDecoration.Underline,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable { openLink(context, CREATOR_LINK) }
                                    .padding(vertical = 2.dp)
                            )
                        }
                    }
                    Spacer(Modifier.height(14.dp))
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(Glass.fillFor(NexColors.Pink))
                            .border(1.dp, Glass.borderFor(NexColors.Pink), RoundedCornerShape(16.dp))
                            .clickable { openLink(context, CREATOR_LINK) }
                            .padding(vertical = 12.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = null, tint = NexColors.Mint, modifier = Modifier.size(17.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Visit $CREATOR_LINK", color = NexColors.Mint, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    }
                    Spacer(Modifier.height(10.dp))
                    Text(
                        "NexFile · ${CREATOR_NAME} · Made with care",
                        color = NexColors.TextSecondary,
                        fontSize = 11.5.sp
                    )
                }
            }
        }
    }

    if (confirmClearTrash) {
        ConfirmDialog(
            title = "Empty Recycle Bin?",
            message = "All items in the Recycle Bin will be permanently deleted. This cannot be undone.",
            confirmLabel = "Empty Bin",
            danger = true,
            onDismiss = { confirmClearTrash = false },
            onConfirm = {
                confirmClearTrash = false
                vm.clearTrash()
            }
        )
    }

    if (confirmReset) {
        ConfirmDialog(
            title = "Reset preferences?",
            message = "Sort, view, playback and update settings go back to their defaults. Your files are not touched.",
            confirmLabel = "Reset",
            danger = false,
            onDismiss = { confirmReset = false },
            onConfirm = {
                confirmReset = false
                vm.resetPreferences()
            }
        )
    }
}

@Composable
private fun UpdatesSection(state: BrowserUiState, onAutoChange: (Boolean) -> Unit, scope: CoroutineScope) {
    val context = LocalContext.current
    var checking by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf<String?>(null) }
    var statusOk by remember { mutableStateOf(true) }
    var update by remember { mutableStateOf<UpdateInfo?>(null) }
    var progress by remember { mutableIntStateOf(-1) }
    var errorText by remember { mutableStateOf<String?>(null) }
    var apkFile by remember { mutableStateOf<File?>(null) }

    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    fun askNotifications() {
        try {
            if (Build.VERSION.SDK_INT >= 33 &&
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
            ) {
                permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        } catch (_: Exception) {
        }
    }

    fun startCheck() {
        if (checking || progress >= 0) return
        askNotifications()
        checking = true
        status = null
        errorText = null
        update = null
        apkFile = null
        scope.launch {
            when (val result = withContext(Dispatchers.IO) { UpdateManager.check() }) {
                is UpdateCheck.Available -> {
                    update = result.info
                    statusOk = true
                    status = "New build available: ${result.info.versionName} (build ${result.info.build})"
                }
                UpdateCheck.UpToDate -> {
                    statusOk = true
                    status = "You are on the latest build."
                }
                is UpdateCheck.Failed -> {
                    statusOk = false
                    status = "Could not check for updates: ${result.message}"
                }
            }
            checking = false
        }
    }

    fun downloadAndInstall() {
        val info = update ?: return
        if (progress >= 0) return
        errorText = null
        val existing = apkFile
        if (existing != null && existing.exists()) {
            val err = UpdateManager.install(context, existing)
            if (err != null) errorText = err
            return
        }
        progress = 0
        scope.launch {
            try {
                val file = withContext(Dispatchers.IO) {
                    UpdateManager.download(context, info.apkUrl) { p -> progress = p }
                }
                apkFile = file
                progress = -1
                val err = UpdateManager.install(context, file)
                if (err != null) errorText = err
            } catch (e: Exception) {
                errorText = e.message ?: "Download failed"
                progress = -1
            }
        }
    }

    SettingsSection("UPDATES", Icons.Rounded.SystemUpdate, NexColors.Green) {
        Column(Modifier.padding(vertical = 10.dp)) {
            InfoRow(
                icon = Icons.Rounded.SystemUpdate,
                tint = NexColors.Green,
                title = "NexFile ${BuildConfig.VERSION_NAME} · build ${BuildConfig.VERSION_CODE}",
                subtitle = "Updates come straight from GitHub Releases"
            )
            RowDivider()
            SwitchRow(
                icon = Icons.Rounded.SystemUpdate,
                title = "Automatic update check",
                subtitle = "Checks about every 12 hours and shows a notification and in-app prompt when a new build is ready",
                checked = state.autoUpdateCheck,
                onCheckedChange = { on ->
                    onAutoChange(on)
                    if (on) askNotifications()
                },
                tint = NexColors.Green
            )
            RowDivider()
            ActionRow(
                icon = Icons.Rounded.SystemUpdate,
                tint = NexColors.Mint,
                title = "Check for updates",
                subtitle = "Look for a new build right now",
                label = if (checking) "Checking…" else "Check",
                labelColor = NexColors.Mint,
                onClick = { startCheck() }
            )
            if (status != null) {
                Spacer(Modifier.height(8.dp))
                Text(
                    status ?: "",
                    color = if (statusOk) NexColors.Mint else NexColors.Amber,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.Medium
                )
            }
            val info = update
            if (info != null) {
                Spacer(Modifier.height(12.dp))
                Column(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(Glass.fillFor(NexColors.Green))
                        .border(1.dp, Glass.borderFor(NexColors.Green), RoundedCornerShape(18.dp))
                        .padding(14.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        GlassPill("New · build ${info.build}", tint = NexColors.Green)
                        Spacer(Modifier.weight(1f))
                        Text(
                            "v${info.versionName}",
                            color = NexColors.TextPrimary,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    if (info.notes.isNotBlank() && info.notes.length < 400) {
                        Spacer(Modifier.height(8.dp))
                        Text(
                            info.notes,
                            color = NexColors.TextSecondary,
                            fontSize = 12.sp,
                            lineHeight = 17.sp
                        )
                    }
                    Spacer(Modifier.height(12.dp))
                    if (progress >= 0) {
                        Text(
                            "Downloading… $progress%",
                            color = NexColors.TextPrimary,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Spacer(Modifier.height(8.dp))
                        Box(
                            Modifier
                                .fillMaxWidth()
                                .height(7.dp)
                                .clip(RoundedCornerShape(50))
                                .background(Color.White.copy(alpha = 0.10f))
                        ) {
                            Box(
                                Modifier
                                    .fillMaxWidth((progress.coerceIn(0, 100)) / 100f)
                                    .height(7.dp)
                                    .clip(RoundedCornerShape(50))
                                    .background(NexColors.iridescent)
                            )
                        }
                    } else {
                        NexButton(
                            text = if (apkFile != null) "Install update" else "Download & install",
                            onClick = { downloadAndInstall() },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
            if (errorText != null) {
                Spacer(Modifier.height(8.dp))
                Text(
                    errorText ?: "",
                    color = NexColors.Amber,
                    fontSize = 12.5.sp,
                    lineHeight = 17.sp
                )
            }
        }
    }
}

@Composable
private fun SettingsSection(
    title: String,
    icon: ImageVector,
    tint: Color,
    content: @Composable ColumnScope.() -> Unit
) {
    Column {
        Row(
            Modifier.padding(start = 6.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(14.dp))
            Spacer(Modifier.width(6.dp))
            Text(
                title,
                color = NexColors.TextSecondary,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.2.sp
            )
        }
        GlassCard(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(26.dp),
            tint = tint.copy(alpha = 0.55f),
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 4.dp)
        ) {
            Column(content = content)
        }
    }
}

@Composable
private fun RowDivider() {
    Box(
        Modifier
            .fillMaxWidth()
            .height(1.dp)
            .background(Brush.horizontalGradient(listOf(Color.Transparent, Color.White.copy(alpha = 0.14f), Color.Transparent)))
    )
}

@Composable
private fun IconBadge(icon: ImageVector, tint: Color) {
    val shape = RoundedCornerShape(13.dp)
    Box(
        Modifier
            .size(40.dp)
            .clip(shape)
            .background(Brush.linearGradient(listOf(tint.copy(alpha = 0.30f), tint.copy(alpha = 0.08f))))
            .border(1.dp, Glass.borderFor(tint.copy(alpha = 0.7f)), shape),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(20.dp))
    }
}

@Composable
private fun SwitchRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    tint: Color = NexColors.Mint
) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconBadge(icon, if (checked) tint else NexColors.TextSecondary)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(title, color = NexColors.TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            Text(subtitle, color = NexColors.TextSecondary, fontSize = 12.sp, lineHeight = 16.sp)
        }
        Spacer(Modifier.width(8.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = NexColors.OnMint,
                checkedTrackColor = tint,
                uncheckedThumbColor = NexColors.TextSecondary,
                uncheckedTrackColor = NexColors.Surface3,
                uncheckedBorderColor = NexColors.Outline
            )
        )
    }
}

@Composable
private fun InfoRow(icon: ImageVector, tint: Color, title: String, subtitle: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        IconBadge(icon, tint)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(title, color = NexColors.TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            Text(subtitle, color = NexColors.TextSecondary, fontSize = 12.sp, lineHeight = 16.sp)
        }
    }
}

@Composable
private fun ActionRow(
    icon: ImageVector,
    tint: Color,
    title: String,
    subtitle: String,
    label: String,
    labelColor: Color,
    onClick: () -> Unit
) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconBadge(icon, tint)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(title, color = NexColors.TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            Text(subtitle, color = NexColors.TextSecondary, fontSize = 12.sp, lineHeight = 16.sp)
        }
        Spacer(Modifier.width(8.dp))
        val shape = RoundedCornerShape(50)
        Box(
            Modifier
                .clip(shape)
                .background(labelColor.copy(alpha = 0.14f))
                .border(1.dp, labelColor.copy(alpha = 0.45f), shape)
                .padding(horizontal = 12.dp, vertical = 6.dp)
        ) {
            Text(label, color = labelColor, fontSize = 12.sp, fontWeight = FontWeight.Bold)
        }
    }
}

private fun openAllFilesSettings(context: Context) {
    val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
        Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION, Uri.parse("package:${context.packageName}"))
    } else {
        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${context.packageName}"))
    }
    try {
        context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    } catch (_: Exception) {
        try {
            context.startActivity(Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (_: Exception) {
        }
    }
}

private fun openLink(context: Context, url: String) {
    try {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
    } catch (_: Exception) {
    }
}

@Suppress("unused")
private val unusedIcons = listOf(Icons.Rounded.CleaningServices, Icons.Rounded.Download)
