package com.nexfile.app.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nexfile.app.data.CacheGroup
import com.nexfile.app.data.CategoryUsage
import com.nexfile.app.data.FileItem
import com.nexfile.app.data.FileRepository
import com.nexfile.app.data.FolderUsage
import com.nexfile.app.data.StorageAnalyzer
import com.nexfile.app.data.StorageReport
import com.nexfile.app.data.StorageSummary
import com.nexfile.app.data.TrashManager
import com.nexfile.app.ui.FilesViewModel
import com.nexfile.app.ui.components.Glass
import com.nexfile.app.ui.components.GlassCard
import com.nexfile.app.ui.components.GlassPill
import com.nexfile.app.ui.components.GradientProgress
import com.nexfile.app.ui.components.NexButton
import com.nexfile.app.ui.components.OperationOverlay
import com.nexfile.app.ui.components.TypeIcon
import com.nexfile.app.ui.components.colorForCategory
import com.nexfile.app.ui.components.iconForCategory
import com.nexfile.app.ui.theme.NexColors
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.concurrent.atomic.AtomicInteger

@Composable
fun AnalyzerTab(vm: FilesViewModel) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val counter = remember { AtomicInteger(0) }
    var report by remember { mutableStateOf<StorageReport?>(null) }
    var scanning by remember { mutableStateOf(false) }
    var scannedCount by remember { mutableIntStateOf(0) }
    var error by remember { mutableStateOf<String?>(null) }
    var scanJob by remember { mutableStateOf<Job?>(null) }
    var caches by remember { mutableStateOf<List<CacheGroup>>(emptyList()) }
    var cacheLoading by remember { mutableStateOf(true) }
    var selected by remember { mutableStateOf(setOf<String>()) }
    var confirmClean by remember { mutableStateOf(false) }
    var pendingDelete by remember { mutableStateOf<List<File>>(emptyList()) }
    var notice by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf<String?>(null) }
    val summary = remember(report, scanning) { StorageAnalyzer.summary() }
    val cacheTotal = remember(caches) { caches.sumOf { it.bytes } }

    fun loadCaches() {
        scope.launch {
            cacheLoading = true
            val list = withContext(Dispatchers.IO) { StorageAnalyzer.scanCaches(FileRepository.root) { false } }
            caches = list
            cacheLoading = false
        }
    }

    fun startScan() {
        scanJob?.cancel()
        scanning = true
        error = null
        counter.set(0)
        scanJob = scope.launch {
            try {
                val result = withContext(Dispatchers.IO) {
                    StorageAnalyzer.scan(
                        root = FileRepository.root,
                        onProgress = { count -> counter.set(count) },
                        cancelled = { !isActive }
                    )
                }
                report = result
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                error = e.message ?: "Scan failed"
            } finally {
                scanning = false
            }
        }
    }

    fun toggle(item: FileItem) {
        val path = item.file.absolutePath
        selected = if (path in selected) selected - path else selected + path
    }

    fun moveToTrash(files: List<File>) {
        if (files.isEmpty() || busy != null) return
        busy = "Moving to Recycle Bin…"
        scope.launch {
            val trash = TrashManager(context)
            var failed = 0
            withContext(Dispatchers.IO) {
                for (f in files) {
                    if (trash.moveToTrash(f) != null) failed++
                }
            }
            selected = emptySet()
            busy = null
            notice = if (failed > 0) {
                "$failed item${if (failed == 1) "" else "s"} could not be deleted"
            } else {
                "${files.size} item${if (files.size == 1) "" else "s"} moved to Recycle Bin"
            }
            startScan()
            loadCaches()
        }
    }

    fun cleanCaches() {
        if (caches.isEmpty() || busy != null) return
        busy = "Cleaning cache…"
        scope.launch {
            val (freed, remaining) = withContext(Dispatchers.IO) {
                val f = StorageAnalyzer.clearCaches(caches)
                val rest = StorageAnalyzer.scanCaches(FileRepository.root) { false }
                f to rest
            }
            caches = remaining
            busy = null
            notice = if (freed > 0) "Freed ${FileRepository.formatSize(freed)}" else "Nothing could be cleaned"
        }
    }

    LaunchedEffect(Unit) {
        startScan()
        loadCaches()
    }

    LaunchedEffect(Unit) {
        while (true) {
            scannedCount = counter.get()
            delay(150)
        }
    }

    val selectedItems = remember(report, selected) {
        report?.topFiles?.filter { it.file.absolutePath in selected } ?: emptyList()
    }
    val bigFiles = remember(report) { report?.topFiles?.take(40) ?: emptyList() }

    Box(Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 0.dp, bottom = 140.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                ScreenHeader(
                    title = "Analyzer",
                    subtitle = "Clean junk, find big files and see what uses your storage",
                    action = {
                        IconButton(onClick = { startScan(); loadCaches() }, enabled = !scanning) {
                            Icon(
                                Icons.Rounded.Refresh,
                                contentDescription = "Rescan",
                                tint = if (scanning) NexColors.TextSecondary.copy(alpha = 0.4f) else NexColors.TextSecondary
                            )
                        }
                    }
                )
            }
            item { OverviewCard(summary) }

            if (scanning) {
                item { ScanProgressCard(scannedCount) }
            } else if (error != null) {
                item { InfoCard("Scan failed", error ?: "") }
            }

            // ---- Junk & cache cleaner ----
            item {
                SectionTitle(
                    "Junk & cache",
                    when {
                        cacheLoading -> "Looking for cache files…"
                        caches.isEmpty() -> "Clean · no cache junk found"
                        else -> "${caches.size} cache folder${if (caches.size == 1) "" else "s"} · ${FileRepository.formatSize(cacheTotal)} can be freed"
                    }
                )
            }
            if (cacheLoading) {
                item { SmallBusyCard("Scanning app caches…") }
            } else if (caches.isNotEmpty()) {
                item {
                    CardBox {
                        caches.take(8).forEachIndexed { index, group ->
                            CacheRow(group = group, isLast = index == caches.take(8).lastIndex)
                        }
                        if (caches.size > 8) {
                            Text(
                                "+ ${caches.size - 8} more small cache folders",
                                color = NexColors.TextSecondary,
                                fontSize = 11.5.sp,
                                modifier = Modifier.padding(bottom = 6.dp)
                            )
                        }
                        Spacer(Modifier.height(4.dp))
                        NexButton(
                            text = "Clean all · free ${FileRepository.formatSize(cacheTotal)}",
                            onClick = { confirmClean = true },
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(Modifier.height(8.dp))
                    }
                }
            }

            val rep = report
            if (rep != null && !scanning) {
                item {
                    SectionTitle(
                        "By file type",
                        "${rep.totalFiles} files scanned · ${FileRepository.formatSize(rep.totalBytes)}"
                    )
                }
                if (rep.categories.isEmpty()) {
                    item { InfoCard("Nothing to show", "No files were found during the scan.") }
                } else {
                    item {
                        CardBox {
                            rep.categories.forEachIndexed { index, cat ->
                                CategoryRow(
                                    cat = cat,
                                    totalBytes = rep.totalBytes,
                                    isLast = index == rep.categories.lastIndex
                                )
                            }
                        }
                    }
                }

                if (rep.topFolders.isNotEmpty()) {
                    item { SectionTitle("Largest folders", "Top-level folders by size") }
                    item {
                        CardBox {
                            rep.topFolders.forEachIndexed { index, folder ->
                                FolderRow(
                                    usage = folder,
                                    maxBytes = rep.topFolders.first().totalBytes,
                                    isLast = index == rep.topFolders.lastIndex
                                )
                            }
                        }
                    }
                }

                if (bigFiles.isNotEmpty()) {
                    item {
                        SectionTitle(
                            "Largest files",
                            if (selected.isEmpty()) "Tap a file to select it for deleting" else "${selected.size} selected"
                        )
                    }
                    items(bigFiles, key = { it.file.absolutePath }) { item ->
                        FileRow(
                            item = item,
                            isSelected = item.file.absolutePath in selected,
                            showParentPath = true,
                            onClick = { toggle(item) },
                            onLongClick = { toggle(item) }
                        )
                    }
                }
                item {
                    Text(
                        "Android system folders are skipped in the scan. Deleted items go to the Recycle Bin.",
                        color = NexColors.TextSecondary.copy(alpha = 0.8f),
                        fontSize = 11.5.sp,
                        modifier = Modifier.padding(horizontal = 6.dp)
                    )
                }
            }
        }

        // Selection action bar
        AnimatedVisibility(
            visible = selected.isNotEmpty(),
            enter = fadeIn() + slideInVertically { it / 2 },
            exit = fadeOut() + slideOutVertically { it / 2 },
            modifier = Modifier.align(Alignment.BottomCenter).padding(horizontal = 12.dp, vertical = 10.dp)
        ) {
            GlassCard(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(26.dp),
                tint = NexColors.Mint,
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp)
            ) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "${selected.size} selected",
                        color = NexColors.TextPrimary,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.weight(1f))
                    if (selectedItems.size == 1) {
                        TextButton(onClick = { vm.openItem(selectedItems.first()) }) {
                            Text("Open", color = NexColors.Mint, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        }
                    }
                    TextButton(onClick = { pendingDelete = selectedItems.map { it.file } }) {
                        Text("Delete", color = NexColors.Red, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    }
                    TextButton(onClick = { selected = emptySet() }) {
                        Text("Clear", color = NexColors.TextSecondary, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                    }
                }
            }
        }

        TransientNotice(
            message = notice,
            onExpire = { notice = null },
            modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 74.dp)
        )

        busy?.let { OperationOverlay(it) }
    }

    if (confirmClean) {
        ConfirmDialog(
            title = "Clean junk & cache?",
            message = "${FileRepository.formatSize(cacheTotal)} of app cache and thumbnail files will be deleted. App data and your own files are not touched.",
            confirmLabel = "Clean now",
            danger = false,
            onDismiss = { confirmClean = false },
            onConfirm = {
                confirmClean = false
                cleanCaches()
            }
        )
    }

    if (pendingDelete.isNotEmpty()) {
        ConfirmDialog(
            title = "Move to Recycle Bin?",
            message = "${pendingDelete.size} file${if (pendingDelete.size == 1) "" else "s"} (${FileRepository.formatSize(pendingDelete.sumOf { it.length() })}) will be moved to the Recycle Bin. You can restore them later.",
            confirmLabel = "Move to Trash",
            danger = true,
            onDismiss = { pendingDelete = emptyList() },
            onConfirm = {
                val files = pendingDelete
                pendingDelete = emptyList()
                moveToTrash(files)
            }
        )
    }
}

