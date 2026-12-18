package com.nexfile.app.ui.screens

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.NoteAdd
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SelectAll
import androidx.compose.material.icons.rounded.Sort
import androidx.compose.material.icons.rounded.ViewAgenda
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nexfile.app.R
import com.nexfile.app.data.FileRepository
import com.nexfile.app.data.SortMode
import com.nexfile.app.ui.BrowserUiState
import com.nexfile.app.ui.ClipboardData
import com.nexfile.app.ui.FilesViewModel
import com.nexfile.app.ui.components.Glass
import com.nexfile.app.ui.components.GlassCard
import com.nexfile.app.ui.components.GlassIconButton
import com.nexfile.app.ui.components.GradientProgress
import com.nexfile.app.ui.components.NexTextField
import com.nexfile.app.ui.theme.NexColors
import java.io.File

@Composable
fun BrowserTopBar(
    state: BrowserUiState,
    vm: FilesViewModel,
    sortMenu: Boolean,
    onSortMenuChange: (Boolean) -> Unit,
    moreMenu: Boolean,
    onMoreMenuChange: (Boolean) -> Unit,
    onSearch: () -> Unit,
    onDialog: (FileDialog) -> Unit,
    onSelectKind: (String) -> Unit
) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 12.dp, top = 10.dp, bottom = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        val logoShape = RoundedCornerShape(13.dp)
        Box(
            Modifier
                .size(38.dp)
                .clip(logoShape)
                .background(Color.Black.copy(alpha = 0.15f))
                .border(1.dp, Glass.border, logoShape),
            contentAlignment = Alignment.Center
        ) {
            Image(
                painter = painterResource(R.mipmap.ic_launcher),
                contentDescription = "NexFile",
                modifier = Modifier.fillMaxSize()
            )
        }
        Spacer(Modifier.width(10.dp))
        val transition = rememberInfiniteTransition(label = "brand")
        val shift by transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(5000, easing = LinearEasing)),
            label = "brandShift"
        )
        Text(
            "NexFile",
            style = TextStyle(
                fontSize = 22.sp,
                fontWeight = FontWeight.ExtraBold,
                brush = Brush.linearGradient(
                    colors = listOf(Color(0xFFFFFFFF), Color(0xFFC7DFFF), Color(0xFF86BFFF), Color(0xFFFFFFFF)),
                    start = Offset((shift - 0.3f) * 500f, 0f),
                    end = Offset((shift + 0.7f) * 500f, 120f)
                ),
                letterSpacing = 0.3.sp
            )
        )
        Spacer(Modifier.weight(1f))
        GlassIconButton(
            icon = Icons.Rounded.Search,
            contentDescription = "Search",
            onClick = onSearch,
            tint = NexColors.TextSecondary,
            size = 40.dp,
            iconSize = 20.dp
        )
        Spacer(Modifier.width(8.dp))
        GlassIconButton(
            icon = if (state.grid) Icons.Rounded.ViewAgenda else Icons.Rounded.GridView,
            contentDescription = if (state.grid) "List view" else "Grid view",
            onClick = { vm.setGrid(!state.grid) },
            tint = if (state.grid) NexColors.Mint else NexColors.TextSecondary,
            size = 40.dp,
            iconSize = 20.dp
        )
        Spacer(Modifier.width(8.dp))
        Box {
            GlassIconButton(
                icon = Icons.Rounded.Sort,
                contentDescription = "Sort and view",
                onClick = { onSortMenuChange(true) },
                tint = NexColors.TextSecondary,
                size = 40.dp,
                iconSize = 20.dp
            )
            DropdownMenu(
                expanded = sortMenu,
                onDismissRequest = { onSortMenuChange(false) },
                containerColor = NexColors.Surface2
            ) {
                Text(
                    "SORT BY",
                    color = NexColors.TextSecondary,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.sp,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                )
                SortMode.entries.forEach { mode ->
                    DropdownMenuItem(
                        text = {
                            Text(
                                mode.label,
                                color = if (state.sort == mode) NexColors.Mint else NexColors.TextPrimary,
                                fontWeight = if (state.sort == mode) FontWeight.Bold else FontWeight.Normal
                            )
                        },
                        onClick = {
                            vm.setSort(mode)
                            onSortMenuChange(false)
                        },
                        trailingIcon = {
                            if (state.sort == mode) {
                                Icon(Icons.Rounded.Check, contentDescription = null, tint = NexColors.Mint)
                            }
                        }
                    )
                }
                DropdownMenuItem(
                    text = {
                        Text(
                            "Order: ${if (state.ascending) "Ascending" else "Descending"}",
                            color = NexColors.TextPrimary
                        )
                    },
                    leadingIcon = {
                        Icon(
                            if (state.ascending) Icons.Rounded.ArrowUpward else Icons.Rounded.ArrowDownward,
                            contentDescription = null,
                            tint = NexColors.TextSecondary
                        )
                    },
                    onClick = {
                        vm.setAscending(!state.ascending)
                        onSortMenuChange(false)
                    }
                )
                DropdownMenuItem(
                    text = { Text("Compact rows", color = NexColors.TextPrimary) },
                    onClick = {
                        vm.setCompact(!state.compact)
                        onSortMenuChange(false)
                    },
                    trailingIcon = {
                        if (state.compact) Icon(Icons.Rounded.Check, contentDescription = null, tint = NexColors.Mint)
                    }
                )
                DropdownMenuItem(
                    text = { Text("Image thumbnails", color = NexColors.TextPrimary) },
                    onClick = {
                        vm.setThumbnails(!state.thumbnails)
                        onSortMenuChange(false)
                    },
                    trailingIcon = {
                        if (state.thumbnails) Icon(Icons.Rounded.Check, contentDescription = null, tint = NexColors.Mint)
                    }
                )
                HorizontalDivider(color = NexColors.Outline)
                DropdownMenuItem(
                    text = { Text("Show hidden files", color = NexColors.TextPrimary) },
                    onClick = {
                        vm.setShowHidden(!state.showHidden)
                        onSortMenuChange(false)
                    },
                    trailingIcon = {
                        if (state.showHidden) Icon(Icons.Rounded.Check, contentDescription = null, tint = NexColors.Mint)
                    }
                )
                DropdownMenuItem(
                    text = { Text("Grid view", color = NexColors.TextPrimary) },
                    onClick = {
                        vm.setGrid(!state.grid)
                        onSortMenuChange(false)
                    },
                    trailingIcon = {
                        if (state.grid) Icon(Icons.Rounded.Check, contentDescription = null, tint = NexColors.Mint)
                    }
                )
            }
        }
        Spacer(Modifier.width(8.dp))
        Box {
            GlassIconButton(
                icon = Icons.Rounded.MoreVert,
                contentDescription = "More options",
                onClick = { onMoreMenuChange(true) },
                tint = NexColors.TextSecondary,
                size = 40.dp,
                iconSize = 20.dp
            )
            DropdownMenu(
                expanded = moreMenu,
                onDismissRequest = { onMoreMenuChange(false) },
                containerColor = NexColors.Surface2
            ) {
                DropdownMenuItem(
                    text = { Text("Select all", color = NexColors.TextPrimary) },
                    leadingIcon = { Icon(Icons.Rounded.SelectAll, contentDescription = null, tint = NexColors.TextSecondary) },
                    onClick = {
                        vm.selectAll()
                        onMoreMenuChange(false)
                    }
                )
                Text(
                    "SELECT BY TYPE",
                    color = NexColors.TextSecondary,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.sp,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                )
                listOf(
                    "folders" to "Folders",
                    "images" to "Images",
                    "videos" to "Videos",
                    "audio" to "Audio",
                    "documents" to "Documents"
                ).forEach { (key, label) ->
                    DropdownMenuItem(
                        text = { Text(label, color = NexColors.TextPrimary) },
                        onClick = {
                            onMoreMenuChange(false)
                            onSelectKind(key)
                        }
                    )
                }
                HorizontalDivider(color = NexColors.Outline)
                DropdownMenuItem(
                    text = { Text("New folder", color = NexColors.TextPrimary) },
                    leadingIcon = { Icon(Icons.Rounded.CreateNewFolder, contentDescription = null, tint = NexColors.TextSecondary) },
                    onClick = {
                        onMoreMenuChange(false)
                        onDialog(FileDialog.NewFolder)
                    }
                )
                DropdownMenuItem(
                    text = { Text("New text file", color = NexColors.TextPrimary) },
                    leadingIcon = { Icon(Icons.Rounded.NoteAdd, contentDescription = null, tint = NexColors.TextSecondary) },
                    onClick = {
                        onMoreMenuChange(false)
                        onDialog(FileDialog.NewFile)
                    }
                )
                if (state.clipboard != null) {
                    DropdownMenuItem(
                        text = { Text("Clear clipboard", color = NexColors.TextPrimary) },
                        leadingIcon = { Icon(Icons.Rounded.ContentPaste, contentDescription = null, tint = NexColors.TextSecondary) },
                        onClick = {
                            vm.clearClipboard()
                            onMoreMenuChange(false)
                        }
                    )
                }
            }
        }
    }
}

