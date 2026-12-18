package com.nexfile.app.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.DriveFileRenameOutline
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nexfile.app.ui.components.Glass
import com.nexfile.app.ui.components.GlassCard
import com.nexfile.app.ui.components.NexBackground
import com.nexfile.app.ui.components.NexButton
import com.nexfile.app.ui.theme.NexColors

@Composable
fun PermissionScreen(onGrant: () -> Unit) {
    var shown by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { shown = true }
    NexBackground {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .padding(horizontal = 26.dp),
            contentAlignment = Alignment.Center
        ) {
            AnimatedVisibility(
                visible = shown,
                enter = fadeIn(tween(420)) + slideInVertically(tween(520)) { it / 8 } + scaleIn(initialScale = 0.94f, animationSpec = spring(dampingRatio = 0.75f, stiffness = Spring.StiffnessLow))
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                    val logoShape = RoundedCornerShape(30.dp)
                    Box(
                        Modifier
                            .size(100.dp)
                            .clip(logoShape)
                            .background(NexColors.accentGradient)
                            .border(1.dp, Color.White.copy(alpha = 0.5f), logoShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Rounded.Folder, contentDescription = null, tint = Color.White, modifier = Modifier.size(54.dp))
                    }
                    Spacer(Modifier.height(22.dp))
                    Text(
                        "NexFile",
                        style = TextStyle(
                            fontSize = 36.sp,
                            fontWeight = FontWeight.ExtraBold,
                            brush = NexColors.textGradient,
                            letterSpacing = 0.5.sp
                        )
                    )
                    Spacer(Modifier.height(8.dp))
                    Text("Your files, in your hands.", color = NexColors.TextSecondary, fontSize = 14.sp)
                    Spacer(Modifier.height(26.dp))
                    GlassCard(shape = RoundedCornerShape(28.dp), modifier = Modifier.fillMaxWidth()) {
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
                                icon = Icons.Rounded.AutoAwesome,
                                title = "Built-in viewers",
                                subtitle = "Photos, videos, music and PDFs open right inside NexFile."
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
    }
}

@Composable
private fun PermissionPoint(icon: ImageVector, title: String, subtitle: String) {
    val shape = RoundedCornerShape(14.dp)
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier
                .size(42.dp)
                .clip(shape)
                .background(NexColors.accentGradientSoft)
                .border(1.dp, Glass.borderFor(NexColors.Mint), shape),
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
