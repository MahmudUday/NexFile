package com.nexfile.app.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.RestoreFromTrash
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nexfile.app.data.FileRepository
import com.nexfile.app.data.TrashEntry
import com.nexfile.app.data.TrashManager
import com.nexfile.app.ui.components.EmptyState
import com.nexfile.app.ui.components.TypeIcon
import com.nexfile.app.ui.theme.NexColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

@Composable
fun TrashTab() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val trash = remember { TrashManager(context) }
    var entries by remember { mutableStateOf<List<TrashEntry>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var notice by remember { mutableStateOf<String?>(null) }
    var confirmEmpty by remember { mutableStateOf(false) }
    var pendingDelete by remember { mutableStateOf<TrashEntry?>(null) }

    fun refresh() {
        scope.launch {
            entries = withContext(Dispatchers.IO) { trash.list() }
            loading = false
        }
    }

    LaunchedEffect(Unit) { refresh() }

    val totalSize = remember(entries) { entries.sumOf { it.size } }

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            ScreenHeader(
                title = "Recycle Bin",
                subtitle = if (entries.isEmpty()) "Deleted files are kept here so you can restore them"
                else "${entries.size} item${if (entries.size == 1) "" else "s"} · ${FileRepository.formatSize(totalSize)}",
                action = {
                    if (entries.isNotEmpty()) {
                        TextButton(onClick = { confirmEmpty = true }) {
                            Text("Empty", color = NexColors.Red, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            )
            when {
                loading -> LoadingBox("Loading Recycle Bin…")
                entries.isEmpty() -> EmptyState(
                    icon = Icons.Rounded.DeleteOutline,
                    title = "Recycle Bin is empty",
                    subtitle = "Files and folders you delete will come here. You can restore them until you empty the bin."
                )
                else -> LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 28.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(entries, key = { it.id }) { entry ->
                        TrashRow(
                            entry = entry,
                            onRestore = {
                                scope.launch {
                                    val error = withContext(Dispatchers.IO) { trash.restore(entry.id) }
                                    notice = error ?: "Restored ${entry.name}"
                                    refresh()
                                }
                            },
                            onDelete = { pendingDelete = entry }
                        )
                    }
                }
            }
        }
        TransientNotice(
            message = notice,
            onExpire = { notice = null },
            modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 18.dp)
        )
    }

    if (confirmEmpty) {
        AlertDialog(
            onDismissRequest = { confirmEmpty = false },
            containerColor = NexColors.Surface,
            shape = RoundedCornerShape(24.dp),
            title = { Text("Empty Recycle Bin?", color = NexColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 18.sp) },
            text = {
                Text(
                    "All ${entries.size} item${if (entries.size == 1) "" else "s"} will be permanently deleted. This cannot be undone.",
                    color = NexColors.TextSecondary,
                    fontSize = 14.sp,
                    lineHeight = 20.sp
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    confirmEmpty = false
                    scope.launch {
                        withContext(Dispatchers.IO) { trash.empty() }
                        notice = "Recycle Bin emptied"
                        refresh()
                    }
                }) {
                    Text("Delete all", color = NexColors.Red, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmEmpty = false }) {
                    Text("Cancel", color = NexColors.TextSecondary)
                }
            }
        )
    }

    pendingDelete?.let { entry ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            containerColor = NexColors.Surface,
            shape = RoundedCornerShape(24.dp),
            title = { Text("Delete forever?", color = NexColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 18.sp) },
            text = {
                Text(
                    "\"${entry.name}\" will be permanently deleted. This cannot be undone.",
                    color = NexColors.TextSecondary,
                    fontSize = 14.sp,
                    lineHeight = 20.sp
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    pendingDelete = null
                    scope.launch {
                        withContext(Dispatchers.IO) { trash.deleteForever(entry.id) }
                        notice = "${entry.name} deleted"
                        refresh()
                    }
                }) {
                    Text("Delete forever", color = NexColors.Red, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) {
                    Text("Cancel", color = NexColors.TextSecondary)
                }
            }
        )
    }
}

@Composable
private fun TrashRow(entry: TrashEntry, onRestore: () -> Unit, onDelete: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = NexColors.Surface.copy(alpha = 0.9f),
        border = BorderStroke(1.dp, NexColors.Outline.copy(alpha = 0.55f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            Modifier.padding(start = 12.dp, end = 2.dp, top = 10.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            TypeIcon(entry.name, entry.isDirectory)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    entry.name,
                    color = NexColors.TextPrimary,
                    fontSize = 14.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(2.dp))
                val parent = File(entry.originalPath).parentFile
                val origin = when {
                    parent == null -> "Internal storage"
                    parent.absolutePath == FileRepository.root.absolutePath -> "Internal storage"
                    else -> parent.name
                }
                Text(
                    "From $origin · ${FileRepository.formatSize(entry.size)} · ${FileRepository.formatDate(entry.deletedAt)}",
                    color = NexColors.TextSecondary,
                    fontSize = 11.5.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            IconButton(onClick = onRestore) {
                Icon(Icons.Rounded.RestoreFromTrash, contentDescription = "Restore", tint = NexColors.Mint)
            }
            IconButton(onClick = onDelete) {
                Icon(Icons.Rounded.DeleteForever, contentDescription = "Delete forever", tint = NexColors.Red)
            }
        }
    }
}
