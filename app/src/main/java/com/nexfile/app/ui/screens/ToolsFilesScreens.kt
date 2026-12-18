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
import androidx.compose.material.icons.rounded.Restore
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
import com.nexfile.app.data.DuplicateGroup
import com.nexfile.app.data.FileItem
import com.nexfile.app.data.FileRepository
import com.nexfile.app.data.FileTools
import com.nexfile.app.data.FolderCompareResult
import com.nexfile.app.data.ToolStore
import com.nexfile.app.data.TrashManager
import com.nexfile.app.data.toItem
import com.nexfile.app.ui.components.ChoiceChip
import com.nexfile.app.ui.components.EmptyState
import com.nexfile.app.ui.components.GlassCard
import com.nexfile.app.ui.components.NexTextField
import com.nexfile.app.ui.components.OperationOverlay
import com.nexfile.app.ui.theme.NexColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

// ============================================================
// Batch rename
// ============================================================

@Composable
fun BatchRenameScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val store = remember { ToolStore(context) }
    var picking by remember { mutableStateOf(true) }
    var files by remember { mutableStateOf<List<File>>(emptyList()) }
    var prefix by remember { mutableStateOf("") }
    var suffix by remember { mutableStateOf("") }
    var find by remember { mutableStateOf("") }
    var replace by remember { mutableStateOf("") }
    var numbered by remember { mutableStateOf(true) }
    var startText by remember { mutableStateOf("1") }
    var padding by remember { mutableStateOf(2) }
    var keepExtension by remember { mutableStateOf(true) }
    var busy by remember { mutableStateOf<String?>(null) }
    var notice by remember { mutableStateOf<String?>(null) }
    var refresh by remember { mutableIntStateOf(0) }

    if (picking) {
        ToolFilePicker(
            title = "Batch rename",
            subtitle = "Pick the files you want to rename",
            multi = true,
            onBack = onBack,
            onPick = {
                files = it
                picking = false
            }
        )
        return
    }

    val startNumber = startText.toIntOrNull() ?: 0
    val plans = remember(files, prefix, suffix, find, replace, numbered, startNumber, padding, keepExtension, refresh) {
        FileTools.planBatchRename(
            files = files,
            prefix = prefix,
            suffix = suffix,
            find = find,
            replace = replace,
            startNumber = if (numbered) startNumber.coerceAtLeast(1) else 0,
            padding = padding,
            keepExtension = keepExtension
        )
    }
    val changed = remember(plans) { plans.filter { it.source.absolutePath != it.target.absolutePath } }

    Box(Modifier.fillMaxSize()) {
        ToolScreenFrame(
            title = "Batch rename",
            subtitle = "${files.size} file${if (files.size == 1) "" else "s"} selected",
            onBack = onBack,
            trailing = {
                ToolButton(text = "Change", onClick = { picking = true }, tint = NexColors.Sky)
            }
        ) {
            ToolCard {
                ToolTitle("Pattern", "Add a name prefix, suffix or find and replace text")
                NexTextField(value = prefix, onValueChange = { prefix = it }, placeholder = "Prefix (e.g. Trip_)")
                NexTextField(value = suffix, onValueChange = { suffix = it }, placeholder = "Suffix (e.g. _final)")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    NexTextField(value = find, onValueChange = { find = it }, placeholder = "Find", modifier = Modifier.weight(1f))
                    NexTextField(value = replace, onValueChange = { replace = it }, placeholder = "Replace with", modifier = Modifier.weight(1f))
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    ChoiceChip("Numbering", numbered) { numbered = !numbered }
                    Spacer(Modifier.width(8.dp))
                    ChoiceChip("Keep extension", keepExtension) { keepExtension = !keepExtension }
                }
                if (numbered) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        NexTextField(
                            value = startText,
                            onValueChange = { v -> startText = v.filter { it.isDigit() }.take(5) },
                            placeholder = "Start at",
                            modifier = Modifier.width(110.dp)
                        )
                        Text("Padding", color = NexColors.TextSecondary, fontSize = 12.sp)
                        (1..4).forEach { p ->
                            ChoiceChip("${p}d", padding == p) { padding = p }
                        }
                    }
                }
            }
            ToolCard {
                ToolTitle("Preview", "${plans.size} result${if (plans.size == 1) "" else "s"} · ${changed.size} will change")
                if (files.isEmpty()) {
                    ToolNote("No files selected.")
                } else {
                    files.forEachIndexed { index, src ->
                        val target = plans.getOrNull(index)?.target ?: src
                        val isChanged = target.name != src.name
                        Column(Modifier.padding(vertical = 3.dp)) {
                            Text(src.name, color = NexColors.TextSecondary, fontSize = 12.sp, maxLines = 1)
                            Text(
                                "→ ${target.name}" + if (!isChanged) "  (unchanged)" else "",
                                color = if (isChanged) NexColors.Mint else NexColors.TextSecondary,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
            ToolPrimaryButton(
                text = if (changed.isEmpty()) "Nothing to rename" else "Rename ${changed.size} file${if (changed.size == 1) "" else "s"}",
                onClick = {
                    if (changed.isEmpty() || busy != null) return@ToolPrimaryButton
                    busy = "Renaming…"
                    notice = null
                    scope.launch {
                        val (done, failed) = withContext(Dispatchers.IO) {
                            FileTools.applyRenamePlans(plans, store)
                        }
                        busy = null
                        notice = buildString {
                            append("Renamed $done file${if (done == 1) "" else "s"}")
                            if (failed > 0) append(" · $failed failed")
                        }
                        if (done > 0) {
                            // Point the list at the new names and clear the pattern so nothing
                            // is renamed twice by accident.
                            files = files.map { f ->
                                val plan = plans.firstOrNull { it.source.absolutePath == f.absolutePath }
                                if (plan != null && plan.target.exists()) plan.target else f
                            }
                            prefix = ""
                            suffix = ""
                            find = ""
                            replace = ""
                            numbered = false
                        }
                        refresh++
                    }
                },
                modifier = Modifier.fillMaxWidth(),
                enabled = changed.isNotEmpty() && busy == null
            )
            if (store.canUndoRename) {
                ToolButton(
                    text = "Undo last rename",
                    onClick = {
                        if (busy != null) return@ToolButton
                        busy = "Undoing…"
                        scope.launch {
                            val undone = withContext(Dispatchers.IO) { store.undoLastRename() }
                            busy = null
                            notice = if (undone > 0) "Reverted $undone rename${if (undone == 1) "" else "s"}" else "Nothing could be undone"
                            refresh++
                            files = files.map { f ->
                                val back = plans.firstOrNull { it.target.absolutePath == f.absolutePath }?.source
                                if (back != null && back.exists()) back else f
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    enabled = busy == null,
                    tint = NexColors.Sky
                )
            }
            notice?.let { ToolNote(it, NexColors.Mint) }
        }
        busy?.let { OperationOverlay(it) }
    }
}

// ============================================================
// Duplicate finder (SHA-256)
// ============================================================

@Composable
fun DuplicateFinderScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var picking by remember { mutableStateOf(true) }
    var root by remember { mutableStateOf<File?>(null) }
    var imagesOnly by remember { mutableStateOf(false) }
    var scanning by remember { mutableStateOf(false) }
    var progress by remember { mutableStateOf("") }
    var groups by remember { mutableStateOf<List<DuplicateGroup>>(emptyList()) }
    var selected by remember { mutableStateOf(setOf<String>()) }
    var busy by remember { mutableStateOf<String?>(null) }
    var confirmDelete by remember { mutableStateOf(false) }
    var notice by remember { mutableStateOf<String?>(null) }

    if (picking) {
        ToolFilePicker(
            title = "Duplicate finder",
            subtitle = "Pick the folder to scan",
            foldersOnly = true,
            onBack = onBack,
            onPick = {
                root = it.firstOrNull()
                picking = false
            }
        )
        return
    }

    val scanRoot = root
    LaunchedEffect(scanRoot, imagesOnly) {
        if (scanRoot == null) return@LaunchedEffect
        scanning = true
        progress = "Starting scan…"
        selected = emptySet()
        notice = null
        groups = withContext(Dispatchers.IO) {
            FileTools.findDuplicates(
                root = scanRoot,
                imagesOnly = imagesOnly,
                onProgress = { p -> progress = p },
                cancelled = { !isActive }
            )
        }
        scanning = false
    }

    fun selectAllDuplicates(): Set<String> {
        val result = HashSet<String>()
        for (g in groups) g.files.drop(1).forEach { result.add(it.absolutePath) }
        return result
    }

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            ToolHeader(
                title = "Duplicate finder",
                subtitle = "${scanRoot?.name ?: ""} · SHA-256 exact match",
                onBack = onBack,
                trailing = { ToolButton(text = "Folder", onClick = { picking = true }, tint = NexColors.Sky) }
            )
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ChoiceChip("All files", !imagesOnly) { imagesOnly = false }
                ChoiceChip("Photos only", imagesOnly) { imagesOnly = true }
                Spacer(Modifier.weight(1f))
                if (groups.isNotEmpty() && !scanning) {
                    ToolButton(text = "Select dupes", onClick = { selected = selectAllDuplicates() }, tint = NexColors.Amber)
                }
            }
            if (scanning) {
                Column(
                    Modifier.fillMaxSize().padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Text("Scanning for duplicates…", color = NexColors.TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(8.dp))
                    Text(progress, color = NexColors.TextSecondary, fontSize = 12.sp)
                }
            } else if (groups.isEmpty()) {
                EmptyState(
                    icon = Icons.Rounded.Restore,
                    title = "No duplicates found",
                    subtitle = "No two files in this folder have the same size and SHA-256 hash."
                )
            } else {
                val wasted = groups.sumOf { it.wasted }
                LazyColumn(
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 6.dp, bottom = 120.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    item {
                        GlassCard(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(22.dp),
                            tint = NexColors.Amber,
                            contentPadding = PaddingValues(14.dp)
                        ) {
                            Column {
                                Text(
                                    "${groups.size} duplicate group${if (groups.size == 1) "" else "s"}",
                                    color = NexColors.TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.Bold
                                )
                                Text(
                                    "${FileRepository.formatSize(wasted)} can be freed · the first file of each group is kept by default",
                                    color = NexColors.TextSecondary, fontSize = 12.sp
                                )
                            }
                        }
                    }
                    items(groups, key = { it.hash }) { group ->
                        ToolCard(tint = NexColors.Amber.copy(alpha = 0.35f)) {
                            ToolTitle(
                                "${group.files.size} identical copies · ${FileRepository.formatSize(group.size)} each",
                                "Wasted space: ${FileRepository.formatSize(group.wasted)} · SHA-256 ${group.hash.take(12)}…"
                            )
                            group.files.forEachIndexed { index, file ->
                                val path = file.absolutePath
                                val isSelected = path in selected
                                FileRow(
                                    item = file.toItemSafe(),
                                    isSelected = isSelected,
                                    showParentPath = true,
                                    compact = true,
                                    subtitleOverride = if (index == 0) "Keep · ${file.parentFile?.name ?: ""}" else "Duplicate · ${file.parentFile?.name ?: ""}",
                                    onClick = {
                                        selected = if (isSelected) selected - path else selected + path
                                    }
                                )
                            }
                        }
                    }
                }
            }
            notice?.let {
                Text(it, color = NexColors.Mint, fontSize = 12.5.sp, modifier = Modifier.padding(horizontal = 18.dp, vertical = 4.dp))
            }
        }
        if (selected.isNotEmpty() && !scanning) {
            Box(Modifier.align(Alignment.BottomCenter).padding(start = 14.dp, end = 14.dp, bottom = 14.dp)) {
                ToolPrimaryButton(
                    text = "Move ${selected.size} duplicate${if (selected.size == 1) "" else "s"} to Trash",
                    onClick = { confirmDelete = true },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
        busy?.let { OperationOverlay(it) }
    }

    if (confirmDelete) {
        ConfirmDialog(
            title = "Move duplicates to Trash?",
            message = "${selected.size} duplicate file${if (selected.size == 1) "" else "s"} will be moved to the Recycle Bin. You can restore them later.",
            confirmLabel = "Move to Trash",
            danger = true,
            onDismiss = { confirmDelete = false },
            onConfirm = {
                confirmDelete = false
                val toDelete = selected.toList()
                val trash = TrashManager(context)
                busy = "Moving to Trash…"
                scope.launch {
                    var failed = 0
                    withContext(Dispatchers.IO) {
                        for (p in toDelete) {
                            if (trash.moveToTrash(File(p)) != null) failed++
                        }
                    }
                    selected = emptySet()
                    busy = null
                    val deleted = toDelete.toSet()
                    groups = groups
                        .map { g -> g.copy(files = g.files.filter { it.absolutePath !in deleted }) }
                        .filter { it.files.size > 1 }
                    notice = if (failed > 0) "$failed item${if (failed == 1) "" else "s"} could not be deleted" else "Moved to Trash"
                }
            }
        )
    }
}

private fun File.toItemSafe(): FileItem = try {
    toItem()
} catch (_: Exception) {
    FileItem(this, name, isDirectory, if (isDirectory) 0L else length(), lastModified(), 0)
}

// ============================================================
// Folder compare
// ============================================================

@Composable
fun FolderCompareScreen(onBack: () -> Unit) {
    var pickIndex by remember { mutableStateOf(0) }
    var folderA by remember { mutableStateOf<File?>(null) }
    var folderB by remember { mutableStateOf<File?>(null) }
    var result by remember { mutableStateOf<FolderCompareResult?>(null) }
    var comparing by remember { mutableStateOf(false) }

    LaunchedEffect(folderA, folderB) {
        val a = folderA
        val b = folderB
        if (a == null || b == null) {
            result = null
            return@LaunchedEffect
        }
        comparing = true
        result = withContext(Dispatchers.IO) { FileTools.compareFolders(a, b) { !isActive } }
        comparing = false
    }

    if (pickIndex != 0) {
        ToolFilePicker(
            title = if (pickIndex == 1) "Choose folder A" else "Choose folder B",
            subtitle = "Only the top level of each folder is compared",
            foldersOnly = true,
            onBack = { pickIndex = 0 },
            onPick = {
                if (pickIndex == 1) folderA = it.firstOrNull() else folderB = it.firstOrNull()
                pickIndex = 0
            }
        )
        return
    }

    val labelA = folderA?.let { f ->
        f.absolutePath.removePrefix(FileRepository.root.absolutePath).ifEmpty { "/" }
    } ?: "Choose…"
    val labelB = folderB?.let { f ->
        f.absolutePath.removePrefix(FileRepository.root.absolutePath).ifEmpty { "/" }
    } ?: "Choose…"

    ToolScreenFrame(
        title = "Folder compare",
        subtitle = "Compare two folders side by side",
        onBack = onBack
    ) {
        ToolCard {
            ToolTitle("Folders")
            ToolButton(
                text = "Folder A: $labelA",
                onClick = { pickIndex = 1 },
                modifier = Modifier.fillMaxWidth(),
                tint = NexColors.Mint
            )
            ToolButton(
                text = "Folder B: $labelB",
                onClick = { pickIndex = 2 },
                modifier = Modifier.fillMaxWidth(),
                tint = NexColors.Sky
            )
        }
        if (comparing) {
            ToolNote("Comparing…")
        }
        val res = result
        if (res != null) {
            ToolCard(tint = NexColors.Mint.copy(alpha = 0.35f)) {
                ToolTitle(
                    "Result",
                    "${res.sameCount} identical · ${res.changed.size} changed · ${res.onlyA.size} only in A · ${res.onlyB.size} only in B"
                )
            }
            CompareList("Only in A (${res.onlyA.size})", res.onlyA, NexColors.Mint)
            CompareList("Only in B (${res.onlyB.size})", res.onlyB, NexColors.Sky)
            CompareList("Changed (${res.changed.size})", res.changed, NexColors.Amber)
            if (res.onlyA.isEmpty() && res.onlyB.isEmpty() && res.changed.isEmpty()) {
                ToolNote("Both folders have exactly the same contents.", NexColors.Mint)
            }
        }
    }
}

@Composable
private fun CompareList(title: String, entries: List<String>, tint: androidx.compose.ui.graphics.Color) {
    if (entries.isEmpty()) return
    ToolCard {
        ToolTitle(title)
        entries.take(150).forEach { entry ->
            Text("• $entry", color = NexColors.TextPrimary, fontSize = 13.sp, lineHeight = 18.sp)
        }
        if (entries.size > 150) {
            ToolNote("+ ${entries.size - 150} more")
        }
    }
}
