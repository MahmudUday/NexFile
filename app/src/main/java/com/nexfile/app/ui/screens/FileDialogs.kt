package com.nexfile.app.ui.screens

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Android
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ContentCut
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.DriveFileRenameOutline
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.InsertDriveFile
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.NoteAdd
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Unarchive
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nexfile.app.data.FileCategory
import com.nexfile.app.data.FileItem
import com.nexfile.app.data.OpenAsKind
import com.nexfile.app.data.imageDimensions
import com.nexfile.app.data.FileRepository
import com.nexfile.app.data.ToolStore
import com.nexfile.app.ui.components.ChoiceChip
import com.nexfile.app.ui.components.Glass
import com.nexfile.app.ui.components.GlassCard
import com.nexfile.app.ui.components.NexTextField
import com.nexfile.app.ui.components.TypeIcon
import com.nexfile.app.ui.theme.NexColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.io.File

sealed interface FileDialog {
    data class Rename(val file: File) : FileDialog
    data class Details(val item: FileItem) : FileDialog
    data object NewFolder : FileDialog
    data object NewFile : FileDialog
    data object CreateMenu : FileDialog
}

private val DialogBg = Color(0xFF0B1017)

@Composable
fun SelectionActionBar(
    selectedItems: List<FileItem>,
    selectedCount: Int,
    onDelete: () -> Unit,
    onCopy: () -> Unit,
    onCut: () -> Unit,
    onRename: () -> Unit,
    onZip: () -> Unit,
    onExtract: () -> Unit,
    onShare: () -> Unit,
    onInfo: () -> Unit,
    onFavorite: () -> Unit,
    onOpenAs: () -> Unit = {}
) {
    val single = selectedCount == 1 && selectedItems.size == 1
    val onlyItem = selectedItems.firstOrNull()
    GlassCard(
        modifier = Modifier.fillMaxWidth().padding(start = 10.dp, end = 10.dp, top = 4.dp, bottom = 10.dp),
        shape = RoundedCornerShape(28.dp),
        tint = NexColors.Mint,
        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp)
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(2.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (single && onlyItem != null) {
                ActionItem(Icons.Rounded.DriveFileRenameOutline, "Rename", onRename)
            }
            ActionItem(Icons.Rounded.Star, "Favorite", onFavorite)
            ActionItem(Icons.Rounded.ContentCopy, "Copy", onCopy)
            ActionItem(Icons.Rounded.ContentCut, "Cut", onCut)
            ActionItem(Icons.Rounded.DeleteOutline, "Delete", onDelete, tint = NexColors.Red)
            ActionItem(Icons.Rounded.Archive, "Zip", onZip)
            if (single && onlyItem != null && FileRepository.isZip(onlyItem.file)) {
                ActionItem(Icons.Rounded.Unarchive, "Extract", onExtract)
            }
            if (single && onlyItem != null && !onlyItem.isDirectory) {
                ActionItem(Icons.Rounded.Share, "Share", onShare)
                ActionItem(Icons.AutoMirrored.Rounded.OpenInNew, "Open as", onOpenAs)
            }
            if (single && onlyItem != null) {
                ActionItem(Icons.Rounded.Info, "Info", onInfo)
            }
        }
    }
}

@Composable
fun ActionItem(icon: ImageVector, label: String, onClick: () -> Unit, tint: Color = NexColors.TextPrimary) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.88f else 1f,
        animationSpec = spring(dampingRatio = 0.5f, stiffness = Spring.StiffnessMedium),
        label = "actionPress"
    )
    Column(
        Modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(RoundedCornerShape(16.dp))
            .clickable(
                interactionSource = interaction,
                indication = ripple(color = tint.copy(alpha = 0.35f)),
                onClick = onClick
            )
            .padding(horizontal = 13.dp, vertical = 7.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(icon, contentDescription = label, tint = tint, modifier = Modifier.size(22.dp))
        Spacer(Modifier.height(3.dp))
        Text(label, color = tint.copy(alpha = 0.92f), fontSize = 11.sp, fontWeight = FontWeight.Medium)
    }
}

