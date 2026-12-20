package com.nexfile.app.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.LifecycleOwner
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
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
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
    // Check for a new build every time the app opens or comes back to the foreground.
    // The status-bar notification stays while a build is waiting; the in-app prompt is
    // shown once per build, until the user taps "Later".
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var updateInfo by remember { mutableStateOf<UpdateInfo?>(null) }
    var dismissedBuild by rememberSaveable { mutableIntStateOf(-1) }
    var foregroundTick by remember { mutableIntStateOf(0) }
    DisposableEffect(context) {
        val owner = context as? LifecycleOwner
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_START) foregroundTick++
        }
        owner?.lifecycle?.addObserver(observer)
        onDispose { owner?.lifecycle?.removeObserver(observer) }
    }
    LaunchedEffect(foregroundTick) {
        if (!Prefs(context).autoUpdateCheck) return@LaunchedEffect
        scope.launch {
            val result = withContext(Dispatchers.IO) { UpdateManager.check() }
            when (result) {
                is UpdateCheck.Available -> {
                    withContext(Dispatchers.IO) { UpdateManager.notifyUpdate(context, result.info) }
                    if (result.info.build > dismissedBuild) updateInfo = result.info
                }
                UpdateCheck.UpToDate -> withContext(Dispatchers.IO) { UpdateManager.cancelNotification(context) }
                is UpdateCheck.Failed -> Unit
            }
        }
    }
    NexBackground {
        AnimatedContent(
            targetState = target,
            transitionSpec = {
                val opening = targetState.mode != 0
                if (opening) {
                    (fadeIn(tween(320, easing = FastOutSlowInEasing)) +
                        slideInVertically(tween(400, easing = FastOutSlowInEasing)) { it / 16 } +
                        scaleIn(initialScale = 0.965f, animationSpec = tween(400, easing = FastOutSlowInEasing))) togetherWith
                        (fadeOut(tween(200, easing = FastOutLinearInEasing)) +
                            scaleOut(targetScale = 0.985f, animationSpec = tween(240)))
                } else {
                    (fadeIn(tween(300, easing = FastOutSlowInEasing)) +
                        scaleIn(initialScale = 0.985f, animationSpec = tween(340, easing = FastOutSlowInEasing))) togetherWith
                        (fadeOut(tween(200, easing = FastOutLinearInEasing)) +
                            scaleOut(targetScale = 1.02f, animationSpec = tween(260, easing = FastOutSlowInEasing)))
                }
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
            UpdatePromptDialog(
                info = info,
                onDismiss = {
                    dismissedBuild = info.build
                    updateInfo = null
                }
            )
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
                    (fadeIn(tween(280, easing = FastOutSlowInEasing)) +
                        slideInHorizontally(tween(400, easing = FastOutSlowInEasing)) { dir * it / 8 }) togetherWith
                        (fadeOut(tween(180, easing = FastOutLinearInEasing)) +
                            slideOutHorizontally(tween(300, easing = FastOutSlowInEasing)) { -dir * it / 12 })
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

/** Floating obsidian-glass navigation bar with a sliding sapphire indicator. */
@Composable
private fun NexBottomBar(selected: Int, onSelect: (Int) -> Unit) {
    val tabs = remember {
        listOf(
            TabItem("Files", Icons.Rounded.Folder),
            TabItem("Tools", Icons.Rounded.Build),
            TabItem("Analyze", Icons.Rounded.DonutLarge),
            TabItem("Trash", Icons.Rounded.DeleteOutline),
            TabItem("Settings", Icons.Rounded.Settings)
        )
    }
    val barShape = RoundedCornerShape(30.dp)
    val pillShape = RoundedCornerShape(24.dp)
    Box(
        Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(start = 14.dp, end = 14.dp, bottom = 12.dp, top = 2.dp)
    ) {
        BoxWithConstraints(
            Modifier
                .fillMaxWidth()
                .shadow(28.dp, barShape, clip = false, ambientColor = Color.Black, spotColor = Color.Black)
                .clip(barShape)
                .background(Color(0xFF04060A).copy(alpha = 0.92f))
                .background(Glass.fill)
                .border(1.dp, Glass.border, barShape)
                .padding(horizontal = 6.dp, vertical = 6.dp)
        ) {
            val itemWidth = maxWidth / tabs.size
            val indicatorX by animateDpAsState(
                targetValue = itemWidth * selected,
                animationSpec = spring(dampingRatio = 0.78f, stiffness = 420f),
                label = "navIndicatorX"
            )
            // Sliding glass indicator behind the items
            Box(
                Modifier
                    .offset(x = indicatorX)
                    .width(itemWidth)
                    .height(54.dp)
                    .clip(pillShape)
                    .background(Glass.fillFor(NexColors.Mint))
                    .border(1.dp, Glass.borderFor(NexColors.Mint), pillShape)
            )
            Row(
                Modifier.fillMaxWidth().height(54.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                tabs.forEachIndexed { index, item ->
                    val isSelected = index == selected
                    val tint by animateColorAsState(
                        targetValue = if (isSelected) NexColors.Mint else NexColors.TextSecondary.copy(alpha = 0.88f),
                        animationSpec = tween(260, easing = FastOutSlowInEasing),
                        label = "navTint"
                    )
                    val iconTint by animateColorAsState(
                        targetValue = if (isSelected) NexColors.TextPrimary else NexColors.TextSecondary.copy(alpha = 0.88f),
                        animationSpec = tween(260, easing = FastOutSlowInEasing),
                        label = "navIconTint"
                    )
                    val iconScale by animateFloatAsState(
                        targetValue = if (isSelected) 1.10f else 1f,
                        animationSpec = spring(dampingRatio = 0.5f, stiffness = Spring.StiffnessMediumLow),
                        label = "navScale"
                    )
                    Column(
                        Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clip(pillShape)
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = ripple(color = NexColors.Mint.copy(alpha = 0.35f)),
                                onClick = { onSelect(index) }
                            ),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = item.icon,
                            contentDescription = item.label,
                            tint = iconTint,
                            modifier = Modifier
                                .size(22.dp)
                                .graphicsLayer {
                                    scaleX = iconScale
                                    scaleY = iconScale
                                }
                        )
                        Spacer(Modifier.height(3.dp))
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
}
