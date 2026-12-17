package com.nexfile.app.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Surface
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nexfile.app.data.CategoryUsage
import com.nexfile.app.data.FileRepository
import com.nexfile.app.data.FolderUsage
import com.nexfile.app.data.StorageAnalyzer
import com.nexfile.app.data.StorageReport
import com.nexfile.app.data.StorageSummary
import com.nexfile.app.ui.FilesViewModel
import com.nexfile.app.ui.components.GradientProgress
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
import java.util.concurrent.atomic.AtomicInteger

@Composable
fun AnalyzerTab(vm: FilesViewModel) {
    val scope = rememberCoroutineScope()
    val counter = remember { AtomicInteger(0) }
    var report by remember { mutableStateOf<StorageReport?>(null) }
    var scanning by remember { mutableStateOf(false) }
    var scannedCount by remember { mutableIntStateOf(0) }
    var error by remember { mutableStateOf<String?>(null) }
    var scanJob by remember { mutableStateOf<Job?>(null) }
    val summary = remember(report, scanning) { StorageAnalyzer.summary() }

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

    LaunchedEffect(Unit) {
        startScan()
    }

    LaunchedEffect(Unit) {
        while (true) {
            scannedCount = counter.get()
            delay(150)
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 0.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            ScreenHeader(
                title = "Analyzer",
                subtitle = "See what is using your storage",
                action = {
                    IconButton(onClick = { startScan() }, enabled = !scanning) {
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

            if (rep.topFiles.isNotEmpty()) {
                item { SectionTitle("Largest files", "Tap a file to open it") }
                items(rep.topFiles, key = { it.file.absolutePath }) { item ->
                    FileRow(
                        item = item,
                        isSelected = false,
                        showParentPath = true,
                        onClick = { vm.openItem(item) }
                    )
                }
            }
            item {
                Text(
                    "Android system folders are skipped in the scan.",
                    color = NexColors.TextSecondary.copy(alpha = 0.8f),
                    fontSize = 11.5.sp,
                    modifier = Modifier.padding(horizontal = 6.dp)
                )
            }
        }
    }
}

@Composable
private fun CardBox(content: @Composable ColumnScope.() -> Unit) {
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = NexColors.Surface.copy(alpha = 0.9f),
        border = BorderStroke(1.dp, NexColors.Outline.copy(alpha = 0.55f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(horizontal = 14.dp, vertical = 8.dp), content = content)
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
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(Brush.linearGradient(listOf(Color(0xFF152A3E), Color(0xFF171B3B))))
            .border(1.dp, NexColors.Outline.copy(alpha = 0.7f), RoundedCornerShape(22.dp))
            .padding(16.dp)
    ) {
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

@Composable
private fun ScanProgressCard(scannedCount: Int) {
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = NexColors.Surface.copy(alpha = 0.9f),
        border = BorderStroke(1.dp, NexColors.Outline.copy(alpha = 0.55f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                CircularProgressIndicator(color = NexColors.Mint, strokeWidth = 2.5.dp, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(10.dp))
                Column {
                    Text("Scanning your storage…", color = NexColors.TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                    Text("$scannedCount files checked", color = NexColors.TextSecondary, fontSize = 12.sp)
                }
            }
            Spacer(Modifier.height(12.dp))
            LinearProgressIndicator(
                color = NexColors.Mint,
                trackColor = NexColors.Surface3,
                modifier = Modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(50))
            )
        }
    }
}

@Composable
private fun InfoCard(title: String, message: String) {
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = NexColors.Surface.copy(alpha = 0.9f),
        border = BorderStroke(1.dp, NexColors.Outline.copy(alpha = 0.55f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(16.dp)) {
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
                Modifier.size(36.dp).clip(RoundedCornerShape(11.dp)).background(color.copy(alpha = 0.15f)),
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
    Box(Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(50)).background(NexColors.Surface3)) {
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
