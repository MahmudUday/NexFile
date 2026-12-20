package com.nexfile.app.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DonutLarge
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.nexfile.app.data.Prefs
import com.nexfile.app.data.UpdateCheck
import com.nexfile.app.data.UpdateInfo
import com.nexfile.app.data.UpdateManager
import com.nexfile.app.ui.BrowserUiState
import com.nexfile.app.ui.FilesViewModel
import com.nexfile.app.ui.components.Glass
import com.nexfile.app.ui.components.NexBackground
import com.nexfile.app.ui.theme.NexColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

private data class RootView(val mode: Int, val file: File?)

private data class TabItem(val label: String, val icon: ImageVector, val tint: Color)

@Composable
fun NexFileRoot() {
    val vm: FilesViewModel = viewModel()
    val state by vm.state.collectAsState()
    val editor = state.editorFile
    val viewer = state.viewerFile
    val target = when {
        editor != null -> RootView(1, editor)
        viewer != null -> RootView(2, viewer)
        else -> RootView(0, null)
    }
    // Check for a new build every time the app opens, and show an update prompt when one is ready.
    val context = LocalContext.current
    var updateInfo by remember { mutableStateOf<UpdateInfo?>(null) }
    LaunchedEffect(Unit) {
        if (!Prefs(context).autoUpdateCheck) return@LaunchedEffect
        val result = withContext(Dispatchers.IO) { UpdateManager.check() }
        if (result is UpdateCheck.Available) {
            updateInfo = result.info
            try {
                UpdateManager.notifyUpdate(context, result.info)
            } catch (_: Exception) {
            }
        }
    }
    NexBackground {
        AnimatedContent(
            targetState = target,
            transitionSpec = {
                (fadeIn(tween(280)) + scaleIn(initialScale = 0.97f, animationSpec = tween(300))) togetherWith fadeOut(tween(180))
            },
            label = "rootView"
        ) { t ->
            when (t.mode) {
                1 -> EditorScreen(
                    file = t.file ?: return@AnimatedContent,
                    onClose = vm::closeEditor,
                    onRename = vm::renameOpenFile
                )
                2 -> ViewerScreen(
                    file = t.file ?: return@AnimatedContent,
                    keepScreenOn = state.keepScreenOn,
                    autoPlayNext = state.autoPlayNext,
                    onClose = vm::closeViewer,
                    forcedKind = state.viewerForcedKind
                )
                else -> MainTabs(vm, state)
            }
        }
        updateInfo?.let { info ->
            UpdatePromptDialog(info = info, onDismiss = { updateInfo = null })
        }
    }
}

@Composable
private fun MainTabs(vm: FilesViewModel, state: BrowserUiState) {
    var tab by rememberSaveable { mutableIntStateOf(0) }
    Scaffold(
        containerColor = Color.Transparent,
        bottomBar = { NexBottomBar(selected = tab, onSelect = { tab = it }) }
    ) { inner ->
        Box(Modifier.fillMaxSize().padding(inner)) {
            AnimatedContent(
                targetState = tab,
                transitionSpec = {
                    val dir = if (targetState > initialState) 1 else -1
                    (fadeIn(tween(260)) + slideInHorizontally(tween(360)) { dir * it / 10 }) togetherWith
                        (fadeOut(tween(160)) + slideOutHorizontally(tween(220)) { -dir * it / 14 })
                },
                label = "tabContent"
            ) { t ->
                when (t) {
                    0 -> FilesTab(vm)
                    1 -> ToolsTab(vm)
                    2 -> AnalyzerTab(vm)
                    3 -> TrashTab()
                    4 -> SettingsTab(vm)
                }
            }
        }
    }
}

/** Floating liquid-glass navigation bar. Every icon stays visible; the active one sits on a glowing glass pill. */
@Composable
private fun NexBottomBar(selected: Int, onSelect: (Int) -> Unit) {
    val tabs = remember {
        listOf(
            TabItem("Files", Icons.Rounded.Folder, NexColors.Blue),
            TabItem("Tools", Icons.Rounded.Build, NexColors.Sky),
            TabItem("Analyze", Icons.Rounded.DonutLarge, NexColors.Lavender),
            TabItem("Trash", Icons.Rounded.DeleteOutline, NexColors.Indigo),
            TabItem("Settings", Icons.Rounded.Settings, Color.White)
        )
    }
    val barShape = RoundedCornerShape(32.dp)
    Box(
        Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(start = 12.dp, end = 12.dp, bottom = 10.dp, top = 2.dp)
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .shadow(26.dp, barShape, clip = false, ambientColor = Color.Black, spotColor = Color.Black)
                .clip(barShape)
                .background(Color.Black.copy(alpha = 0.42f))
                .background(Glass.fill)
                .border(1.dp, Glass.border, barShape)
                .padding(horizontal = 6.dp, vertical = 7.dp),
            horizontalArrangement = Arrangement.spacedBy(2.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            tabs.forEachIndexed { index, item ->
                val isSelected = index == selected
                val tint by animateColorAsState(
                    targetValue = if (isSelected) item.tint else NexColors.TextSecondary.copy(alpha = 0.92f),
                    animationSpec = tween(220),
                    label = "navTint"
                )
                val iconScale by animateFloatAsState(
                    targetValue = if (isSelected) 1.12f else 1f,
                    animationSpec = spring(dampingRatio = 0.45f, stiffness = Spring.StiffnessMediumLow),
                    label = "navScale"
                )
                val pillAlpha by animateFloatAsState(
                    targetValue = if (isSelected) 1f else 0f,
                    animationSpec = tween(240),
                    label = "navPillAlpha"
                )
                val lift by animateDpAsState(
                    targetValue = if (isSelected) (-1).dp else 0.dp,
                    animationSpec = spring(dampingRatio = 0.6f, stiffness = Spring.StiffnessMediumLow),
                    label = "navLift"
                )
                Column(
                    Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(22.dp))
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = ripple(color = item.tint.copy(alpha = 0.5f)),
                            onClick = { onSelect(index) }
                        )
                        .padding(vertical = 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    // Icon layer: always drawn; the glowing pill behind it fades in only when selected.
                    Box(
                        Modifier
                            .graphicsLayer { translationY = lift.toPx() }
                            .size(width = 56.dp, height = 32.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            Modifier
                                .matchParentSize()
                                .graphicsLayer { alpha = pillAlpha }
                                .clip(RoundedCornerShape(50))
                                .background(Color.Black.copy(alpha = 0.16f))
                                .background(item.tint.copy(alpha = 0.24f))
                                .background(Glass.fillFor(item.tint))
                                .border(1.dp, Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.55f), item.tint.copy(alpha = 0.40f))), RoundedCornerShape(50))
                        )
                        Box(
                            Modifier
                                .size(4.dp)
                                .graphicsLayer { alpha = pillAlpha }
                                .clip(RoundedCornerShape(50))
                                .background(item.tint)
                                .align(Alignment.TopCenter)
                        )
                        Icon(
                            imageVector = item.icon,
                            contentDescription = item.label,
                            tint = tint,
                            modifier = Modifier
                                .size(22.dp)
                                .graphicsLayer {
                                    scaleX = iconScale
                                    scaleY = iconScale
                                }
                        )
                    }
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = item.label,
                        color = tint,
                        fontSize = 10.sp,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Clip
                    )
                }
            }
        }
    }
}