@Composable
private fun CardBox(content: @Composable ColumnScope.() -> Unit) {
    GlassCard(
        shape = RoundedCornerShape(24.dp),
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp)
    ) {
        Column(content = content)
    }
}

@Composable
private fun SectionTitle(title: String, subtitle: String) {
    Column(Modifier.padding(horizontal = 4.dp, vertical = 2.dp)) {
        Text(title, color = NexColors.TextPrimary, fontSize = 16.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(2.dp))
        Text(subtitle, color = NexColors.TextSecondary, fontSize = 12.sp)
    }
}

@Composable
private fun OverviewCard(summary: StorageSummary) {
    GlassCard(
        shape = RoundedCornerShape(26.dp),
        tint = NexColors.Indigo,
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(16.dp)
    ) {
        Column(Modifier.fillMaxWidth()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Used space", color = NexColors.TextSecondary, fontSize = 12.sp)
                    Spacer(Modifier.height(2.dp))
                    Text(
                        FileRepository.formatSize(summary.used),
                        style = TextStyle(fontSize = 28.sp, fontWeight = FontWeight.ExtraBold, brush = NexColors.textGradient)
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text("Free", color = NexColors.TextSecondary, fontSize = 12.sp)
                    Text(FileRepository.formatSize(summary.free), color = NexColors.TextPrimary, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    Text("of ${FileRepository.formatSize(summary.total)}", color = NexColors.TextSecondary, fontSize = 11.5.sp)
                }
            }
            Spacer(Modifier.height(12.dp))
            GradientProgress(fraction = summary.usedFraction)
        }
    }
}