@Composable
fun ConfirmDialog(
    title: String,
    message: String,
    confirmLabel: String,
    danger: Boolean = false,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = DialogBg,
        shape = RoundedCornerShape(30.dp),
        title = { Text(title, color = NexColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 18.sp) },
        text = { Text(message, color = NexColors.TextSecondary, fontSize = 14.sp, lineHeight = 20.sp) },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text(confirmLabel, color = if (danger) NexColors.Red else NexColors.Mint, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = NexColors.TextSecondary)
            }
        }
    )
}

@Composable
fun NameInputDialog(
    title: String,
    placeholder: String,
    confirmLabel: String,
    initial: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var value by remember { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = DialogBg,
        shape = RoundedCornerShape(28.dp),
        title = { Text(title, color = NexColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 18.sp) },
        text = {
            NexTextField(
                value = value,
                onValueChange = { value = it },
                placeholder = placeholder,
                autoFocus = true,
                modifier = Modifier.fillMaxWidth(),
                onImeAction = { if (value.isNotBlank()) onConfirm(value) }
            )
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(value) }, enabled = value.isNotBlank()) {
                Text(
                    confirmLabel,
                    color = if (value.isNotBlank()) NexColors.Mint else NexColors.TextSecondary,
                    fontWeight = FontWeight.Bold
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = NexColors.TextSecondary)
            }
        }
    )
}

@Composable
fun CreateMenuDialog(onDismiss: () -> Unit, onNewFolder: () -> Unit, onNewFile: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = DialogBg,
        shape = RoundedCornerShape(28.dp),
        title = { Text("Create new", color = NexColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 18.sp) },
        text = {
            Column {
                CreateOption(
                    icon = Icons.Rounded.CreateNewFolder,
                    title = "New folder",
                    subtitle = "Group your files in a folder",
                    onClick = onNewFolder
                )
                Spacer(Modifier.height(8.dp))
                CreateOption(
                    icon = Icons.Rounded.NoteAdd,
                    title = "New text file",
                    subtitle = "Create a file and edit it right away",
                    onClick = onNewFile
                )
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = NexColors.TextSecondary)
            }
        }
    )
}

@Composable
fun CreateOption(icon: ImageVector, title: String, subtitle: String, onClick: () -> Unit) {
    val shape = RoundedCornerShape(18.dp)
    Row(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(Glass.fill)
            .clickable(onClick = onClick)
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier
                .size(42.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(NexColors.accentGradientSoft),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = null, tint = NexColors.Mint, modifier = Modifier.size(22.dp))
        }
        Spacer(Modifier.width(12.dp))
        Column {
            Text(title, color = NexColors.TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            Text(subtitle, color = NexColors.TextSecondary, fontSize = 12.sp)
        }
    }
}

