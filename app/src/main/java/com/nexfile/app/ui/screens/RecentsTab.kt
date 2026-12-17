package com.nexfile.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.nexfile.app.data.FileItem
import com.nexfile.app.data.RecentManager
import com.nexfile.app.ui.FilesViewModel
import com.nexfile.app.ui.components.EmptyState
import com.nexfile.app.ui.theme.NexColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun RecentsTab(vm: FilesViewModel) {
    val context = LocalContext.current
    var items by remember { mutableStateOf<List<FileItem>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var reloadKey by remember { mutableIntStateOf(0) }

    LaunchedEffect(reloadKey) {
        loading = true
        items = withContext(Dispatchers.IO) { RecentManager.loadRecents(context) }
        loading = false
    }

    Column(Modifier.fillMaxSize()) {
        ScreenHeader(
            title = "Recents",
            subtitle = "Recently changed files on your device",
            action = {
                IconButton(onClick = { reloadKey++ }) {
                    Icon(Icons.Rounded.Refresh, contentDescription = "Refresh", tint = NexColors.TextSecondary)
                }
            }
        )
        when {
            loading -> LoadingBox("Loading recent files…")
            items.isEmpty() -> EmptyState(
                icon = Icons.Rounded.History,
                title = "No recent files",
                subtitle = "Files you download, take or change will appear here."
            )
            else -> LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(items, key = { it.file.absolutePath }) { item ->
                    FileRow(
                        item = item,
                        isSelected = false,
                        showParentPath = true,
                        onClick = { vm.openItem(item) }
                    )
                }
            }
        }
    }
}