@Composable
private fun ScanProgressCard(scannedCount: Int) {
    GlassCard(
        shape = RoundedCornerShape(22.dp),
        tint = NexColors.Sky,
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(16.dp)
    ) {
        Column(Modifier.fillMaxWidth()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                CircularProgressIndicator(color = NexColors.Mint, strokeWidth = 2.5.dp, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(10.dp))
                Column {
                    Text("Scanning your storage…", color = NexColors.TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                    Text("$scannedCount files checked", color = NexColors.TextSecondary, fontSize = 12.sp)
                }
            }
            Spacer(Modifier.height(12.dp))
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(50))
                    .background(Color.White.copy(alpha = 0.10f))
            ) {
                Box(
                    Modifier
                        .fillMaxHeight()
                        .fillMaxWidth(0.4f)
                        .clip(RoundedCornerShape(50))
                        .background(NexColors.iridescent)
                )
            }
        }
    }
}

@Composable
private fun SmallBusyCard(label: String) {
    GlassCard(
        shape = RoundedCornerShape(22.dp),
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(16.dp)
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            CircularProgressIndicator(color = NexColors.Amber, strokeWidth = 2.5.dp, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(10.dp))
            Text(label, color = NexColors.TextSecondary, fontSize = 13.sp, fontWeight = FontWeight.Medium)
        }
    }
}