@Composable
fun DetailsDialog(item: FileItem, onDismiss: () -> Unit, onExtract: (() -> Unit)?, onChanged: () -> Unit = {}) {
    val clipboard = LocalClipboardManager.current
    val context = androidx.compose.ui.platform.LocalContext.current
    val store = remember { ToolStore(context) }
    val path = item.file.absolutePath
    var copied by remember { mutableStateOf(false) }
    var folderInfo by remember(path) { mutableStateOf<String?>(null) }
    var imageInfo by remember(path) { mutableStateOf<String?>(null) }
    var favorite by remember(path) { mutableStateOf(path in store.favorites) }
    var tagList by remember(path) { mutableStateOf(store.tagsFor(path)) }
    var newTag by remember { mutableStateOf("") }
    var folderColor by remember(path) { mutableStateOf(store.folderColors[path].orEmpty()) }

    LaunchedEffect(item.file.absolutePath) {
        if (item.isDirectory) {
            val (bytes, count) = withContext(Dispatchers.IO) { FileRepository.folderStats(item.file) }
            folderInfo = "${FileRepository.formatSize(bytes)} · $count file${if (count == 1) "" else "s"} inside"
        } else if (FileRepository.categoryOf(item.file) == FileCategory.IMAGES) {
            val dims = withContext(Dispatchers.IO) { imageDimensions(item.file) }
            if (dims != null) imageInfo = "${dims.first} × ${dims.second} px"
        }
    }
    LaunchedEffect(copied) {
        if (copied) {
            delay(1600)
            copied = false
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = DialogBg,
        shape = RoundedCornerShape(28.dp),
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                TypeIcon(item.name, item.isDirectory, boxSize = 40.dp, iconSize = 22.dp, file = item.file)
                Spacer(Modifier.width(10.dp))
                Text("Details", color = NexColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 18.sp)
            }
        },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                DetailRow("Name", item.name)
                Column(Modifier.padding(vertical = 5.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Location", color = NexColors.TextSecondary, fontSize = 11.sp, fontWeight = FontWeight.Medium)
                        Spacer(Modifier.width(8.dp))
                        Row(
                            Modifier
                                .clip(RoundedCornerShape(50))
                                .background(NexColors.Mint.copy(alpha = 0.14f))
                                .clickable {
                                    clipboard.setText(AnnotatedString(item.file.absolutePath))
                                    copied = true
                                }
                                .padding(horizontal = 8.dp, vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                if (copied) Icons.Rounded.Check else Icons.Rounded.ContentCopy,
                                contentDescription = "Copy path",
                                tint = NexColors.Mint,
                                modifier = Modifier.size(12.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                if (copied) "Copied" else "Copy path",
                                color = NexColors.Mint,
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                    Spacer(Modifier.height(2.dp))
                    Text(
                        item.file.parentFile?.absolutePath ?: "-",
                        color = NexColors.TextPrimary,
                        fontSize = 13.sp,
                        lineHeight = 18.sp
                    )
                }
                DetailRow("Full path", item.file.absolutePath)
                if (item.isDirectory) {
                    DetailRow("Type", "Folder")
                    DetailRow("Items", if (item.childCount >= 0) item.childCount.toString() else "Unknown")
                    DetailRow("Size", folderInfo ?: "Calculating…")
                } else {
                    DetailRow("Size", FileRepository.formatSize(item.size))
                    DetailRow("Type", FileRepository.mimeType(item.file))
                    if (imageInfo != null) DetailRow("Dimensions", imageInfo ?: "")
                }
                if (!item.isDirectory) {
                    val realExt = FileRepository.effectiveExtension(item.file)
                    if (item.file.extension.isEmpty() && realExt.isNotEmpty()) {
                        DetailRow("Detected type", ".$realExt (from file content)")
                    }
                }
                DetailRow("Modified", FileRepository.formatDate(item.lastModified))
                DetailRow("Readable", if (item.file.canRead()) "Yes" else "No")
                DetailRow("Writable", if (item.file.canWrite()) "Yes" else "No")

                Spacer(Modifier.height(10.dp))
                Text("ORGANIZE", color = NexColors.TextSecondary, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                Spacer(Modifier.height(6.dp))
                ChoiceChip(
                    label = if (favorite) "★ Favorite" else "☆ Add to favorites",
                    selected = favorite,
                    onClick = {
                        favorite = store.toggleFavorite(path)
                        onChanged()
                    }
                )
                if (tagList.isNotEmpty()) {
                    Spacer(Modifier.height(6.dp))
                    Row(
                        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        tagList.forEach { tag ->
                            ChoiceChip(
                                label = "$tag ✕",
                                selected = true,
                                onClick = {
                                    tagList = tagList - tag
                                    store.setTags(path, tagList)
                                    onChanged()
                                }
                            )
                        }
                    }
                }
                Spacer(Modifier.height(6.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    NexTextField(
                        value = newTag,
                        onValueChange = { newTag = it },
                        placeholder = "Add a tag",
                        modifier = Modifier.weight(1f),
                        onImeAction = {
                            if (newTag.isNotBlank()) {
                                tagList = (tagList + newTag.trim()).distinct().take(8)
                                store.setTags(path, tagList)
                                newTag = ""
                                onChanged()
                            }
                        }
                    )
                    Spacer(Modifier.width(4.dp))
                    TextButton(onClick = {
                        if (newTag.isNotBlank()) {
                            tagList = (tagList + newTag.trim()).distinct().take(8)
                            store.setTags(path, tagList)
                            newTag = ""
                            onChanged()
                        }
                    }) {
                        Text("Add", color = NexColors.Mint, fontWeight = FontWeight.Bold)
                    }
                }
                if (item.isDirectory) {
                    Spacer(Modifier.height(8.dp))
                    Text("Folder color", color = NexColors.TextSecondary, fontSize = 11.sp, fontWeight = FontWeight.Medium)
                    Spacer(Modifier.height(4.dp))
                    Row(
                        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf("blue" to "Blue", "sky" to "Sky", "indigo" to "Indigo", "lavender" to "Lavender", "white" to "White").forEach { (key, label) ->
                            ChoiceChip(label = label, selected = folderColor == key) {
                                folderColor = if (folderColor == key) "" else key
                                store.setFolderColor(path, folderColor.ifEmpty { null })
                                onChanged()
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            if (onExtract != null) {
                TextButton(onClick = onExtract) {
                    Text("Extract", color = NexColors.Mint, fontWeight = FontWeight.Bold)
                }
            } else {
                TextButton(onClick = onDismiss) {
                    Text("Close", color = NexColors.Mint, fontWeight = FontWeight.Bold)
                }
            }
        },
        dismissButton = {
            if (onExtract != null) {
                TextButton(onClick = onDismiss) {
                    Text("Close", color = NexColors.TextSecondary)
                }
            }
        }
    )
}

@Composable
fun OpenAsDialog(fileName: String, onDismiss: () -> Unit, onPick: (OpenAsKind) -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = DialogBg,
        shape = RoundedCornerShape(28.dp),
        title = {
            Column {
                Text("Open as", color = NexColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                Text(fileName, color = NexColors.TextSecondary, fontSize = 12.sp, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
            }
        },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                val options = listOf(
                    Triple(OpenAsKind.TEXT, "Text", "View and edit as plain text"),
                    Triple(OpenAsKind.IMAGE, "Image", "Open in the built-in image viewer"),
                    Triple(OpenAsKind.AUDIO, "Audio", "Play with the built-in music player"),
                    Triple(OpenAsKind.VIDEO, "Video", "Play with the built-in video player"),
                    Triple(OpenAsKind.PDF, "PDF", "Open in the built-in PDF viewer"),
                    Triple(OpenAsKind.APK, "APK", "Install as an Android app"),
                    Triple(OpenAsKind.OTHER, "Other", "Open with another app on this device")
                )
                options.forEachIndexed { index, (kind, title, subtitle) ->
                    if (index > 0) Spacer(Modifier.height(6.dp))
                    CreateOption(icon = openAsIcon(kind), title = title, subtitle = subtitle, onClick = { onPick(kind) })
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = NexColors.TextSecondary)
            }
        }
    )
}

private fun openAsIcon(kind: OpenAsKind): ImageVector = when (kind) {
    OpenAsKind.TEXT -> Icons.Rounded.Description
    OpenAsKind.IMAGE -> Icons.Rounded.Image
    OpenAsKind.AUDIO -> Icons.Rounded.MusicNote
    OpenAsKind.VIDEO -> Icons.Rounded.Movie
    OpenAsKind.PDF -> Icons.Rounded.PictureAsPdf
    OpenAsKind.APK -> Icons.Rounded.Android
    OpenAsKind.OTHER -> Icons.Rounded.InsertDriveFile
}

@Composable
fun DetailRow(label: String, value: String) {
    Column(Modifier.padding(vertical = 5.dp)) {
        Text(label, color = NexColors.TextSecondary, fontSize = 11.sp, fontWeight = FontWeight.Medium)
        Text(value, color = NexColors.TextPrimary, fontSize = 13.sp, lineHeight = 18.sp)
    }
}
