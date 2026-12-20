package com.nexfile.app.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Android
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.CompareArrows
import androidx.compose.material.icons.rounded.DataObject
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.DriveFileRenameOutline
import androidx.compose.material.icons.rounded.FolderZip
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nexfile.app.data.FileItem
import com.nexfile.app.data.FileRepository
import com.nexfile.app.data.SortMode
import com.nexfile.app.data.ToolStore
import com.nexfile.app.ui.FilesViewModel
import com.nexfile.app.ui.components.Glass
import com.nexfile.app.ui.components.GlassCard
import com.nexfile.app.ui.components.GlassIconButton
import com.nexfile.app.ui.components.NexButton
import com.nexfile.app.ui.theme.NexColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

enum class ToolScreen {
    HUB, BATCH_RENAME, DUPLICATES, COMPARE, CLEANUP, DOWNLOADS, ARCHIVES, PDF, IMAGE, JSON, OFFICE,
    APK, QR, VAULT, LOCK, GALLERY, MUSIC, HISTORY, BACKUP
}

@Composable
fun ToolsTab(vm: FilesViewModel) {
    var screen by remember { mutableStateOf(ToolScreen.HUB) }
    val back = { screen = ToolScreen.HUB }
    AnimatedContent(
        targetState = screen,
        transitionSpec = {
            val toHub = targetState == ToolScreen.HUB
            if (toHub) {
                (fadeIn(tween(260, easing = FastOutSlowInEasing)) +
                    slideInHorizontally(tween(340, easing = FastOutSlowInEasing)) { -it / 10 }) togetherWith
                    (fadeOut(tween(180, easing = FastOutSlowInEasing)) +
                        slideOutHorizontally(tween(260, easing = FastOutSlowInEasing)) { it / 14 })
            } else {
                (fadeIn(tween(280, easing = FastOutSlowInEasing)) +
                    slideInHorizontally(tween(360, easing = FastOutSlowInEasing)) { it / 10 }) togetherWith
                    (fadeOut(tween(180, easing = FastOutSlowInEasing)) +
                        slideOutHorizontally(tween(260, easing = FastOutSlowInEasing)) { -it / 14 })
            }
        },
        label = "toolScreen"
    ) { t ->
        when (t) {
            ToolScreen.HUB -> ToolsHub(onOpen = { screen = it })
            ToolScreen.BATCH_RENAME -> BatchRenameScreen(onBack = back)
            ToolScreen.DUPLICATES -> DuplicateFinderScreen(onBack = back)
            ToolScreen.COMPARE -> FolderCompareScreen(onBack = back)
            ToolScreen.CLEANUP -> CleanupCenterScreen(onBack = back)
            ToolScreen.DOWNLOADS -> DownloadsScreen(vm = vm, onBack = back)
            ToolScreen.ARCHIVES -> ArchiveScreen(onBack = back)
            ToolScreen.PDF -> PdfStudioScreen(onBack = back)
            ToolScreen.IMAGE -> ImageStudioScreen(onBack = back)
            ToolScreen.JSON -> JsonFormatterScreen(onBack = back)
            ToolScreen.OFFICE -> OfficePreviewScreen(onBack = back)
            ToolScreen.APK -> ApkManagerScreen(onBack = back)
            ToolScreen.QR -> QrShareScreen(onBack = back)
            ToolScreen.VAULT -> VaultScreen(onBack = back)
            ToolScreen.LOCK -> AppLockSettingsScreen(onBack = back)
            ToolScreen.GALLERY -> GalleryScreen(vm = vm, onBack = back)
            ToolScreen.MUSIC -> MusicScreen(onBack = back)
            ToolScreen.HISTORY -> HistoryScreen(onBack = back)
            ToolScreen.BACKUP -> BackupRestoreScreen(onBack = back)
        }
    }
}

private data class HubItem(val screen: ToolScreen, val title: String, val subtitle: String, val icon: ImageVector, val tint: Color)

