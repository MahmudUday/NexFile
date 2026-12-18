package com.nexfile.app.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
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
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DonutLarge
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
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
import androidx.lifecycle.viewmodel.compose.viewModel
import com.nexfile.app.data.StartTab
import com.nexfile.app.ui.BrowserUiState
import com.nexfile.app.ui.FilesViewModel
import com.nexfile.app.ui.components.Glass
import com.nexfile.app.ui.components.NexBackground
import com.nexfile.app.ui.theme.NexColors
import java.io.File

private data class RootView(val mode: Int, val file: File?)

private data class TabItem(val label: String, val icon: ImageVector)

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
                    onClose = vm::closeViewer
                )
                else -> MainTabs(vm, state)
            }
        }
    }
}

@Composable
private fun MainTabs(vm: FilesViewModel, state: BrowserUiState) {
    var tab by rememberSaveable {
        mutableIntStateOf(if (state.startTab == StartTab.RECENTS) 1 else 0)
    }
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
                    1 -> RecentsTab(vm)
                    2 -> AnalyzerTab(vm)
                    3 -> TrashTab()
                    4 -> SettingsTab(vm)
                }
            }
        }
    }
}

@Composable
private fun NexBottomBar(selected: Int, onSelect: (Int) -> Unit) {
    val tabs = remember {
        listOf(
            TabItem("Files", Icons.Rounded.Folder),
            TabItem("Recents", Icons.Rounded.History),
            TabItem("Analyze", Icons.Rounded.DonutLarge),
            TabItem("Trash", Icons.Rounded.DeleteOutline),
            TabItem("Settings", Icons.Rounded.Settings)
        )
    }
    val barShape = RoundedCornerShape(30.dp)
    Box(
        Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(start = 12.dp, end = 12.dp, bottom = 10.dp, top = 2.dp)
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .clip(barShape)
                .background(Color.White.copy(alpha = 0.045f))
                .background(Glass.fill)
                .border(1.dp, Glass.border, barShape)
                .padding(horizontal = 5.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            tabs.forEachIndexed { index, item ->
                val isSelected = index == selected
                val tint by animateColorAsState(
                    targetValue = if (isSelected) NexColors.Mint else NexColors.TextSecondary,
                    animationSpec = tween(220),
                    label = "navTint"
                )
                val iconScale by animateFloatAsState(
                    targetValue = if (isSelected) 1.16f else 1f,
                    animationSpec = spring(dampingRatio = 0.45f, stiffness = Spring.StiffnessMediumLow),
                    label = "navScale"
                )
                val pillAlpha by animateFloatAsState(
                    targetValue = if (isSelected) 1f else 0f,
                    animationSpec = tween(260),
                    label = "navPill"
                )
                Column(
                    Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(20.dp))
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = ripple(color = NexColors.Mint),
                            onClick = { onSelect(index) }
                        )
                        .padding(vertical = 5.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(
                        Modifier
                            .graphicsLayer { alpha = pillAlpha }
                            .clip(RoundedCornerShape(50))
                            .background(NexColors.accentGradientSoft)
                            .border(1.dp, NexColors.Mint.copy(alpha = 0.30f), RoundedCornerShape(50))
                            .padding(horizontal = 15.dp, vertical = 5.dp)
                    ) {
                        Icon(
                            item.icon,
                            contentDescription = item.label,
                            tint = if (pillAlpha > 0.5f) NexColors.Mint else NexColors.TextSecondary,
                            modifier = Modifier.size(21.dp).graphicsLayer { scaleX = iconScale; scaleY = iconScale }
                        )
                    }
                    Spacer(Modifier.height(3.dp))
                    Text(
                        item.label,
                        color = tint,
                        fontSize = 10.sp,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                    )
                }
            }
        }
    }
}
