package com.nexfile.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.nexfile.app.ui.FilesViewModel
import com.nexfile.app.ui.theme.NexColors

private data class TabItem(val label: String, val icon: ImageVector)

@Composable
fun NexFileRoot() {
    val vm: FilesViewModel = viewModel()
    val state by vm.state.collectAsState()
    val editorFile = state.editorFile
    if (editorFile != null) {
        EditorScreen(
            file = editorFile,
            onClose = vm::closeEditor,
            onRename = vm::renameOpenFile
        )
        return
    }

    var tab by rememberSaveable { mutableIntStateOf(0) }
    Scaffold(
        containerColor = NexColors.Bg,
        bottomBar = { NexBottomBar(selected = tab, onSelect = { tab = it }) }
    ) { inner ->
        Box(Modifier.fillMaxSize().padding(inner)) {
            when (tab) {
                0 -> FilesTab(vm)
                1 -> RecentsTab(vm)
                2 -> AnalyzerTab(vm)
                3 -> TrashTab()
                4 -> SettingsTab(vm)
            }
        }
    }
}

@Composable
private fun NexBottomBar(selected: Int, onSelect: (Int) -> Unit) {
    val tabs = listOf(
        TabItem("Files", Icons.Rounded.Folder),
        TabItem("Recents", Icons.Rounded.History),
        TabItem("Analyze", Icons.Rounded.DonutLarge),
        TabItem("Trash", Icons.Rounded.DeleteOutline),
        TabItem("Settings", Icons.Rounded.Settings)
    )
    Surface(
        color = NexColors.Surface,
        shape = RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp),
        border = BorderStroke(1.dp, NexColors.Outline.copy(alpha = 0.7f))
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 6.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            tabs.forEachIndexed { index, item ->
                val isSelected = index == selected
                Column(
                    Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(16.dp))
                        .clickable { onSelect(index) }
                        .padding(vertical = 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(
                        Modifier
                            .clip(RoundedCornerShape(50))
                            .background(
                                if (isSelected) NexColors.accentGradientSoft
                                else Brush.linearGradient(listOf(Color.Transparent, Color.Transparent))
                            )
                            .padding(horizontal = 16.dp, vertical = 5.dp)
                    ) {
                        Icon(
                            item.icon,
                            contentDescription = item.label,
                            tint = if (isSelected) NexColors.Mint else NexColors.TextSecondary,
                            modifier = Modifier.size(21.dp)
                        )
                    }
                    Spacer(Modifier.height(2.dp))
                    Text(
                        item.label,
                        color = if (isSelected) NexColors.Mint else NexColors.TextSecondary,
                        fontSize = 10.sp,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                    )
                }
            }
        }
    }
}