@Composable
private fun ToolsHub(onOpen: (ToolScreen) -> Unit) {
    val sections = remember {
        listOf(
            "FILES" to listOf(
                HubItem(ToolScreen.BATCH_RENAME, "Batch rename", "Rename many files with a pattern", Icons.Rounded.DriveFileRenameOutline, NexColors.Blue),
                HubItem(ToolScreen.DUPLICATES, "Duplicate finder", "Find identical files by SHA-256", Icons.Rounded.ContentCopy, NexColors.Sky),
                HubItem(ToolScreen.COMPARE, "Folder compare", "See what differs between two folders", Icons.Rounded.CompareArrows, NexColors.Indigo),
                HubItem(ToolScreen.DOWNLOADS, "Downloads", "Open, share and delete downloads", Icons.Rounded.Download, NexColors.Mint),
                HubItem(ToolScreen.HISTORY, "Operation history", "Recent actions and rename undo", Icons.Rounded.History, NexColors.Lavender),
                HubItem(ToolScreen.BACKUP, "Backup & restore", "Save settings, favorites, tags", Icons.Rounded.Backup, NexColors.Sky)
            ),
            "STORAGE" to listOf(
                HubItem(ToolScreen.CLEANUP, "Cleanup center", "Junk, duplicates, large, old, empty", Icons.Rounded.CleaningServices, NexColors.Amber)
            ),
            "MEDIA" to listOf(
                HubItem(ToolScreen.GALLERY, "Gallery & albums", "Timeline and albums of your photos", Icons.Rounded.PhotoLibrary, NexColors.Sky),
                HubItem(ToolScreen.MUSIC, "Music & playlists", "Play local music and make playlists", Icons.Rounded.MusicNote, NexColors.Lavender)
            ),
            "TOOLS" to listOf(
                HubItem(ToolScreen.ARCHIVES, "Archive manager", "ZIP, 7Z, TAR, GZIP, RAR, passwords", Icons.Rounded.FolderZip, NexColors.Blue),
                HubItem(ToolScreen.PDF, "PDF studio", "Merge, split, extract, rotate", Icons.Rounded.PictureAsPdf, NexColors.Sky),
                HubItem(ToolScreen.IMAGE, "Image studio", "Compress, resize, convert, rotate, crop", Icons.Rounded.Image, NexColors.Indigo),
                HubItem(ToolScreen.JSON, "JSON formatter", "Pretty print and validate JSON", Icons.Rounded.DataObject, NexColors.Mint),
                HubItem(ToolScreen.OFFICE, "Office preview", "Read DOCX, XLSX and PPTX text", Icons.Rounded.Description, NexColors.Lavender),
                HubItem(ToolScreen.QR, "QR & Wi-Fi share", "Share a folder over local Wi-Fi", Icons.Rounded.QrCode2, NexColors.Blue),
                HubItem(ToolScreen.APK, "APK manager", "Inspect and back up installed apps", Icons.Rounded.Android, NexColors.Mint)
            ),
            "SECURITY" to listOf(
                HubItem(ToolScreen.VAULT, "Private vault", "AES-256 encrypted private files", Icons.Rounded.Shield, NexColors.Blue),
                HubItem(ToolScreen.LOCK, "App lock", "PIN and biometric unlock", Icons.Rounded.Lock, NexColors.Sky)
            )
        )
    }
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 30.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            ScreenHeader(
                title = "Tools",
                subtitle = "Powerful extras: clean, convert, inspect, protect and share"
            )
        }
        for ((section, entries) in sections) {
            item(key = "h_$section") {
                Text(
                    section,
                    color = NexColors.TextSecondary,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.2.sp,
                    modifier = Modifier.padding(start = 6.dp, top = 8.dp, bottom = 2.dp)
                )
            }
            items(entries, key = { it.screen.name }) { entry ->
                HubCard(entry) { onOpen(entry.screen) }
            }
        }
        item {
            Text(
                "All tools work offline on this device. Files are only changed after you confirm.",
                color = NexColors.TextSecondary.copy(alpha = 0.8f),
                fontSize = 11.5.sp,
                modifier = Modifier.padding(horizontal = 6.dp, vertical = 8.dp)
            )
        }
    }
}

