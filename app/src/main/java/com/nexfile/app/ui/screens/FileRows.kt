package com.nexfile.app.ui.screens

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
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
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nexfile.app.data.FileCategory
import com.nexfile.app.data.FileItem
import com.nexfile.app.data.FileRepository
import com.nexfile.app.ui.components.Glass
import com.nexfile.app.ui.components.TypeIcon
import com.nexfile.app.ui.components.colorForCategory
import com.nexfile.app.ui.components.rememberThumbnail
import com.nexfile.app.ui.theme.NexColors
import androidx.compose.foundation.ExperimentalFoundationApi

@Composable
fun FileList(
    items: List<FileItem>,
    selected: Set<String>,
    searchMode: Boolean,
    compact: Boolean = false,
    thumbnails: Boolean = false,
    favorites: Set<String> = emptySet(),
    tags: Map<String, List<String>> = emptyMap(),
    folderColors: Map<String, Color> = emptyMap(),
    onClick: (FileItem) -> Unit,
    onLongClick: (FileItem) -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 4.dp, bottom = 112.dp),
        verticalArrangement = Arrangement.spacedBy(if (compact) 6.dp else 9.dp)
    ) {
        items(items, key = { it.file.absolutePath }) { item ->
            FileRow(
                item = item,
                isSelected = item.file.absolutePath in selected,
                showParentPath = searchMode,
                compact = compact,
                thumbnails = thumbnails,
                favorite = item.file.absolutePath in favorites,
                tags = tags[item.file.absolutePath] ?: emptyList(),
                folderTint = if (item.isDirectory) folderColors[item.file.absolutePath] else null,
                onClick = { onClick(item) },
                onLongClick = { onLongClick(item) },
                modifier = Modifier.animateItem()
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun FileGrid(
    items: List<FileItem>,
    selected: Set<String>,
    showThumbnails: Boolean = true,
    favorites: Set<String> = emptySet(),
    folderColors: Map<String, Color> = emptyMap(),
    onClick: (FileItem) -> Unit,
    onLongClick: (FileItem) -> Unit
) {
    val thumbPx = with(LocalDensity.current) { 96.dp.roundToPx() }
    LazyVerticalGrid(
        columns = GridCells.Fixed(2),
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 4.dp, bottom = 112.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        items(items, key = { it.file.absolutePath }) { item ->
            val isSelected = item.file.absolutePath in selected
            val interaction = remember { MutableInteractionSource() }
            val pressed by interaction.collectIsPressedAsState()
            val scale by animateFloatAsState(
                targetValue = if (pressed) 0.96f else 1f,
                animationSpec = spring(dampingRatio = 0.6f, stiffness = Spring.StiffnessMediumLow),
                label = "gridPress"
            )
            val shape = RoundedCornerShape(24.dp)
            val category = if (item.isDirectory) FileCategory.OTHER else FileRepository.categoryOf(item.file)
            val accent = if (item.isDirectory) NexColors.Mint else colorForCategory(category)
            val borderBrush = if (isSelected) Glass.borderFor(NexColors.Mint) else Glass.borderFor(accent.copy(alpha = 0.50f))
            Box(
                Modifier
                    .animateItem()
                    .fillMaxWidth()
                    .graphicsLayer {
                        scaleX = scale
                        scaleY = scale
                    }
                    .clip(shape)
                    .background(if (isSelected) Glass.fillFor(NexColors.Mint) else Glass.fillFor(accent.copy(alpha = 0.40f)))
                    .border(1.dp, borderBrush, shape)
                    .combinedClickable(
                        interactionSource = interaction,
                        indication = ripple(color = Color.White.copy(alpha = 0.22f)),
                        onClick = { onClick(item) },
                        onLongClick = { onLongClick(item) }
                    )
            ) {
                Column(Modifier.padding(12.dp)) {
                    val isImage = !item.isDirectory && category == FileCategory.IMAGES && showThumbnails
                    if (isImage) {
                        val thumb = rememberThumbnail(item.file, thumbPx)
                        val thumbShape = RoundedCornerShape(16.dp)
                        Box(
                            Modifier
                                .fillMaxWidth()
                                .height(104.dp)
                                .clip(thumbShape)
                                .background(Color.White.copy(alpha = 0.06f))
                                .border(1.dp, Glass.border, thumbShape),
                            contentAlignment = Alignment.Center
                        ) {
                            if (thumb != null) {
                                Image(
                                    bitmap = thumb.asImageBitmap(),
                                    contentDescription = item.name,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            } else {
                                TypeIcon(item.name, item.isDirectory, boxSize = 52.dp, iconSize = 28.dp, file = item.file)
                            }
                        }
                    } else {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            TypeIcon(
                                item.name,
                                item.isDirectory,
                                boxSize = 52.dp,
                                iconSize = 28.dp,
                                tintOverride = if (item.isDirectory) folderColors[item.file.absolutePath] else null,
                                file = item.file
                            )
                            Spacer(Modifier.weight(1f))
                            if (item.file.absolutePath in favorites) {
                                Icon(Icons.Rounded.Star, contentDescription = "Favorite", tint = NexColors.Amber, modifier = Modifier.size(18.dp))
                            }
                            if (isSelected) {
                                Icon(Icons.Rounded.CheckCircle, contentDescription = "Selected", tint = NexColors.Mint, modifier = Modifier.size(22.dp))
                            }
                        }
                    }
                    Spacer(Modifier.height(11.dp))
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
                        if (item.isDirectory) {
                            if (item.childCount >= 0) "${item.childCount} item${if (item.childCount == 1) "" else "s"}" else "Folder"
                        } else {
                            FileRepository.formatSize(item.size)
                        },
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
    compact: Boolean = false,
    thumbnails: Boolean = false,
    subtitleOverride: String? = null,
    favorite: Boolean = false,
    tags: List<String> = emptyList(),
    folderTint: Color? = null,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val parentName = item.file.parentFile?.let {
        if (it.absolutePath == FileRepository.root.absolutePath) "Internal storage" else it.name
    } ?: "Internal storage"
    val baseSubtitle = subtitleOverride ?: when {
        showParentPath && item.isDirectory -> "In $parentName · Folder"
        showParentPath -> "In $parentName · ${FileRepository.formatSize(item.size)}"
        item.isDirectory -> if (item.childCount >= 0) "${item.childCount} item${if (item.childCount == 1) "" else "s"}" else "Folder"
        else -> "${FileRepository.formatSize(item.size)} · ${FileRepository.formatDate(item.lastModified)}"
    }
    val subtitle = if (tags.isNotEmpty()) "$baseSubtitle · ${tags.joinToString(" ") { "#$it" }}" else baseSubtitle
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.975f else 1f,
        animationSpec = spring(dampingRatio = 0.6f, stiffness = Spring.StiffnessMediumLow),
        label = "rowPress"
    )
    val shape = RoundedCornerShape(22.dp)
    val borderBrush = when {
        isSelected -> Glass.borderFor(NexColors.Mint)
        else -> Glass.border
    }
    val clickModifier = if (onLongClick != null) {
        Modifier.combinedClickable(
            interactionSource = interaction,
            indication = ripple(color = Color.White.copy(alpha = 0.22f)),
            onClick = onClick,
            onLongClick = onLongClick
        )
    } else {
        Modifier.clickable(
            interactionSource = interaction,
            indication = ripple(color = Color.White.copy(alpha = 0.22f)),
            onClick = onClick
        )
    }
    Box(
        modifier = modifier
            .fillMaxWidth()
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(shape)
            .background(if (isSelected) Glass.fillFor(NexColors.Mint) else Glass.fill)
            .border(1.dp, borderBrush, shape)
            .then(clickModifier)
    ) {
        Row(
            Modifier.padding(
                start = 11.dp,
                end = 12.dp,
                top = if (compact) 7.dp else 10.dp,
                bottom = if (compact) 7.dp else 10.dp
            ),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val boxSize = if (compact) 38.dp else 46.dp
            val isImage = !item.isDirectory && thumbnails && FileRepository.categoryOf(item.file) == FileCategory.IMAGES
            if (isImage) {
                val px = with(LocalDensity.current) { boxSize.roundToPx() }
                val thumb = rememberThumbnail(item.file, px)
                val thumbShape = RoundedCornerShape(boxSize * 0.34f)
                Box(
                    Modifier
                        .size(boxSize)
                        .clip(thumbShape)
                        .background(Color.White.copy(alpha = 0.06f))
                        .border(1.dp, Glass.borderFor(NexColors.Pink), thumbShape),
                    contentAlignment = Alignment.Center
                ) {
                    if (thumb != null) {
                        Image(
                            bitmap = thumb.asImageBitmap(),
                            contentDescription = item.name,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        TypeIcon(item.name, item.isDirectory, boxSize = boxSize, iconSize = if (compact) 20.dp else 24.dp, file = item.file)
                    }
                }
            } else {
                TypeIcon(
                    item.name,
                    item.isDirectory,
                    boxSize = boxSize,
                    iconSize = if (compact) 20.dp else 24.dp,
                    tintOverride = folderTint,
                    file = item.file
                )
            }
            Spacer(Modifier.width(if (compact) 10.dp else 12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    item.name,
                    color = NexColors.TextPrimary,
                    fontSize = if (compact) 13.5.sp else 14.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (!(compact && item.isDirectory)) {
                    Spacer(Modifier.height(2.dp))
                    Text(
                        subtitle,
                        color = NexColors.TextSecondary,
                        fontSize = 11.5.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Spacer(Modifier.width(8.dp))
            if (favorite) {
                Icon(Icons.Rounded.Star, contentDescription = "Favorite", tint = NexColors.Amber, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
            }
            if (isSelected) {
                Box(
                    Modifier
                        .size(24.dp)
                        .clip(CircleShape)
                        .background(NexColors.Mint.copy(alpha = 0.18f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Rounded.CheckCircle, contentDescription = "Selected", tint = NexColors.Mint, modifier = Modifier.size(20.dp))
                }
            } else if (item.isDirectory) {
                Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = NexColors.TextSecondary.copy(alpha = 0.8f), modifier = Modifier.size(20.dp))
            } else {
                Box(
                    Modifier
                        .size(18.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.04f))
                        .border(1.5.dp, Color.White.copy(alpha = 0.22f), CircleShape)
                )
            }
        }
    }
}
