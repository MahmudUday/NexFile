package com.nexfile.app.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Android
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.InsertDriveFile
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nexfile.app.data.FileCategory
import com.nexfile.app.data.FileRepository
import com.nexfile.app.ui.theme.NexColors
import java.io.File
import java.util.Locale

fun visualFor(name: String, isDirectory: Boolean, file: File? = null): Pair<ImageVector, Color> {
    if (isDirectory) return Icons.Rounded.Folder to NexColors.Mint
    val category = if (file != null) FileRepository.categoryOf(file) else FileRepository.categoryOf(name, false)
    return when (category) {
        FileCategory.IMAGES -> Icons.Rounded.Image to NexColors.Pink
        FileCategory.VIDEOS -> Icons.Rounded.Movie to NexColors.Violet
        FileCategory.AUDIO -> Icons.Rounded.MusicNote to NexColors.Amber
        FileCategory.DOCUMENTS -> {
            val ext = if (file != null) FileRepository.effectiveExtension(file) else name.substringAfterLast('.', "").lowercase(Locale.US)
            if (ext == "pdf") Icons.Rounded.PictureAsPdf to NexColors.Sky else Icons.Rounded.Description to NexColors.Blue
        }
        FileCategory.ARCHIVES -> Icons.Rounded.Archive to NexColors.Orange
        FileCategory.APKS -> Icons.Rounded.Android to NexColors.Green
        FileCategory.CODE -> Icons.Rounded.Code to NexColors.Cyan
        FileCategory.OTHER -> Icons.Rounded.InsertDriveFile to NexColors.TextSecondary
    }
}

fun colorForCategory(category: FileCategory): Color {
    return when (category) {
        FileCategory.IMAGES -> NexColors.Pink
        FileCategory.VIDEOS -> NexColors.Violet
        FileCategory.AUDIO -> NexColors.Amber
        FileCategory.DOCUMENTS -> NexColors.Blue
        FileCategory.ARCHIVES -> NexColors.Orange
        FileCategory.APKS -> NexColors.Green
        FileCategory.CODE -> NexColors.Cyan
        FileCategory.OTHER -> NexColors.TextSecondary
    }
}

fun iconForCategory(category: FileCategory): ImageVector {
    return when (category) {
        FileCategory.IMAGES -> Icons.Rounded.Image
        FileCategory.VIDEOS -> Icons.Rounded.Movie
        FileCategory.AUDIO -> Icons.Rounded.MusicNote
        FileCategory.DOCUMENTS -> Icons.Rounded.Description
        FileCategory.ARCHIVES -> Icons.Rounded.Archive
        FileCategory.APKS -> Icons.Rounded.Android
        FileCategory.CODE -> Icons.Rounded.Code
        FileCategory.OTHER -> Icons.Rounded.InsertDriveFile
    }
}

/** Frosted glass icon badge for a file type. */
@Composable
fun TypeIcon(
    name: String,
    isDirectory: Boolean,
    modifier: Modifier = Modifier,
    boxSize: Dp = 46.dp,
    iconSize: Dp = 24.dp,
    tintOverride: Color? = null,
    file: File? = null
) {
    val (icon, baseColor) = visualFor(name, isDirectory, file)
    val color = tintOverride ?: baseColor
    val shape = RoundedCornerShape(boxSize * 0.34f)
    Box(
        modifier = modifier
            .size(boxSize)
            .clip(shape)
            .background(Brush.linearGradient(listOf(color.copy(alpha = 0.30f), color.copy(alpha = 0.08f), Color.White.copy(alpha = 0.04f))))
            .border(1.dp, Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.40f), color.copy(alpha = 0.18f))), shape),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(iconSize))
    }
}

@Composable
fun NexTextField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    singleLine: Boolean = true,
    leading: (@Composable () -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
    imeAction: ImeAction = ImeAction.Done,
    onImeAction: (() -> Unit)? = null,
    autoFocus: Boolean = false
) {
    val focusRequester = remember { FocusRequester() }
    LaunchedEffect(autoFocus) {
        if (autoFocus) {
            try {
                focusRequester.requestFocus()
            } catch (_: Exception) {
            }
        }
    }
    val action = { onImeAction?.invoke() }
    val shape = RoundedCornerShape(16.dp)
    BasicTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier.focusRequester(focusRequester),
        singleLine = singleLine,
        textStyle = TextStyle(color = NexColors.TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.Medium),
        cursorBrush = SolidColor(NexColors.Mint),
        keyboardOptions = KeyboardOptions(imeAction = imeAction),
        keyboardActions = KeyboardActions(onDone = { action() }, onSearch = { action() }, onGo = { action() }, onSend = { action() }),
        decorationBox = { inner ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(shape)
                    .background(Glass.fill)
                    .border(1.dp, Glass.border, shape)
                    .padding(horizontal = 13.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (leading != null) {
                    leading()
                    Spacer(Modifier.width(8.dp))
                }
                Box(Modifier.weight(1f)) {
                    if (value.isEmpty()) {
                        Text(
                            placeholder,
                            color = NexColors.TextSecondary.copy(alpha = 0.75f),
                            fontSize = 15.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    inner()
                }
                if (trailing != null) {
                    Spacer(Modifier.width(8.dp))
                    trailing()
                }
            }
        }
    )
}

@Composable
fun ChoiceChip(
    label: String,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val shape = RoundedCornerShape(50)
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.93f else 1f,
        animationSpec = spring(dampingRatio = 0.55f, stiffness = Spring.StiffnessMedium),
        label = "chipPress"
    )
    val bg by animateColorAsState(
        targetValue = if (selected) NexColors.Mint.copy(alpha = 0.20f) else Color.White.copy(alpha = 0.06f),
        label = "chipBg"
    )
    val border by animateColorAsState(
        targetValue = if (selected) NexColors.Mint.copy(alpha = 0.85f) else Color.White.copy(alpha = 0.20f),
        label = "chipBorder"
    )
    val textColor by animateColorAsState(
        targetValue = if (selected) NexColors.Mint else NexColors.TextSecondary,
        label = "chipText"
    )
    Box(
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(shape)
            .background(bg)
            .border(1.dp, border, shape)
            .clickable(
                interactionSource = interaction,
                indication = ripple(color = NexColors.Mint),
                onClick = onClick
            )
            .padding(horizontal = 15.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            label,
            color = textColor,
            fontSize = 13.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
        )
    }
}
