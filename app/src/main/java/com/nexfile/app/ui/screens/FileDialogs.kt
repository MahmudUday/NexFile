package com.nexfile.app.ui.screens

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ContentCut
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DriveFileRenameOutline
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.NoteAdd
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Unarchive
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nexfile.app.data.FileItem
import com.nexfile.app.data.FileRepository
import com.nexfile.app.ui.components.Glass
import com.nexfile.app.ui.components.GlassCard
import com.nexfile.app.ui.components.NexTextField
import com.nexfile.app.ui.components.TypeIcon
import com.nexfile.app.ui.theme.NexColors
import java.io.File

sealed interface FileDialog {
    data class Rename(val file: File) : FileDialog
    data class Details(val item: FileItem) : FileDialog
    data object NewFolder : FileDialog
    data object NewFile : FileDialog
    data object CreateMenu : FileDialog
}

private val DialogBg = Color(0xFF10182B)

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
    onInfo: () -> Unit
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
            ActionItem(Icons.Rounded.ContentCopy, "Copy", onCopy)
            ActionItem(Icons.Rounded.ContentCut, "Cut", onCut)
            ActionItem(Icons.Rounded.DeleteOutline, "Delete", onDelete, tint = NexColors.Red)
            ActionItem(Icons.Rounded.Archive, "Zip", onZip)
            if (single && onlyItem != null && FileRepository.isZip(onlyItem.file)) {
                ActionItem(Icons.Rounded.Unarchive, "Extract", onExtract)
            }
            if (single && onlyItem != null && !onlyItem.isDirectory) {
                ActionItem(Icons.Rounded.Share, "Share", onShare)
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
        shape = RoundedCornerShape(28.dp),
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
fun DetailsDialog(item: FileItem, onDismiss: () -> Unit, onExtract: (() -> Unit)?) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = DialogBg,
        shape = RoundedCornerShape(28.dp),
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                TypeIcon(item.name, item.isDirectory, boxSize = 40.dp, iconSize = 22.dp)
                Spacer(Modifier.width(10.dp))
                Text("Details", color = NexColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 18.sp)
            }
        },
        text = {
            Column {
                DetailRow("Name", item.name)
                DetailRow("Location", item.file.parentFile?.absolutePath ?: "-")
                if (item.isDirectory) {
                    DetailRow("Type", "Folder")
                    DetailRow("Items", if (item.childCount >= 0) item.childCount.toString() else "Unknown")
                } else {
                    DetailRow("Size", FileRepository.formatSize(item.size))
                    DetailRow("Type", FileRepository.mimeType(item.file))
                }
                DetailRow("Modified", FileRepository.formatDate(item.lastModified))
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
fun DetailRow(label: String, value: String) {
    Column(Modifier.padding(vertical = 5.dp)) {
        Text(label, color = NexColors.TextSecondary, fontSize = 11.sp, fontWeight = FontWeight.Medium)
        Text(value, color = NexColors.TextPrimary, fontSize = 13.sp, lineHeight = 18.sp)
    }
}