@Composable
private fun HubCard(item: HubItem, onClick: () -> Unit) {
    GlassCard(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        tint = item.tint.copy(alpha = 0.55f),
        onClick = onClick,
        contentPadding = PaddingValues(horizontal = 13.dp, vertical = 12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .size(42.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(item.tint.copy(alpha = 0.18f))
                    .border(1.dp, Glass.borderFor(item.tint.copy(alpha = 0.6f)), RoundedCornerShape(14.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(item.icon, contentDescription = null, tint = item.tint, modifier = Modifier.size(21.dp))
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(item.title, color = NexColors.TextPrimary, fontSize = 14.5.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(1.dp))
                Text(item.subtitle, color = NexColors.TextSecondary, fontSize = 12.sp, lineHeight = 16.sp)
            }
            Spacer(Modifier.width(6.dp))
            Icon(Icons.Rounded.CompareArrows, contentDescription = null, tint = Color.Transparent, modifier = Modifier.size(1.dp))
        }
    }
}

// ---------- Shared tool UI pieces ----------

@Composable
fun ToolHeader(title: String, subtitle: String = "", onBack: () -> Unit, trailing: @Composable () -> Unit = {}) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(start = 10.dp, end = 14.dp, top = 12.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        GlassIconButton(
            icon = Icons.AutoMirrored.Rounded.ArrowBack,
            contentDescription = "Back",
            onClick = onBack,
            tint = NexColors.TextPrimary,
            size = 40.dp,
            iconSize = 20.dp
        )
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(title, color = NexColors.TextPrimary, fontSize = 20.sp, fontWeight = FontWeight.ExtraBold)
            if (subtitle.isNotBlank()) {
                Text(subtitle, color = NexColors.TextSecondary, fontSize = 12.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
        }
        trailing()
    }
}

@Composable
fun ToolScreenFrame(
    title: String,
    subtitle: String = "",
    onBack: () -> Unit,
    trailing: @Composable () -> Unit = {},
    content: @Composable ColumnScope.() -> Unit
) {
    Column(Modifier.fillMaxSize()) {
        ToolHeader(title, subtitle, onBack, trailing)
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(start = 16.dp, end = 16.dp, bottom = 28.dp)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            content = content
        )
    }
}

@Composable
fun ToolCard(modifier: Modifier = Modifier, tint: Color = Color.Transparent, content: @Composable ColumnScope.() -> Unit) {
    GlassCard(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        tint = tint,
        contentPadding = PaddingValues(14.dp)
    ) {
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp), content = content)
    }
}

@Composable
fun ToolTitle(text: String, subtitle: String = "") {
    Column {
        Text(text, color = NexColors.TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.Bold)
        if (subtitle.isNotBlank()) {
            Spacer(Modifier.height(2.dp))
            Text(subtitle, color = NexColors.TextSecondary, fontSize = 12.sp, lineHeight = 17.sp)
        }
    }
}

@Composable
fun ToolNote(text: String, tint: Color = NexColors.TextSecondary) {
    Text(text, color = tint, fontSize = 12.5.sp, lineHeight = 18.sp, fontWeight = FontWeight.Medium)
}

