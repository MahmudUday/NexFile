package com.nexfile.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nexfile.app.data.FileItem
import com.nexfile.app.data.FileRepository
import com.nexfile.app.ui.components.TypeIcon
import com.nexfile.app.ui.theme.NexColors

@Composable
fun FileList(
    items: List<FileItem>,
    selected: Set<String>,
    searchMode: Boolean,
    onClick: (FileItem) -> Unit,
    onLongClick: (FileItem) -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 108.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        items(items, key = { it.file.absolutePath }) { item ->
            FileRow(
                item = item,
                isSelected = item.file.absolutePath in selected,
                showParentPath = searchMode,
                onClick = { onClick(item) },
                onLongClick = { onLongClick(item) }
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun FileGrid(
    items: List<FileItem>,
    selected: Set<String>,
    onClick: (FileItem) -> Unit,
    onLongClick: (FileItem) -> Unit
) {
    LazyVerticalGrid(
        columns = GridCells.Fixed(2),
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 108.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        items(items, key = { it.file.absolutePath }) { item ->
            val isSelected = item.file.absolutePath in selected
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = if (isSelected) NexColors.Mint.copy(alpha = 0.10f) else NexColors.Surface.copy(alpha = 0.9f),
                border = BorderStroke(
                    1.dp,
                    if (isSelected) NexColors.Mint.copy(alpha = 0.75f) else NexColors.Outline.copy(alpha = 0.55f)
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .combinedClickable(
                        onClick = { onClick(item) },
                        onLongClick = { onLongClick(item) }
                    )
            ) {
                Column(Modifier.padding(14.dp)) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        TypeIcon(item.name, item.isDirectory, boxSize = 52.dp, iconSize = 28.dp)
                        Spacer(Modifier.weight(1f))
                        if (isSelected) {
                            Icon(Icons.Rounded.CheckCircle, contentDescription = "Selected", tint = NexColors.Mint, modifier = Modifier.size(22.dp))
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    Text(
                        item.name,
                        color = NexColors.TextPrimary,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.height(3.dp))
                    Text(
                        if (item.isDirectory) "Folder" else FileRepository.formatSize(item.size),
                        color = NexColors.TextSecondary,
                        fontSize = 11.5.sp,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun FileRow(
    item: FileItem,
    isSelected: Boolean,
    showParentPath: Boolean = false,
    subtitleOverride: String? = null,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val parentName = item.file.parentFile?.let {
        if (it.absolutePath == FileRepository.root.absolutePath) "Internal storage" else it.name
    } ?: "Internal storage"
    val subtitle = subtitleOverride ?: when {
        showParentPath && item.isDirectory -> "In $parentName · Folder"
        showParentPath -> "In $parentName · ${FileRepository.formatSize(item.size)}"
        item.isDirectory -> if (item.childCount >= 0) "${item.childCount} item${if (item.childCount == 1) "" else "s"}" else "Folder"
        else -> "${FileRepository.formatSize(item.size)} · ${FileRepository.formatDate(item.lastModified)}"
    }
    val clickModifier = if (onLongClick != null) {
        Modifier.combinedClickable(onClick = onClick, onLongClick = onLongClick)
    } else {
        Modifier.clickable(onClick = onClick)
    }
    Surface(
        modifier = modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).then(clickModifier),
        shape = RoundedCornerShape(18.dp),
        color = if (isSelected) NexColors.Mint.copy(alpha = 0.10f) else NexColors.Surface.copy(alpha = 0.9f),
        border = BorderStroke(
            1.dp,
            if (isSelected) NexColors.Mint.copy(alpha = 0.75f) else NexColors.Outline.copy(alpha = 0.55f)
        )
    ) {
        Row(
            Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            TypeIcon(item.name, item.isDirectory)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    item.name,
                    color = NexColors.TextPrimary,
                    fontSize = 14.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    subtitle,
                    color = NexColors.TextSecondary,
                    fontSize = 11.5.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(Modifier.width(8.dp))
            if (isSelected) {
                Icon(Icons.Rounded.CheckCircle, contentDescription = "Selected", tint = NexColors.Mint, modifier = Modifier.size(22.dp))
            } else if (item.isDirectory) {
                Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = NexColors.TextSecondary.copy(alpha = 0.8f), modifier = Modifier.size(20.dp))
            } else {
                Box(Modifier.size(18.dp).clip(CircleShape).border(1.5.dp, NexColors.Outline, CircleShape))
            }
        }
    }
}