@Composable
fun SelectionTopBar(count: Int, onClose: () -> Unit, onSelectAll: () -> Unit, onInvert: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(start = 12.dp, end = 14.dp, top = 10.dp, bottom = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        GlassIconButton(
            icon = Icons.Rounded.Close,
            contentDescription = "Clear selection",
            onClick = onClose,
            tint = NexColors.TextPrimary,
            size = 40.dp,
            iconSize = 20.dp
        )
        Spacer(Modifier.width(12.dp))
        Text("$count selected", color = NexColors.TextPrimary, fontSize = 19.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.weight(1f))
        TextButton(onClick = onInvert) {
            Text("Invert", color = NexColors.Sky, fontWeight = FontWeight.SemiBold)
        }
        TextButton(onClick = onSelectAll) {
            Text("Select all", color = NexColors.Mint, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
fun SearchBar(
    query: String,
    autoFocus: Boolean,
    onQueryChange: (String) -> Unit,
    onClose: () -> Unit
) {
    Row(
        Modifier.fillMaxWidth().padding(start = 14.dp, end = 14.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        NexTextField(
            value = query,
            onValueChange = onQueryChange,
            placeholder = "Search files and folders…",
            modifier = Modifier.weight(1f),
            autoFocus = autoFocus,
            imeAction = ImeAction.Search,
            leading = {
                Icon(Icons.Rounded.Search, contentDescription = null, tint = NexColors.Mint, modifier = Modifier.size(19.dp))
            },
            trailing = {
                if (query.isNotEmpty()) {
                    Box(
                        Modifier.size(24.dp).clip(CircleShape).clickable { onQueryChange("") },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Rounded.Close, contentDescription = "Clear search", tint = NexColors.TextSecondary, modifier = Modifier.size(17.dp))
                    }
                }
            }
        )
        Spacer(Modifier.width(8.dp))
        GlassIconButton(
            icon = Icons.Rounded.Close,
            contentDescription = "Close search",
            onClick = onClose,
            tint = NexColors.TextSecondary,
            size = 40.dp,
            iconSize = 20.dp
        )
    }
}

@Composable
fun StorageCard(used: Long, total: Long, onQuick: (String) -> Unit) {
    val fraction = if (total > 0) used.toFloat() / total.toFloat() else 0f
    val transition = rememberInfiniteTransition(label = "cardSheen")
    val sweep by transition.animateFloat(
        initialValue = -0.6f,
        targetValue = 1.8f,
        animationSpec = infiniteRepeatable(tween(5200, easing = LinearEasing)),
        label = "cardSweep"
    )
    GlassCard(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 6.dp),
        shape = RoundedCornerShape(28.dp),
        tint = NexColors.Indigo,
        contentPadding = PaddingValues(16.dp)
    ) {
        Column(Modifier.fillMaxWidth()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Internal storage", color = NexColors.TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(2.dp))
                    Text(
                        "${FileRepository.formatSize(used)} used · ${FileRepository.formatSize((total - used).coerceAtLeast(0L))} free",
                        color = NexColors.TextSecondary,
                        fontSize = 12.sp
                    )
                }
                Text(
                    if (total > 0) "${used * 100 / total}%" else "0%",
                    style = TextStyle(fontSize = 24.sp, fontWeight = FontWeight.ExtraBold, brush = NexColors.textGradient)
                )
            }
            Spacer(Modifier.height(12.dp))
            GradientProgress(fraction = fraction)
            Spacer(Modifier.height(13.dp))
            Row(
                Modifier
                    .fillMaxWidth()
                    .graphicsLayer { translationX = 0f }
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                QuickChip("Download", Icons.Rounded.Download) { onQuick("Download") }
                QuickChip("Images", Icons.Rounded.Image) { onQuick("DCIM") }
                QuickChip("Videos", Icons.Rounded.Movie) { onQuick("Movies") }
                QuickChip("Audio", Icons.Rounded.MusicNote) { onQuick("Music") }
                QuickChip("Docs", Icons.Rounded.Description) { onQuick("Documents") }
            }
        }
    }
}

@Composable
fun QuickChip(label: String, icon: ImageVector, onClick: () -> Unit) {
    val shape = RoundedCornerShape(50)
    Row(
        Modifier
            .clip(shape)
            .background(Color.Black.copy(alpha = 0.28f))
            .background(Glass.fill)
            .border(1.dp, Glass.border, shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null, tint = NexColors.Mint, modifier = Modifier.size(15.dp))
        Spacer(Modifier.width(6.dp))
        Text(label, color = NexColors.TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.Medium)
    }
}

@Composable
fun Breadcrumbs(crumbs: List<Pair<File, String>>, onCrumb: (File) -> Unit) {
    val scroll = rememberScrollState()
    LaunchedEffect(crumbs.size) {
        try {
            scroll.animateScrollTo(scroll.maxValue)
        } catch (_: Exception) {
        }
    }
    Row(
        Modifier
            .fillMaxWidth()
            .horizontalScroll(scroll)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        crumbs.forEachIndexed { index, (dir, label) ->
            val isLast = index == crumbs.lastIndex
            if (index == 0) {
                Icon(
                    Icons.Rounded.Home,
                    contentDescription = null,
                    tint = if (isLast) NexColors.Mint else NexColors.TextSecondary,
                    modifier = Modifier.size(15.dp)
                )
                Spacer(Modifier.width(4.dp))
            } else {
                Icon(
                    Icons.Rounded.ChevronRight,
                    contentDescription = null,
                    tint = NexColors.TextSecondary.copy(alpha = 0.7f),
                    modifier = Modifier.size(16.dp)
                )
            }
            val shape = RoundedCornerShape(50)
            Text(
                text = label,
                color = if (isLast) NexColors.Mint else NexColors.TextSecondary,
                fontSize = 13.sp,
                fontWeight = if (isLast) FontWeight.Bold else FontWeight.Medium,
                maxLines = 1,
                modifier = Modifier
                    .clip(shape)
                    .then(
                        if (isLast) Modifier
                            .background(Color.Black.copy(alpha = 0.25f))
                            .background(NexColors.Mint.copy(alpha = 0.16f))
                            .border(1.dp, NexColors.Mint.copy(alpha = 0.40f), shape)
                        else Modifier
                    )
                    .clickable(enabled = !isLast) { onCrumb(dir) }
                    .padding(horizontal = if (isLast) 9.dp else 5.dp, vertical = 4.dp)
            )
        }
    }
}

@Composable
fun ClipboardBar(clip: ClipboardData, onPaste: () -> Unit, onClear: () -> Unit) {
    GlassCard(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 2.dp),
        shape = RoundedCornerShape(20.dp),
        tint = NexColors.Violet
    ) {
        Row(
            Modifier.fillMaxWidth().padding(start = 14.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.Rounded.ContentPaste, contentDescription = null, tint = NexColors.Violet, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(10.dp))
            Text(
                "${clip.files.size} item${if (clip.files.size == 1) "" else "s"} ready to ${if (clip.cut) "move" else "copy"}",
                color = NexColors.TextPrimary,
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.weight(1f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            TextButton(onClick = onPaste) {
                Text("Paste here", color = NexColors.Mint, fontWeight = FontWeight.Bold, fontSize = 13.sp)
            }
            GlassIconButton(
                icon = Icons.Rounded.Close,
                contentDescription = "Clear clipboard",
                onClick = onClear,
                tint = NexColors.TextSecondary,
                size = 34.dp,
                iconSize = 16.dp
            )
            Spacer(Modifier.width(6.dp))
        }
    }
}

@Suppress("unused")
private val unusedSweep = 0f
