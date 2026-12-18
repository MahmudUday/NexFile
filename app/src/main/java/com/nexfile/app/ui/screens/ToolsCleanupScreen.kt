package com.nexfile.app.ui.screens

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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nexfile.app.data.CacheGroup
import com.nexfile.app.data.CleanupScheduler
import com.nexfile.app.data.DuplicateGroup
import com.nexfile.app.data.FileItem
import com.nexfile.app.data.FileRepository
import com.nexfile.app.data.FileTools
import com.nexfile.app.data.StorageAnalyzer
import com.nexfile.app.data.StorageSummary
import com.nexfile.app.data.ToolStore
import com.nexfile.app.data.TrashManager
import com.nexfile.app.ui.components.GlassCard
import com.nexfile.app.ui.components.GradientProgress
import com.nexfile.app.ui.components.OperationOverlay
import com.nexfile.app.ui.theme.NexColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.roundToInt

private data class CleanupData(
    val caches: List<CacheGroup> = emptyList(),
    val emptyFolders: List<File> = emptyList(),
    val zeroFiles: List<FileItem> = emptyList(),
    val largeFiles: List<FileItem> = emptyList(),
    val oldFiles: List<FileItem> = emptyList(),
    val photoDupes: List<DuplicateGroup> = emptyList(),
    val summary: StorageSummary = StorageSummary(0, 0, 0)
)