@Composable
private fun CacheRow(group: CacheGroup, isLast: Boolean) {
    Column(Modifier.padding(vertical = 9.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(NexColors.Amber.copy(alpha = 0.16f))
                    .border(1.dp, Glass.borderFor(NexColors.Amber), RoundedCornerShape(12.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Rounded.CleaningServices, contentDescription = null, tint = NexColors.Amber, modifier = Modifier.size(19.dp))
            }
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    group.label,
                    color = NexColors.TextPrimary,
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    "${group.fileCount} file${if (group.fileCount == 1) "" else "s"} in cache",
                    color = NexColors.TextSecondary,
                    fontSize = 11.sp
                )
            }
            Spacer(Modifier.width(8.dp))
            GlassPill(FileRepository.formatSize(group.bytes), tint = NexColors.Amber)
        }
        if (!isLast) {
            Spacer(Modifier.height(9.dp))
            HorizontalDivider(color = NexColors.Outline.copy(alpha = 0.35f))
        }
    }
}

@Composable
private fun InfoCard(title: String, message: String) {
    GlassCard(
        shape = RoundedCornerShape(22.dp),
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(16.dp)
    ) {
        Column(Modifier.fillMaxWidth()) {
            Text(title, color = NexColors.TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(4.dp))
            Text(message, color = NexColors.TextSecondary, fontSize = 12.5.sp, lineHeight = 18.sp)
        }
    }
}

@Composable
private fun CategoryRow(cat: CategoryUsage, totalBytes: Long, isLast: Boolean) {
    val color = colorForCategory(cat.category)
    val fraction = if (totalBytes > 0) cat.totalBytes.toFloat() / totalBytes.toFloat() else 0f
    Column(Modifier.padding(vertical = 10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(11.dp))
                    .background(color.copy(alpha = 0.15f))
                    .border(1.dp, Glass.borderFor(color), RoundedCornerShape(11.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(iconForCategory(cat.category), contentDescription = null, tint = color, modifier = Modifier.size(19.dp))
            }
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(cat.category.label, color = NexColors.TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                Text("${cat.fileCount} file${if (cat.fileCount == 1) "" else "s"}", color = NexColors.TextSecondary, fontSize = 11.5.sp)
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(FileRepository.formatSize(cat.totalBytes), color = NexColors.TextPrimary, fontSize = 13.5.sp, fontWeight = FontWeight.Bold)
                Text("${(fraction * 100).toInt()}%", color = NexColors.TextSecondary, fontSize = 11.5.sp)
            }
        }
        Spacer(Modifier.height(8.dp))
        UsageBar(fraction = fraction, color = color)
        if (!isLast) {
            Spacer(Modifier.height(8.dp))
            HorizontalDivider(color = NexColors.Outline.copy(alpha = 0.35f))
        }
    }
}

@Composable
private fun FolderRow(usage: FolderUsage, maxBytes: Long, isLast: Boolean) {
    val fraction = if (maxBytes > 0) usage.totalBytes.toFloat() / maxBytes.toFloat() else 0f
    Column(Modifier.padding(vertical = 10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            TypeIcon(usage.folder.name, isDirectory = true, boxSize = 36.dp, iconSize = 19.dp)
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(usage.folder.name, color = NexColors.TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(6.dp))
                UsageBar(fraction = fraction, color = NexColors.Mint)
            }
            Spacer(Modifier.width(12.dp))
            Text(FileRepository.formatSize(usage.totalBytes), color = NexColors.TextPrimary, fontSize = 13.5.sp, fontWeight = FontWeight.Bold)
        }
        if (!isLast) {
            Spacer(Modifier.height(10.dp))
            HorizontalDivider(color = NexColors.Outline.copy(alpha = 0.35f))
        }
    }
}

@Composable
private fun UsageBar(fraction: Float, color: Color) {
    Box(
        Modifier
            .fillMaxWidth()
            .height(6.dp)
            .clip(RoundedCornerShape(50))
            .background(Color.White.copy(alpha = 0.08f))
    ) {
        val f = fraction.coerceIn(0f, 1f)
        if (f > 0f) {
            Box(
                Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(f)
                    .clip(RoundedCornerShape(50))
                    .background(color)
            )
        }
    }
}
