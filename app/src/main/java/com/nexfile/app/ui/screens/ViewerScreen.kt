package com.nexfile.app.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nexfile.app.data.FileRepository
import com.nexfile.app.data.ViewerKind
import com.nexfile.app.ui.components.GlassIconButton
import com.nexfile.app.ui.components.NexButton
import com.nexfile.app.ui.theme.NexColors
import java.io.File

/** Built-in viewer for images, videos, music and PDF files. */
@Composable
fun ViewerScreen(
    file: File,
    keepScreenOn: Boolean,
    autoPlayNext: Boolean,
    onClose: () -> Unit
) {
    val context = LocalContext.current
    val view = LocalView.current

    DisposableEffect(keepScreenOn) {
        if (keepScreenOn) view.keepScreenOn = true
        onDispose { view.keepScreenOn = false }
    }
    BackHandler(onBack = onClose)

    val kind = remember(file.absolutePath) { FileRepository.viewerKind(file) }
    val subtitle = when (kind) {
        ViewerKind.IMAGE -> "Image"
        ViewerKind.VIDEO -> "Video"
        ViewerKind.AUDIO -> "Music"
        ViewerKind.PDF -> "PDF document"
        null -> "File"
    }

    Column(
        Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .padding(start = 14.dp, end = 14.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            GlassIconButton(
                icon = Icons.AutoMirrored.Rounded.ArrowBack,
                contentDescription = "Back",
                onClick = onClose
            )
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    file.name,
                    color = NexColors.TextPrimary,
                    fontSize = 15.5.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(subtitle, color = NexColors.TextSecondary, fontSize = 11.5.sp)
            }
            GlassIconButton(
                icon = Icons.Rounded.Share,
                contentDescription = "Share",
                onClick = { FileRepository.shareFile(context, file) },
                tint = NexColors.TextSecondary
            )
            Spacer(Modifier.width(8.dp))
            GlassIconButton(
                icon = Icons.AutoMirrored.Rounded.OpenInNew,
                contentDescription = "Open with another app",
                onClick = { FileRepository.openFile(context, file) },
                tint = NexColors.TextSecondary
            )
        }

        Box(
            Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 10.dp)
        ) {
            when (kind) {
                ViewerKind.IMAGE -> ImageViewer(file)
                ViewerKind.VIDEO -> VideoViewer(file)
                ViewerKind.AUDIO -> AudioViewer(file, autoPlayNext)
                ViewerKind.PDF -> PdfViewer(file)
                null -> ViewerFallback("This file type has no built-in viewer.", file)
            }
        }
    }
}

/** Friendly message with a fallback button when built-in preview fails. */
@Composable
fun ViewerFallback(message: String, file: File) {
    val context = LocalContext.current
    Column(
        Modifier.fillMaxSize().padding(28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = androidx.compose.foundation.layout.Arrangement.Center
    ) {
        Box(
            Modifier
                .clip(RoundedCornerShape(22.dp))
                .background(Brush.verticalGradient(listOf(NexColors.Surface2, NexColors.Surface)))
                .padding(horizontal = 20.dp, vertical = 14.dp)
        ) {
            Text(
                message,
                color = NexColors.TextSecondary,
                fontSize = 14.sp,
                textAlign = TextAlign.Center,
                lineHeight = 20.sp
            )
        }
        Spacer(Modifier.height(18.dp))
        NexButton(
            text = "Open with another app",
            onClick = { FileRepository.openFile(context, file) },
            modifier = Modifier.fillMaxWidth()
        )
    }
}