@Composable
fun ToolButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    tint: Color = NexColors.Mint,
    icon: ImageVector? = null
) {
    val shape = RoundedCornerShape(16.dp)
    Row(
        modifier
            .clip(shape)
            .background(tint.copy(alpha = if (enabled) 0.16f else 0.06f))
            .border(1.dp, tint.copy(alpha = if (enabled) 0.50f else 0.20f), shape)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 11.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, tint = if (enabled) tint else NexColors.TextSecondary.copy(alpha = 0.5f), modifier = Modifier.size(17.dp))
            Spacer(Modifier.width(7.dp))
        }
        Text(
            text,
            color = if (enabled) tint else NexColors.TextSecondary.copy(alpha = 0.5f),
            fontSize = 13.5.sp,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
fun ToolPrimaryButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) {
    NexButton(text = text, onClick = onClick, modifier = modifier, enabled = enabled)
}

// ---------- Reusable file / folder picker ----------

@Composable
fun ToolFilePicker(
    title: String,
    subtitle: String = "Choose a file",
    multi: Boolean = false,
    foldersOnly: Boolean = false,
    allowPickCurrentFolder: Boolean = false,
    accept: (File) -> Boolean = { true },
    onBack: () -> Unit,
    onPick: (List<File>) -> Unit
) {
    var dir by remember { mutableStateOf(FileRepository.root) }
    var items by remember { mutableStateOf<List<FileItem>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var selected by remember { mutableStateOf(setOf<String>()) }

    LaunchedEffect(dir) {
        loading = true
        selected = emptySet()
        val loaded = withContext(Dispatchers.IO) {
            try {
                FileRepository.list(dir, false, SortMode.NAME, true)
            } catch (_: Exception) {
                emptyList()
            }
        }
        items = loaded
        loading = false
    }

    fun goBack() {
        val parent = dir.parentFile
        val rootPath = FileRepository.root.absolutePath
        if (dir.absolutePath != rootPath && parent != null && parent.absolutePath.startsWith(rootPath)) {
            dir = parent
        } else {
            onBack()
        }
    }

    BackHandler { goBack() }

    Column(Modifier.fillMaxSize()) {
        ToolHeader(title, subtitle, onBack = { goBack() })
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                dir.absolutePath.removePrefix(FileRepository.root.absolutePath).ifEmpty { "/ Internal storage" },
                color = NexColors.TextSecondary,
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            if (allowPickCurrentFolder || foldersOnly) {
                ToolButton(
                    text = if (foldersOnly) "Select this folder" else "Use this folder",
                    onClick = { onPick(listOf(dir)) },
                    tint = NexColors.Mint
                )
            }
        }
        val visible = remember(items, foldersOnly, accept) {
            items.filter { item ->
                if (item.isDirectory) true else !foldersOnly && accept(item.file)
            }
        }
        if (loading) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("Loading…", color = NexColors.TextSecondary, fontSize = 13.sp)
            }
        } else if (visible.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("Nothing to pick in this folder", color = NexColors.TextSecondary, fontSize = 13.sp)
            }
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 6.dp, bottom = 110.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(visible, key = { it.file.absolutePath }) { item ->
                    if (item.isDirectory) {
                        FileRow(
                            item = item,
                            isSelected = false,
                            compact = true,
                            onClick = { dir = item.file }
                        )
                    } else {
                        val path = item.file.absolutePath
                        FileRow(
                            item = item,
                            isSelected = path in selected,
                            compact = true,
                            onClick = {
                                if (multi) {
                                    selected = if (path in selected) selected - path else selected + path
                                } else {
                                    onPick(listOf(item.file))
                                }
                            }
                        )
                    }
                }
            }
            if (multi) {
                Box(Modifier.fillMaxWidth().padding(start = 14.dp, end = 14.dp, bottom = 14.dp)) {
                    ToolPrimaryButton(
                        text = if (selected.isEmpty()) "Select files above" else "Use ${selected.size} selected",
                        onClick = { onPick(selected.map { File(it) }) },
                        modifier = Modifier.fillMaxWidth(),
                        enabled = selected.isNotEmpty()
                    )
                }
            }
        }
    }
}

/** Small helper to show the current store data version and force refresh where needed. */
fun toolStore(context: android.content.Context): ToolStore = ToolStore(context)
