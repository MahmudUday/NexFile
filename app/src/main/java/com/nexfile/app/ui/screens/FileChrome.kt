package com.nexfile.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.NoteAdd
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SelectAll
import androidx.compose.material.icons.rounded.Sort
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nexfile.app.data.FileRepository
import com.nexfile.app.data.SortMode
import com.nexfile.app.ui.BrowserUiState
import com.nexfile.app.ui.ClipboardData
import com.nexfile.app.ui.FilesViewModel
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
    onDialog: (FileDialog) -> Unit
) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(start = 18.dp, end = 4.dp, top = 10.dp, bottom = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier
                .size(34.dp)
                .clip(RoundedCornerShape(11.dp))
                .background(NexColors.accentGradient),
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Rounded.Folder, contentDescription = null, tint = Color.White, modifier = Modifier.size(20.dp))
        }
        Spacer(Modifier.width(10.dp))
        Text(
            "NexFile",
            style = TextStyle(
                fontSize = 21.sp,
                fontWeight = FontWeight.ExtraBold,
                brush = NexColors.textGradient,
                letterSpacing = 0.3.sp
            )
        )
        Spacer(Modifier.weight(1f))
        IconButton(onClick = onSearch) {
            Icon(Icons.Rounded.Search, contentDescription = "Search", tint = NexColors.TextSecondary)
        }
        Box {
            IconButton(onClick = { onSortMenuChange(true) }) {
                Icon(Icons.Rounded.Sort, contentDescription = "Sort and view", tint = NexColors.TextSecondary)
            }
            DropdownMenu(expanded = sortMenu, onDismissRequest = { onSortMenuChange(false) }) {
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
        Box {
            IconButton(onClick = { onMoreMenuChange(true) }) {
                Icon(Icons.Rounded.MoreVert, contentDescription = "More options", tint = NexColors.TextSecondary)
            }
            DropdownMenu(expanded = moreMenu, onDismissRequest = { onMoreMenuChange(false) }) {
                DropdownMenuItem(
                    text = { Text("Select all", color = NexColors.TextPrimary) },
                    leadingIcon = { Icon(Icons.Rounded.SelectAll, contentDescription = null, tint = NexColors.TextSecondary) },
                    onClick = {
                        vm.selectAll()
                        onMoreMenuChange(false)
                    }
                )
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
fun SelectionTopBar(count: Int, onClose: () -> Unit, onSelectAll: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(start = 6.dp, end = 12.dp, top = 10.dp, bottom = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(onClick = onClose) {
            Icon(Icons.Rounded.Close, contentDescription = "Clear selection", tint = NexColors.TextPrimary)
        }
        Spacer(Modifier.width(2.dp))
        Text("$count selected", color = NexColors.TextPrimary, fontSize = 19.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.weight(1f))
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
        Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp, top = 6.dp, bottom = 6.dp),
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
        IconButton(onClick = onClose) {
            Icon(Icons.Rounded.Close, contentDescription = "Close search", tint = NexColors.TextSecondary)
        }
    }
}

@Composable
fun StorageCard(used: Long, total: Long, onQuick: (String) -> Unit) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp)) {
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
                    style = TextStyle(fontSize = 22.sp, fontWeight = FontWeight.ExtraBold, brush = NexColors.textGradient)
                )
            }
            Spacer(Modifier.height(12.dp))
            GradientProgress(fraction = if (total > 0) used.toFloat() / total.toFloat() else 0f)
            Spacer(Modifier.height(12.dp))
            Row(
                Modifier.horizontalScroll(rememberScrollState()),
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
    Surface(
        shape = RoundedCornerShape(50),
        color = NexColors.Surface.copy(alpha = 0.7f),
        border = BorderStroke(1.dp, NexColors.Outline),
        modifier = Modifier.clip(RoundedCornerShape(50)).clickable(onClick = onClick)
    ) {
        Row(
            Modifier.padding(horizontal = 11.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(icon, contentDescription = null, tint = NexColors.Mint, modifier = Modifier.size(15.dp))
            Spacer(Modifier.width(6.dp))
            Text(label, color = NexColors.TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.Medium)
        }
    }
}

@Composable
fun Breadcrumbs(crumbs: List<Pair<File, String>>, onCrumb: (File) -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 18.dp, vertical = 8.dp),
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
            Text(
                text = label,
                color = if (isLast) NexColors.Mint else NexColors.TextSecondary,
                fontSize = 13.sp,
                fontWeight = if (isLast) FontWeight.Bold else FontWeight.Medium,
                maxLines = 1,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(enabled = !isLast) { onCrumb(dir) }
                    .padding(horizontal = 4.dp, vertical = 3.dp)
            )
        }
    }
}

@Composable
fun ClipboardBar(clip: ClipboardData, onPaste: () -> Unit, onClear: () -> Unit) {
    Surface(
        color = NexColors.Surface2,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, NexColors.Indigo.copy(alpha = 0.5f)),
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 2.dp)
    ) {
        Row(
            Modifier.padding(start = 14.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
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
            IconButton(onClick = onClear, modifier = Modifier.size(36.dp)) {
                Icon(Icons.Rounded.Close, contentDescription = "Clear clipboard", tint = NexColors.TextSecondary, modifier = Modifier.size(18.dp))
            }
        }
    }
}
