package com.nexfile.app.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nexfile.app.data.FileCategory
import com.nexfile.app.data.FileRepository
import com.nexfile.app.data.StorageAnalyzer
import com.nexfile.app.ui.FilesViewModel
import com.nexfile.app.ui.components.EmptyState
import com.nexfile.app.ui.components.GlassCard
import com.nexfile.app.ui.components.MessagePill
import com.nexfile.app.ui.components.OperationOverlay
import com.nexfile.app.ui.theme.NexColors

@Composable
fun FilesTab(vm: FilesViewModel) {
    val state by vm.state.collectAsState()
    val context = LocalContext.current
    var dialog by remember { mutableStateOf<FileDialog?>(null) }
    var sortMenu by remember { mutableStateOf(false) }
    var moreMenu by remember { mutableStateOf(false) }
    var autoFocusSearch by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }

    val selectedItems = remember(state.visibleItems, state.selected) {
        state.visibleItems.filter { it.file.absolutePath in state.selected }
    }
    val searching = state.searchActive && state.searchQuery.isNotBlank()
    val atRoot = state.atRoot
    val summary = remember(atRoot, state.items.size) {
        if (atRoot) StorageAnalyzer.summary() else null
    }

    BackHandler(enabled = state.selected.isNotEmpty()) { vm.clearSelection() }
    BackHandler(enabled = state.selected.isEmpty() && state.searchActive) { vm.setSearchActive(false) }
    BackHandler(
        enabled = state.selected.isEmpty() && !state.searchActive && dialog == null &&
            state.currentDir.absolutePath != FileRepository.root.absolutePath
    ) { vm.goUp() }

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            if (state.selected.isNotEmpty()) {
                SelectionTopBar(
                    count = state.selected.size,
                    onClose = { vm.clearSelection() },
                    onSelectAll = { vm.selectAll() },
                    onInvert = { state.visibleItems.forEach { vm.toggleSelect(it.file) } }
                )
            } else {
                BrowserTopBar(
                    state = state,
                    vm = vm,
                    sortMenu = sortMenu,
                    onSortMenuChange = { sortMenu = it },
                    moreMenu = moreMenu,
                    onMoreMenuChange = { moreMenu = it },
                    onSearch = {
                        vm.setSearchActive(true)
                        autoFocusSearch = true
                    },
                    onDialog = { dialog = it },
                    onSelectKind = { kind ->
                        fun matches(item: com.nexfile.app.data.FileItem): Boolean {
                            if (kind == "folders") return item.isDirectory
                            if (item.isDirectory) return false
                            val cat = FileRepository.categoryOf(item.name, false)
                            return when (kind) {
                                "images" -> cat == FileCategory.IMAGES
                                "videos" -> cat == FileCategory.VIDEOS
                                "audio" -> cat == FileCategory.AUDIO
                                "documents" -> cat == FileCategory.DOCUMENTS
                                else -> false
                            }
                        }
                        val matches = state.visibleItems.filter(::matches)
                        vm.clearSelection()
                        matches.forEach { vm.toggleSelect(it.file) }
                        if (matches.isEmpty()) vm.notify("Nothing of that type in this folder")
                    }
                )
            }

            AnimatedVisibility(
                visible = state.searchActive,
                enter = fadeIn(tween(220)) + expandVertically(tween(280)),
                exit = fadeOut(tween(150)) + shrinkVertically(tween(200))
            ) {
                SearchBar(
                    query = state.searchQuery,
                    autoFocus = autoFocusSearch,
                    onQueryChange = vm::onSearchQueryChange,
                    onClose = {
                        vm.setSearchActive(false)
                        autoFocusSearch = false
                    }
                )
            }

            if (!state.searchActive) {
                if (atRoot && summary != null) {
                    StorageCard(
                        used = summary.used,
                        total = summary.total,
                        onQuick = vm::openQuick
                    )
                }
                Breadcrumbs(
                    crumbs = remember(state.currentDir) { vm.breadcrumbs() },
                    onCrumb = { vm.load(it) }
                )
            }

            val clip = state.clipboard
            AnimatedVisibility(
                visible = clip != null && state.selected.isEmpty() && !state.searchActive,
                enter = fadeIn(tween(220)) + expandVertically(tween(280)),
                exit = fadeOut(tween(150)) + shrinkVertically(tween(200))
            ) {
                if (clip != null) {
                    ClipboardBar(clip = clip, onPaste = vm::paste, onClear = vm::clearClipboard)
                }
            }

            Box(Modifier.weight(1f).fillMaxWidth()) {
                when {
                    searching && state.searching && state.searchResults.isEmpty() -> CenterSpinner("Searching…")
                    searching && !state.searching && state.searchResults.isEmpty() ->
                        EmptyState(
                            icon = Icons.Rounded.Search,
                            title = "No results",
                            subtitle = "Nothing matched \"${state.searchQuery.trim()}\". Try a different name."
                        )
                    searching -> FileList(
                        items = state.searchResults,
                        selected = state.selected,
                        searchMode = true,
                        compact = state.compact,
                        thumbnails = state.thumbnails,
                        onClick = { vm.openItem(it) },
                        onLongClick = { vm.toggleSelect(it.file) }
                    )
                    state.loading -> CenterSpinner("Loading…")
                    state.items.isEmpty() -> EmptyState(
                        icon = Icons.Rounded.FolderOpen,
                        title = "This folder is empty",
                        subtitle = "Tap New to create a folder or a text file here."
                    )
                    state.grid -> FileGrid(
                        items = state.items,
                        selected = state.selected,
                        showThumbnails = state.thumbnails,
                        onClick = { vm.openItem(it) },
                        onLongClick = { vm.toggleSelect(it.file) }
                    )
                    else -> FileList(
                        items = state.items,
                        selected = state.selected,
                        searchMode = false,
                        compact = state.compact,
                        thumbnails = state.thumbnails,
                        onClick = { vm.openItem(it) },
                        onLongClick = { vm.toggleSelect(it.file) }
                    )
                }
            }

            AnimatedVisibility(
                visible = state.selected.isNotEmpty(),
                enter = fadeIn(tween(200)) + slideInVertically(tween(300)) { it / 2 },
                exit = fadeOut(tween(140)) + slideOutVertically(tween(200)) { it / 2 }
            ) {
                SelectionActionBar(
                    selectedItems = selectedItems,
                    selectedCount = state.selected.size,
                    onDelete = {
                        if (state.confirmDelete) confirmDelete = true else vm.deleteSelected()
                    },
                    onCopy = { vm.copySelected() },
                    onCut = { vm.cutSelected() },
                    onRename = { selectedItems.firstOrNull()?.let { dialog = FileDialog.Rename(it.file) } },
                    onZip = { vm.zipSelected() },
                    onExtract = { selectedItems.firstOrNull()?.let { vm.extract(it.file) } },
                    onShare = {
                        selectedItems.firstOrNull()?.let { item ->
                            FileRepository.shareFile(context, item.file)?.let { vm.notify(it) }
                        }
                        vm.clearSelection()
                    },
                    onInfo = { selectedItems.firstOrNull()?.let { dialog = FileDialog.Details(it) } }
                )
            }
        }

        AnimatedVisibility(
            visible = state.selected.isEmpty() && !state.searchActive,
            enter = fadeIn(tween(220)) + scaleIn(initialScale = 0.7f, animationSpec = spring(dampingRatio = 0.55f, stiffness = Spring.StiffnessMediumLow)),
            exit = fadeOut(tween(140)) + scaleOut(targetScale = 0.7f),
            modifier = Modifier.align(Alignment.BottomEnd).padding(end = 16.dp, bottom = 14.dp)
        ) {
            GlassFab(onClick = { dialog = FileDialog.CreateMenu })
        }

        state.message?.let { snack ->
            MessagePill(
                snack = snack,
                onDismiss = vm::dismissMessage,
                modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 86.dp)
            )
        }

        state.operationLabel?.let { OperationOverlay(it) }
    }

    if (confirmDelete) {
        ConfirmDialog(
            title = "Move to Recycle Bin?",
            message = "${state.selected.size} item${if (state.selected.size == 1) "" else "s"} will be moved to the Recycle Bin. You can restore ${if (state.selected.size == 1) "it" else "them"} later.",
            confirmLabel = "Move to Trash",
            danger = true,
            onDismiss = { confirmDelete = false },
            onConfirm = {
                confirmDelete = false
                vm.deleteSelected()
            }
        )
    }

    when (val d = dialog) {
        is FileDialog.CreateMenu -> CreateMenuDialog(
            onDismiss = { dialog = null },
            onNewFolder = { dialog = FileDialog.NewFolder },
            onNewFile = { dialog = FileDialog.NewFile }
        )
        FileDialog.NewFolder -> NameInputDialog(
            title = "New folder",
            placeholder = "Folder name",
            confirmLabel = "Create",
            initial = "",
            onDismiss = { dialog = null },
            onConfirm = {
                vm.createFolder(it)
                dialog = null
            }
        )
        FileDialog.NewFile -> NameInputDialog(
            title = "New text file",
            placeholder = "notes.txt",
            confirmLabel = "Create",
            initial = "",
            onDismiss = { dialog = null },
            onConfirm = {
                vm.createTextFile(it)
                dialog = null
            }
        )
        is FileDialog.Rename -> NameInputDialog(
            title = "Rename",
            placeholder = "New name",
            confirmLabel = "Rename",
            initial = d.file.name,
            onDismiss = { dialog = null },
            onConfirm = {
                vm.rename(d.file, it)
                dialog = null
            }
        )
        is FileDialog.Details -> DetailsDialog(
            item = d.item,
            onDismiss = { dialog = null },
            onExtract = if (FileRepository.isZip(d.item.file)) {
                {
                    dialog = null
                    vm.extract(d.item.file)
                }
            } else null
        )
        null -> Unit
    }
}

@Composable
private fun GlassFab(onClick: () -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.92f else 1f,
        animationSpec = spring(dampingRatio = 0.5f, stiffness = Spring.StiffnessMedium),
        label = "fabPress"
    )
    GlassCard(
        modifier = Modifier.graphicsLayer {
            scaleX = scale
            scaleY = scale
        },
        shape = RoundedCornerShape(22.dp),
        tint = NexColors.Mint,
        onClick = onClick,
        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 14.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.Add, contentDescription = null, tint = NexColors.TextPrimary, modifier = Modifier.size(22.dp))
            Spacer(Modifier.width(6.dp))
            Text("New", color = NexColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 14.5.sp)
        }
    }
}

@Composable
private fun CenterSpinner(label: String) {
    Column(
        Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        CircularProgressIndicator(color = NexColors.Mint, strokeWidth = 3.dp, modifier = Modifier.size(30.dp))
        Spacer(Modifier.height(12.dp))
        Text(label, color = NexColors.TextSecondary, fontSize = 13.sp)
    }
}

@Suppress("unused")
private val unusedRipple = ripple(color = NexColors.Mint)
