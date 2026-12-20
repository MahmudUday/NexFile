package com.nexfile.app.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.NewReleases
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.nexfile.app.BuildConfig
import com.nexfile.app.data.UpdateInfo
import com.nexfile.app.data.UpdateManager
import com.nexfile.app.ui.components.NexButton
import com.nexfile.app.ui.theme.NexColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val CARD_BG = 0xFF07090F

/** Splits the release notes into clean changelog lines for the update prompt. */
private fun changelogLines(notes: String): List<String> {
    val raw = notes.lines().map { it.trim() }.filter { it.isNotEmpty() }
    val lines = mutableListOf<String>()
    for (line in raw) {
        val clean = line.trimStart('-', '•', '*', '·').trim()
        if (clean.isEmpty()) continue
        // Skip pure headings such as "What's new in 1.7.0:"
        if (clean.endsWith(":") && clean.length < 48) continue
        // A single-line summary "New in 1.7.0: a, b and c" is split into bullets
        val head = clean.substringBefore(": ", "")
        if (raw.size == 1 && clean.contains(": ") && (head.startsWith("New in", true) || head.startsWith("What", true))) {
            clean.substringAfter(": ").split("; ").map { it.trim() }.filter { it.isNotEmpty() }.forEach { lines.add(it) }
        } else {
            lines.add(clean)
        }
    }
    return lines.take(8)
}

/**
 * Premium update prompt shown when the app opens and a newer build is on GitHub Releases.
 * Shows the version number and changelog. "Update now" downloads the APK and opens the
 * system installer without leaving the app.
 */
