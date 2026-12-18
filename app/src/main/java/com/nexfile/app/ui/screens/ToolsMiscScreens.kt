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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Share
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nexfile.app.data.BackupManager
import com.nexfile.app.data.FileItem
import com.nexfile.app.data.FileRepository
import com.nexfile.app.data.HistoryEntry
import com.nexfile.app.data.SortMode
import com.nexfile.app.data.ToolStore
import com.nexfile.app.data.TrashManager
import com.nexfile.app.ui.FilesViewModel
import com.nexfile.app.ui.components.EmptyState
import com.nexfile.app.ui.components.GlassCard
import com.nexfile.app.ui.components.OperationOverlay
import com.nexfile.app.ui.theme.NexColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

// ============================================================
// Downloads manager
// ============================================================

@Composable
fun DownloadsScreen(vm: FilesViewModel, onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val dir = remember { File(FileRepository.root, "Download") }
    var items by remember { mutableStateOf<List<FileItem>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var selected by remember { mutableStateOf(setOf<String>()) }
    var refresh by remember { mutableIntStateOf(0) }
    var confirmDelete by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf<String?>(null) }
    var notice by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(refresh) {
        loading = true
        items = withContext(Dispatchers.IO) {
            try {
                if (!dir.exists()) dir.mkdirs()
                FileRepository.list(dir, false, SortMode.DATE, false)
            } catch (_: Exception) {
                emptyList()
            }
        }
        loading = false
    }

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            ToolHeader(
                title = "Downloads",
                subtitle = "${items.size} item${if (items.size == 1) "" else "s"} · ${FileRepository.formatSize(items.sumOf { it.size })}",
                onBack = onBack
            )
            if (loading) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text("Loading…", color = NexColors.TextSecondary, fontSize = 13.sp)
                }
            } else if (items.isEmpty()) {
                EmptyState(
                    icon = Icons.Rounded.DeleteOutline,
                    title = "No downloads",
                    subtitle = "Files saved to the Download folder appear here."
                )
            } else {
                LazyColumn(
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 6.dp, bottom = 120.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(items, key = { it.file.absolutePath }) { item ->
                        val path = item.file.absolutePath
                        FileRow(
                            item = item,
                            isSelected = path in selected,
                            compact = true,
                            thumbnails = true,
                            onClick = {
                                val sel = selected
                                when {
                                    sel.isNotEmpty() -> selected = if (path in sel) sel - path else sel + path
                                    else -> vm.openItem(item)
                                }
                            },
                            onLongClick = {
                                selected = if (path in selected) selected - path else selected + path
                            }
                        )
                    }
                }
            }
            notice?.let {
                Text(it, color = NexColors.Mint, fontSize = 12.5.sp, modifier = Modifier.padding(horizontal = 18.dp, vertical = 4.dp))
            }
            selectedItemsBar(
                selected = selected,
                onClear = { selected = emptySet() },
                onShare = {
                    val first = items.firstOrNull { it.file.absolutePath in selected }
                    if (first != null) {
                        FileRepository.shareFile(context, first.file)?.let { msg -> notice = msg }
                    }
                    selected = emptySet()
                },
                onDelete = { confirmDelete = true }
            )
        }
        busy?.let { OperationOverlay(it) }
    }

    if (confirmDelete) {
        ConfirmDialog(
            title = "Move selected downloads to Trash?",
            message = "${selected.size} item${if (selected.size == 1) "" else "s"} will be moved to the Recycle Bin.",
            confirmLabel = "Move to Trash",
            danger = true,
            onDismiss = { confirmDelete = false },
            onConfirm = {
                confirmDelete = false
                val targets = selected.toList()
                val trash = TrashManager(context)
                busy = "Moving to Trash…"
                scope.launch {
                    var failed = 0
                    withContext(Dispatchers.IO) {
                        for (p in targets) if (trash.moveToTrash(File(p)) != null) failed++
                    }
                    busy = null
                    selected = emptySet()
                    notice = if (failed > 0) "$failed item${if (failed == 1) "" else "s"} could not be deleted" else "Moved to Trash"
                    refresh++
                }
            }
        )
    }
}

@Composable
private fun selectedItemsBar(
    selected: Set<String>,
    onClear: () -> Unit,
    onShare: () -> Unit,
    onDelete: () -> Unit
) {
    if (selected.isEmpty()) return
    GlassCard(
        modifier = Modifier.fillMaxWidth().padding(start = 12.dp, end = 12.dp, bottom = 12.dp),
        shape = RoundedCornerShape(24.dp),
        tint = NexColors.Mint,
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp)
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("${selected.size} selected", color = NexColors.TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.weight(1f))
            ToolButton(text = "Share", onClick = onShare, tint = NexColors.Sky, icon = Icons.Rounded.Share)
            Spacer(Modifier.width(6.dp))
            ToolButton(text = "Delete", onClick = onDelete, tint = NexColors.Red, icon = Icons.Rounded.DeleteOutline)
            Spacer(Modifier.width(6.dp))
            ToolButton(text = "Clear", onClick = onClear, tint = NexColors.TextSecondary)
        }
    }
}

// ============================================================
// Operation history
// ============================================================

