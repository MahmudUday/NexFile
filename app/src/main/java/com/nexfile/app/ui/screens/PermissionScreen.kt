package com.nexfile.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DriveFileRenameOutline
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nexfile.app.ui.components.NexButton
import com.nexfile.app.ui.theme.NexColors

@Composable
fun PermissionScreen(onGrant: () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(NexColors.BgGlow, NexColors.Bg, NexColors.Bg)))
            .systemBarsPadding()
            .padding(horizontal = 28.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
            Box(
                Modifier
                    .size(96.dp)
                    .clip(RoundedCornerShape(28.dp))
                    .background(NexColors.accentGradient),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Rounded.Folder, contentDescription = null, tint = Color.White, modifier = Modifier.size(52.dp))
            }
            Spacer(Modifier.height(22.dp))
            Text(
                "NexFile",
                style = TextStyle(
                    fontSize = 34.sp,
                    fontWeight = FontWeight.ExtraBold,
                    brush = NexColors.textGradient,
                    letterSpacing = 0.5.sp
                )
            )
            Spacer(Modifier.height(8.dp))
            Text("Your files, in your hands.", color = NexColors.TextSecondary, fontSize = 14.sp)
            Spacer(Modifier.height(28.dp))
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = NexColors.Surface.copy(alpha = 0.9f),
                border = BorderStroke(1.dp, NexColors.Outline.copy(alpha = 0.7f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(Modifier.padding(18.dp)) {
                    PermissionPoint(
                        icon = Icons.Rounded.FolderOpen,
                        title = "Browse every folder",
                        subtitle = "Open files from internal storage, Downloads, images and more."
                    )
                    Spacer(Modifier.height(14.dp))
                    PermissionPoint(
                        icon = Icons.Rounded.DriveFileRenameOutline,
                        title = "Manage your files",
                        subtitle = "Copy, move, rename, zip, delete and restore files."
                    )
                    Spacer(Modifier.height(14.dp))
                    PermissionPoint(
                        icon = Icons.Rounded.WifiOff,
                        title = "Works offline",
                        subtitle = "No internet permission. Nothing leaves your phone."
                    )
                }
            }
            Spacer(Modifier.height(26.dp))
            NexButton(text = "Allow file access", onClick = onGrant, modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(12.dp))
            Text(
                "Android will ask you to allow \"All files access\" for NexFile. You can change this later in Settings.",
                color = NexColors.TextSecondary,
                fontSize = 12.sp,
                textAlign = TextAlign.Center,
                lineHeight = 17.sp
            )
        }
    }
}

@Composable
private fun PermissionPoint(icon: ImageVector, title: String, subtitle: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier.size(40.dp).clip(RoundedCornerShape(12.dp)).background(NexColors.accentGradientSoft),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = null, tint = NexColors.Mint, modifier = Modifier.size(21.dp))
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(title, color = NexColors.TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            Text(subtitle, color = NexColors.TextSecondary, fontSize = 12.sp, lineHeight = 16.sp)
        }
    }
}