@Composable
fun UpdatePromptDialog(info: UpdateInfo, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var progress by remember { mutableIntStateOf(-1) }
    var error by remember { mutableStateOf<String?>(null) }
    var shown by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { shown = true }

    fun startUpdate() {
        if (progress >= 0) return
        error = null
        val existing = UpdateManager.existingDownload(context)
        if (existing != null) {
            val err = UpdateManager.install(context, existing)
            if (err != null) error = err
            return
        }
        progress = 0
        scope.launch {
            try {
                val file = withContext(Dispatchers.IO) {
                    UpdateManager.download(context, info.apkUrl) { p -> progress = p }
                }
                progress = -1
                val err = UpdateManager.install(context, file)
                if (err != null) error = err
            } catch (e: Exception) {
                progress = -1
                error = e.message ?: "Download failed"
            }
        }
    }

    val lines = remember(info.notes) { changelogLines(info.notes) }
    val cardShape = RoundedCornerShape(30.dp)
    val pulse = rememberInfiniteTransition(label = "updatePulse")
    val glowAlpha by pulse.animateFloat(
        initialValue = 0.55f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1700), RepeatMode.Reverse),
        label = "updateGlow"
    )
    val barFraction by animateFloatAsState(
        targetValue = if (progress >= 0) progress.coerceIn(0, 100) / 100f else 0f,
        animationSpec = tween(260),
        label = "updateBar"
    )

    Dialog(
        onDismissRequest = { if (progress < 0) onDismiss() },
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            dismissOnBackPress = progress < 0,
            dismissOnClickOutside = progress < 0
        )
    ) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            // Dim scrim, fades in with the dialog
            AnimatedVisibility(visible = shown, enter = fadeIn(tween(240)), exit = fadeOut(tween(160))) {
                Box(
                    Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.80f))
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) { if (progress < 0) onDismiss() }
                )
            }
            AnimatedVisibility(
                visible = shown,
                enter = fadeIn(tween(260)) +
                    scaleIn(initialScale = 0.90f, animationSpec = spring(dampingRatio = 0.72f, stiffness = 300f)) +
                    slideInVertically(spring(dampingRatio = 0.78f, stiffness = 300f)) { it / 12 },
                exit = fadeOut(tween(140)) + scaleOut(targetScale = 0.95f, animationSpec = tween(180))
            ) {
                Column(
                    Modifier
                        .padding(horizontal = 18.dp)
                        .fillMaxWidth()
                        .widthIn(max = 430.dp)
                        .clip(cardShape)
                        .background(
                            Brush.verticalGradient(
                                listOf(Color(0xFF0C1124), Color(CARD_BG), Color(0xFF04050A))
                            )
                        )
                        .border(
                            1.dp,
                            Brush.verticalGradient(
                                listOf(
                                    NexColors.Sky.copy(alpha = 0.55f),
                                    Color.White.copy(alpha = 0.08f),
                                    NexColors.Indigo.copy(alpha = 0.40f)
                                )
                            ),
                            cardShape
                        )
                        .padding(horizontal = 20.dp, vertical = 22.dp)
                ) {
                    // Top glow strip
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .height(1.dp)
                            .background(
                                Brush.horizontalGradient(
                                    listOf(Color.Transparent, NexColors.Sky.copy(alpha = 0.8f), Color.Transparent)
                                )
                            )
                    )
                    Spacer(Modifier.height(16.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(contentAlignment = Alignment.Center) {
                            // Soft pulsing glow behind the badge
                            Box(
                                Modifier
                                    .size(64.dp)
                                    .background(
                                        Brush.radialGradient(
                                            listOf(NexColors.Mint.copy(alpha = 0.35f * glowAlpha), Color.Transparent)
                                        ),
                                        CircleShape
                                    )
                            )
                            Box(
                                Modifier
                                    .size(48.dp)
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(Brush.linearGradient(listOf(Color(0xFF2F45B8), Color(0xFF6E8BFF))))
                                    .border(
                                        1.dp,
                                        Color.White.copy(alpha = 0.28f),
                                        RoundedCornerShape(16.dp)
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    Icons.Rounded.NewReleases,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(24.dp)
                                )
                            }
                        }
                        Spacer(Modifier.width(14.dp))
                        Column(Modifier.weight(1f)) {
                            Text(
                                "Update available",
                                color = NexColors.TextPrimary,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 19.sp,
                                letterSpacing = 0.1.sp
                            )
                            Spacer(Modifier.height(3.dp))
                            Text(
                                "NexFile ${info.versionName} · build ${info.build}",
                                color = NexColors.Sky,
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                    Spacer(Modifier.height(18.dp))
                    // Version strip: installed -> new
                    Row(
                        Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Column(
                            Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(14.dp))
                                .background(Color.White.copy(alpha = 0.035f))
                                .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(14.dp))
                                .padding(horizontal = 12.dp, vertical = 9.dp)
                        ) {
                            Text("INSTALLED", color = NexColors.TextSecondary, fontSize = 9.5.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                            Spacer(Modifier.height(2.dp))
                            Text("Build ${BuildConfig.VERSION_CODE}", color = NexColors.TextPrimary, fontSize = 13.5.sp, fontWeight = FontWeight.Bold)
                        }
                        Text("→", color = NexColors.Sky, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                        Column(
                            Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(14.dp))
                                .background(NexColors.Mint.copy(alpha = 0.12f))
                                .border(1.dp, NexColors.Mint.copy(alpha = 0.42f), RoundedCornerShape(14.dp))
                                .padding(horizontal = 12.dp, vertical = 9.dp)
                        ) {
                            Text("NEW", color = NexColors.Sky, fontSize = 9.5.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                            Spacer(Modifier.height(2.dp))
                            Text("v${info.versionName} · ${info.build}", color = NexColors.TextPrimary, fontSize = 13.5.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                    if (lines.isNotEmpty()) {
                        Spacer(Modifier.height(18.dp))
                        Text(
                            "WHAT'S NEW",
                            color = NexColors.TextSecondary,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.3.sp
                        )
                        Spacer(Modifier.height(9.dp))
                        Column(
                            Modifier
                                .fillMaxWidth()
                                .heightIn(max = 208.dp)
                                .verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            lines.forEach { line ->
                                Row(verticalAlignment = Alignment.Top) {
                                    Box(
                                        Modifier
                                            .padding(top = 6.dp)
                                            .size(5.dp)
                                            .clip(CircleShape)
                                            .background(NexColors.Mint)
                                    )
                                    Spacer(Modifier.width(10.dp))
                                    Text(
                                        line,
                                        color = NexColors.TextPrimary.copy(alpha = 0.92f),
                                        fontSize = 12.5.sp,
                                        lineHeight = 18.sp
                                    )
                                }
                            }
                        }
                    }
                    if (error != null) {
                        Spacer(Modifier.height(12.dp))
                        Text(
                            error ?: "",
                            color = NexColors.Amber,
                            fontSize = 12.5.sp,
                            lineHeight = 17.sp
                        )
                    }
                    Spacer(Modifier.height(18.dp))
                    if (progress >= 0) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                "Downloading update",
                                color = NexColors.TextPrimary,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                "$progress%",
                                color = NexColors.Sky,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Spacer(Modifier.height(9.dp))
                        Box(
                            Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .clip(RoundedCornerShape(50))
                                .background(Color.White.copy(alpha = 0.08f))
                        ) {
                            Box(
                                Modifier
                                    .fillMaxWidth(barFraction)
                                    .fillMaxHeight()
                                    .clip(RoundedCornerShape(50))
                                    .background(NexColors.iridescent)
                            )
                        }
                        Spacer(Modifier.height(8.dp))
                        Text(
                            "NexFile ${info.versionName}.apk · GitHub Releases",
                            color = NexColors.TextSecondary,
                            fontSize = 11.5.sp
                        )
                    } else {
                        NexButton(
                            text = if (UpdateManager.existingDownload(context) != null) "Install update" else "Update now",
                            onClick = { startUpdate() },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    Text(
                        "Your files, settings and app data stay as they are.",
                        color = NexColors.TextSecondary.copy(alpha = 0.85f),
                        fontSize = 11.5.sp,
                        lineHeight = 16.sp,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (progress < 0) {
                        Spacer(Modifier.height(2.dp))
                        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                            TextButton(onClick = onDismiss) {
                                Text("Later", color = NexColors.TextSecondary, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }
            }
        }
    }
}