@Composable
fun HistoryScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val store = remember { ToolStore(context) }
    var history by remember { mutableStateOf<List<HistoryEntry>>(emptyList()) }
    var canUndo by remember { mutableStateOf(false) }
    var refresh by remember { mutableIntStateOf(0) }
    var notice by remember { mutableStateOf<String?>(null) }
    var confirmClear by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf<String?>(null) }
    val fmt = remember { SimpleDateFormat("dd MMM yyyy, HH:mm", Locale.US) }

    LaunchedEffect(refresh) {
        val (h, u) = withContext(Dispatchers.IO) { store.history() to store.canUndoRename }
        history = h
        canUndo = u
    }

    Box(Modifier.fillMaxSize()) {
        ToolScreenFrame(
            title = "Operation history",
            subtitle = "What changed in NexFile, newest first",
            onBack = onBack
        ) {
            if (canUndo) {
                ToolPrimaryButton(
                    text = "Undo last rename",
                    onClick = {
                        if (busy != null) return@ToolPrimaryButton
                        busy = "Undoing…"
                        scope.launch {
                            val undone = withContext(Dispatchers.IO) { store.undoLastRename() }
                            busy = null
                            notice = if (undone > 0) "Reverted $undone rename${if (undone == 1) "" else "s"}" else "Could not undo the last rename"
                            refresh++
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                )
            }
            if (history.isEmpty()) {
                ToolNote("No operations recorded yet. Renames, favorites, vault actions and backups show up here.")
            } else {
                ToolCard {
                    history.forEachIndexed { index, entry ->
                        Column(Modifier.padding(vertical = 7.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(entry.action, color = NexColors.TextPrimary, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                                Text(fmt.format(Date(entry.time)), color = NexColors.TextSecondary, fontSize = 11.sp)
                            }
                            if (entry.detail.isNotBlank()) {
                                Text(entry.detail, color = NexColors.TextSecondary, fontSize = 12.sp, lineHeight = 17.sp)
                            }
                        }
                        if (index != history.lastIndex) {
                            Box(Modifier.fillMaxWidth().height(1.dp).padding(vertical = 2.dp))
                        }
                    }
                }
                ToolButton(
                    text = "Clear history",
                    onClick = { confirmClear = true },
                    modifier = Modifier.fillMaxWidth(),
                    tint = NexColors.Red
                )
            }
            notice?.let { ToolNote(it, NexColors.Mint) }
        }
        busy?.let { OperationOverlay(it) }
    }

    if (confirmClear) {
        ConfirmDialog(
            title = "Clear operation history?",
            message = "The history list will be emptied. Your files are not touched.",
            confirmLabel = "Clear",
            danger = false,
            onDismiss = { confirmClear = false },
            onConfirm = {
                confirmClear = false
                scope.launch {
                    withContext(Dispatchers.IO) { store.clearHistory() }
                    refresh++
                }
            }
        )
    }
}

// ============================================================
// Backup & restore
// ============================================================

@Composable
fun BackupRestoreScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var picking by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf<String?>(null) }
    var notice by remember { mutableStateOf<String?>(null) }
    var noticeOk by remember { mutableStateOf(true) }

    if (picking) {
        ToolFilePicker(
            title = "Restore backup",
            subtitle = "Choose a NexFile backup JSON file",
            accept = { it.name.endsWith(".json", ignoreCase = true) },
            onBack = { picking = false },
            onPick = { list ->
                picking = false
                val file = list.firstOrNull() ?: return@ToolFilePicker
                busy = "Restoring…"
                scope.launch {
                    val error = withContext(Dispatchers.IO) { BackupManager.restore(context, file) }
                    busy = null
                    noticeOk = error == null
                    notice = error ?: "Backup restored from ${file.name}. Restart the app to see every change."
                }
            }
        )
        return
    }

    Box(Modifier.fillMaxSize()) {
        ToolScreenFrame(
            title = "Backup & restore",
            subtitle = "Settings, favorites, tags, folder colors and playlists",
            onBack = onBack
        ) {
            ToolCard {
                ToolTitle("Create a backup", "Saves a JSON file with a SHA-256 checksum to Download/NexFile_Backup")
                ToolPrimaryButton(
                    text = "Create backup now",
                    onClick = {
                        if (busy != null) return@ToolPrimaryButton
                        busy = "Creating backup…"
                        scope.launch {
                            val (file, error) = withContext(Dispatchers.IO) { BackupManager.backup(context) }
                            busy = null
                            noticeOk = error == null
                            notice = if (file != null) "Backup saved: ${file.absolutePath}" else error ?: "Backup failed"
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                )
            }
            ToolCard {
                ToolTitle("Restore a backup", "The checksum is checked before anything is changed")
                ToolButton(
                    text = "Choose backup file",
                    onClick = { picking = true },
                    modifier = Modifier.fillMaxWidth(),
                    tint = NexColors.Sky,
                    icon = Icons.Rounded.Restore
                )
            }
            notice?.let { ToolNote(it, if (noticeOk) NexColors.Mint else NexColors.Amber) }
            ToolNote("A backup never includes your files or vault keys. Only app settings and lists are saved.", NexColors.TextSecondary)
        }
        busy?.let { OperationOverlay(it) }
    }
}