@Composable
fun CleanupCenterScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val store = remember { ToolStore(context) }
    var data by remember { mutableStateOf(CleanupData()) }
    var scanning by remember { mutableStateOf(true) }
    var progress by remember { mutableStateOf("Starting scan…") }
    var refresh by remember { mutableIntStateOf(0) }
    var selectedFiles by remember { mutableStateOf(setOf<String>()) }
    var selectedFolders by remember { mutableStateOf(setOf<String>()) }
    var confirmTrash by remember { mutableStateOf(false) }
    var confirmCaches by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf<String?>(null) }
    var notice by remember { mutableStateOf<String?>(null) }
    var scheduled by remember { mutableStateOf(store.scheduledCleanup) }

    LaunchedEffect(refresh) {
        scanning = true
        selectedFiles = emptySet()
        selectedFolders = emptySet()
        data = withContext(Dispatchers.IO) {
            val root = FileRepository.root
            progress = "Checking app caches…"
            val caches = StorageAnalyzer.scanCaches(root) { !isActive }
            progress = "Looking for empty folders…"
            val empty = FileTools.findEmptyFolders(root) { !isActive }
            progress = "Looking for zero-byte files…"
            val zero = FileTools.findZeroByteFiles(root) { !isActive }
            progress = "Looking for files over 50 MB…"
            val large = FileTools.findLargeFiles(root, 50L * 1024 * 1024) { !isActive }
            progress = "Looking for files older than 1 year…"
            val old = FileTools.findOldFiles(root, 365L * 24 * 60 * 60 * 1000) { !isActive }
            progress = "Comparing photos by hash…"
            val dupes = FileTools.findDuplicates(root, imagesOnly = true, onProgress = { p -> progress = p }, cancelled = { !isActive })
            progress = "Done"
            CleanupData(caches, empty, zero, large, old, dupes, StorageAnalyzer.summary())
        }
        scanning = false
    }

    val junkBytes = remember(data) {
        data.caches.sumOf { it.bytes } +
            data.zeroFiles.sumOf { it.size } +
            data.photoDupes.sumOf { it.wasted } +
            data.oldFiles.sumOf { it.size }
    }
    val score = remember(data, junkBytes) {
        val usagePenalty = (data.summary.usedFraction * 35f)
        val junkPenalty = (junkBytes / (100f * 1024 * 1024)).coerceAtMost(20f)
        val emptyPenalty = (data.emptyFolders.size / 10f).coerceAtMost(10f)
        (100f - usagePenalty - junkPenalty - emptyPenalty).roundToInt().coerceIn(10, 100)
    }

    fun toggleFile(item: FileItem) {
        val path = item.file.absolutePath
        selectedFiles = if (path in selectedFiles) selectedFiles - path else selectedFiles + path
    }
    val totalSelected = selectedFiles.size + selectedFolders.size

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            ToolHeader(
                title = "Cleanup center",
                subtitle = "Storage health, junk, duplicates and smart suggestions",
                onBack = onBack,
                trailing = {
                    ToolButton(
                        text = if (scanning) "Scanning…" else "Rescan",
                        onClick = { if (!scanning) refresh++ },
                        enabled = !scanning,
                        tint = NexColors.Sky
                    )
                }
            )
            LazyColumn(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 130.dp),
                verticalArrangement = Arrangement.spacedBy(11.dp)
            ) {
                if (scanning) {
                    item {
                        ToolCard(tint = NexColors.Sky.copy(alpha = 0.4f)) {
                            ToolTitle("Scanning your storage…", progress)
                        }
                    }
                }
                item {
                    GlassCard(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(26.dp),
                        tint = NexColors.Indigo,
                        contentPadding = PaddingValues(16.dp)
                    ) {
                        Column(Modifier.fillMaxWidth()) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text("Storage health", color = NexColors.TextSecondary, fontSize = 12.sp)
                                    Text(
                                        when {
                                            score >= 85 -> "Excellent"
                                            score >= 65 -> "Good"
                                            score >= 45 -> "Needs cleanup"
                                            else -> "Low on space"
                                        },
                                        color = NexColors.TextPrimary, fontSize = 20.sp, fontWeight = FontWeight.Bold
                                    )
                                }
                                Text(
                                    "$score",
                                    style = TextStyle(fontSize = 34.sp, fontWeight = FontWeight.ExtraBold, brush = NexColors.textGradient)
                                )
                            }
                            Spacer(Modifier.height(10.dp))
                            GradientProgress(fraction = score / 100f)
                            Spacer(Modifier.height(12.dp))
                            Text(
                                "${FileRepository.formatSize(data.summary.used)} used of ${FileRepository.formatSize(data.summary.total)} · ${FileRepository.formatSize(data.summary.free)} free",
                                color = NexColors.TextSecondary, fontSize = 12.sp
                            )
                        }
                    }
                }

                // Smart suggestions
                item {
                    val suggestions = buildList {
                        if (data.caches.isNotEmpty()) add("Clean ${FileRepository.formatSize(data.caches.sumOf { it.bytes })} of app cache files.")
                        if (data.photoDupes.isNotEmpty()) add("Remove ${data.photoDupes.sumOf { it.wasted } / (1024 * 1024)} MB of duplicate photos.")
                        if (data.largeFiles.isNotEmpty()) add("${data.largeFiles.size} large file${if (data.largeFiles.size == 1) "" else "s"} take over 50 MB each. Review them.")
                        if (data.oldFiles.isNotEmpty()) add("${data.oldFiles.size} file${if (data.oldFiles.size == 1) "" else "s"} have not changed in over a year.")
                        if (data.emptyFolders.isNotEmpty()) add("${data.emptyFolders.size} empty folder${if (data.emptyFolders.size == 1) "" else "s"} can be removed.")
                        if (data.zeroFiles.isNotEmpty()) add("${data.zeroFiles.size} empty (0 byte) file${if (data.zeroFiles.size == 1) "" else "s"} found.")
                        if (data.summary.usedFraction > 0.9f) add("Storage is over 90% full. Free space to keep the phone fast.")
                    }
                    ToolCard(tint = NexColors.Amber.copy(alpha = 0.35f)) {
                        ToolTitle("Smart suggestions", if (suggestions.isEmpty()) "Your storage looks clean." else "Based on this scan")
                        suggestions.forEach { s ->
                            Text("• $s", color = NexColors.TextPrimary, fontSize = 13.sp, lineHeight = 18.sp)
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text("Scheduled cleanup reminder", color = NexColors.TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                                Text(
                                    "Checks once a day and notifies you when junk is found. Nothing is deleted without your confirmation.",
                                    color = NexColors.TextSecondary, fontSize = 12.sp, lineHeight = 16.sp
                                )
                            }
                            Spacer(Modifier.width(8.dp))
                            Switch(
                                checked = scheduled,
                                onCheckedChange = { on ->
                                    scheduled = on
                                    store.scheduledCleanup = on
                                    CleanupScheduler.schedule(context, on)
                                    notice = if (on) "Daily cleanup reminder is on" else "Daily cleanup reminder is off"
                                },
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = NexColors.OnMint,
                                    checkedTrackColor = NexColors.Mint,
                                    uncheckedThumbColor = NexColors.TextSecondary,
                                    uncheckedTrackColor = NexColors.Surface3,
                                    uncheckedBorderColor = NexColors.Outline
                                )
                            )
                        }
                    }
                }

                // Junk caches
                if (!scanning && data.caches.isNotEmpty()) {
                    item {
                        val total = data.caches.sumOf { it.bytes }
                        ToolCard(tint = NexColors.Amber.copy(alpha = 0.3f)) {
                            ToolTitle("Junk & app cache", "${data.caches.size} folder${if (data.caches.size == 1) "" else "s"} · ${FileRepository.formatSize(total)}")
                            data.caches.take(8).forEach { group ->
                                Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Column(Modifier.weight(1f)) {
                                        Text(group.label, color = NexColors.TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.Medium, maxLines = 1)
                                        Text("${group.fileCount} files", color = NexColors.TextSecondary, fontSize = 11.sp)
                                    }
                                    Text(FileRepository.formatSize(group.bytes), color = NexColors.Amber, fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                            ToolButton(
                                text = "Clean all caches · free ${FileRepository.formatSize(total)}",
                                onClick = { confirmCaches = true },
                                modifier = Modifier.fillMaxWidth(),
                                tint = NexColors.Amber
                            )
                        }
                    }
                }

                // Empty folders
                if (!scanning && data.emptyFolders.isNotEmpty()) {
                    item {
                        ToolSectionLabel("Empty folders (${data.emptyFolders.size})")
                    }
                    item {
                        ToolCard {
                            data.emptyFolders.take(30).forEach { folder ->
                                val path = folder.absolutePath
                                val sel = path in selectedFolders
                                SelectableRow(
                                    title = folder.name,
                                    subtitle = folder.parent ?: "",
                                    selected = sel,
                                    onClick = {
                                        selectedFolders = if (sel) selectedFolders - path else selectedFolders + path
                                    }
                                )
                            }
                            if (data.emptyFolders.size > 30) ToolNote("+ ${data.emptyFolders.size - 30} more empty folders")
                        }
                    }
                }

                // Zero byte files
                if (!scanning && data.zeroFiles.isNotEmpty()) {
                    item { ToolSectionLabel("Empty files · 0 bytes (${data.zeroFiles.size})") }
                    items(data.zeroFiles.take(30).size) { i ->
                        val item = data.zeroFiles[i]
                        FileRow(
                            item = item,
                            isSelected = item.file.absolutePath in selectedFiles,
                            showParentPath = true,
                            compact = true,
                            onClick = { toggleFile(item) }
                        )
                    }
                }

                // Duplicate photos
                if (!scanning && data.photoDupes.isNotEmpty()) {
                    item {
                        ToolSectionLabel(
                            "Duplicate photos",
                            "${data.photoDupes.size} group${if (data.photoDupes.size == 1) "" else "s"} · ${FileRepository.formatSize(data.photoDupes.sumOf { it.wasted })} wasted"
                        )
                    }
                    items(data.photoDupes.take(12).size) { gi ->
                        val group = data.photoDupes[gi]
                        ToolCard(tint = NexColors.Sky.copy(alpha = 0.3f)) {
                            ToolTitle("${group.files.size} identical photos · ${FileRepository.formatSize(group.size)} each", "Tap the copies you want to delete. The first one is kept.")
                            group.files.forEachIndexed { index, file ->
                                val path = file.absolutePath
                                val sel = path in selectedFiles
                                SelectableRow(
                                    title = file.name,
                                    subtitle = (if (index == 0) "Keep · " else "Copy · ") + (file.parent ?: ""),
                                    selected = sel,
                                    onClick = {
                                        selectedFiles = if (sel) selectedFiles - path else selectedFiles + path
                                    }
                                )
                            }
                        }
                    }
                }

                // Large files
                if (!scanning && data.largeFiles.isNotEmpty()) {
                    item { ToolSectionLabel("Large files · over 50 MB (${data.largeFiles.size})", "Tap to select for deleting") }
                    items(data.largeFiles.take(40).size) { i ->
                        val item = data.largeFiles[i]
                        FileRow(
                            item = item,
                            isSelected = item.file.absolutePath in selectedFiles,
                            showParentPath = true,
                            compact = true,
                            onClick = { toggleFile(item) }
                        )
                    }
                }

                // Old files
                if (!scanning && data.oldFiles.isNotEmpty()) {
                    item { ToolSectionLabel("Old files · older than 1 year (${data.oldFiles.size})", "Tap to select for deleting") }
                    items(data.oldFiles.take(40).size) { i ->
                        val item = data.oldFiles[i]
                        FileRow(
                            item = item,
                            isSelected = item.file.absolutePath in selectedFiles,
                            showParentPath = true,
                            compact = true,
                            onClick = { toggleFile(item) }
                        )
                    }
                }

                if (!scanning && data.caches.isEmpty() && data.emptyFolders.isEmpty() && data.zeroFiles.isEmpty() &&
                    data.largeFiles.isEmpty() && data.oldFiles.isEmpty() && data.photoDupes.isEmpty()
                ) {
                    item { ToolNote("Nothing to clean was found. Your storage looks tidy.", NexColors.Mint) }
                }

                notice?.let { msg ->
                    item { ToolNote(msg, NexColors.Mint) }
                }
            }
        }

        if (totalSelected > 0 && !scanning) {
            GlassCard(
                modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(start = 12.dp, end = 12.dp, bottom = 12.dp),
                shape = RoundedCornerShape(26.dp),
                tint = NexColors.Mint,
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp)
            ) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("$totalSelected selected", color = NexColors.TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.weight(1f))
                    ToolButton(text = "Clear", onClick = { selectedFiles = emptySet(); selectedFolders = emptySet() }, tint = NexColors.TextSecondary)
                    Spacer(Modifier.width(6.dp))
                    ToolButton(text = "Move to Trash", onClick = { confirmTrash = true }, tint = NexColors.Red)
                }
            }
        }
        busy?.let { OperationOverlay(it) }
    }

    if (confirmCaches) {
        val total = data.caches.sumOf { it.bytes }
        ConfirmDialog(
            title = "Clean junk & cache?",
            message = "${FileRepository.formatSize(total)} of app cache and thumbnail files will be deleted. App data and your own files are not touched.",
            confirmLabel = "Clean now",
            danger = false,
            onDismiss = { confirmCaches = false },
            onConfirm = {
                confirmCaches = false
                busy = "Cleaning cache…"
                scope.launch {
                    val freed = withContext(Dispatchers.IO) { StorageAnalyzer.clearCaches(data.caches) }
                    busy = null
                    notice = if (freed > 0) "Freed ${FileRepository.formatSize(freed)}" else "Nothing could be cleaned"
                    refresh++
                }
            }
        )
    }

    if (confirmTrash) {
        ConfirmDialog(
            title = "Move selected items to Trash?",
            message = "$totalSelected item${if (totalSelected == 1) "" else "s"} will be moved to the Recycle Bin. You can restore them later.",
            confirmLabel = "Move to Trash",
            danger = true,
            onDismiss = { confirmTrash = false },
            onConfirm = {
                confirmTrash = false
                val files = selectedFiles.toList()
                val folders = selectedFolders.toList()
                val trash = TrashManager(context)
                busy = "Moving to Trash…"
                scope.launch {
                    var failed = 0
                    withContext(Dispatchers.IO) {
                        for (p in files) if (trash.moveToTrash(File(p)) != null) failed++
                        for (p in folders) if (trash.moveToTrash(File(p)) != null) failed++
                    }
                    busy = null
                    notice = if (failed > 0) "$failed item${if (failed == 1) "" else "s"} could not be deleted" else "Moved to Trash"
                    refresh++
                }
            }
        )
    }
}

@Composable
private fun ToolSectionLabel(title: String, subtitle: String = "") {
    Column(Modifier.padding(start = 4.dp, end = 4.dp, top = 4.dp)) {
        Text(title, color = NexColors.TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.Bold)
        if (subtitle.isNotBlank()) Text(subtitle, color = NexColors.TextSecondary, fontSize = 12.sp)
    }
}

@Composable
private fun SelectableRow(title: String, subtitle: String, selected: Boolean, onClick: () -> Unit) {
    ToolButton(
        text = (if (selected) "☑ " else "☐ ") + title + if (subtitle.isNotBlank()) "  ·  $subtitle" else "",
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        tint = if (selected) NexColors.Mint else NexColors.TextPrimary
    )
}
