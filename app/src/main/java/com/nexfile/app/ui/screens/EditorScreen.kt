package com.nexfile.app.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.DriveFileRenameOutline
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nexfile.app.data.FileRepository
import com.nexfile.app.ui.components.NexTextField
import com.nexfile.app.ui.theme.NexColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

private data class LoadResult(val text: String?, val error: String?)

@Composable
fun EditorScreen(file: File, onClose: () -> Unit, onRename: (String) -> Unit) {
    val scope = rememberCoroutineScope()
    var content by remember { mutableStateOf("") }
    var original by remember { mutableStateOf("") }
    var loading by remember { mutableStateOf(true) }
    var loadError by remember { mutableStateOf<String?>(null) }
    var saving by remember { mutableStateOf(false) }
    var notice by remember { mutableStateOf<String?>(null) }
    var showDiscard by remember { mutableStateOf(false) }
    var showRename by remember { mutableStateOf(false) }
    var fileSize by remember { mutableStateOf(file.length()) }

    LaunchedEffect(file.absolutePath) {
        loading = true
        val loaded = withContext(Dispatchers.IO) {
            try {
                if (file.length() > 2L * 1024 * 1024) {
                    LoadResult(null, "This file is larger than 2 MB. Editing is disabled to keep the app fast.")
                } else {
                    LoadResult(file.readText(), null)
                }
            } catch (e: Exception) {
                LoadResult(null, e.message ?: "Could not read this file")
            }
        }
        val text = loaded.text ?: ""
        content = text
        original = text
        loadError = loaded.error
        fileSize = file.length()
        loading = false
    }

    val dirty = loadError == null && content != original

    fun save() {
        if (saving || !dirty) return
        saving = true
        scope.launch {
            val error = withContext(Dispatchers.IO) {
                try {
                    file.writeText(content)
                    null
                } catch (e: Exception) {
                    e.message ?: "Could not save the file"
                }
            }
            saving = false
            if (error == null) {
                original = content
                fileSize = file.length()
                notice = "Saved"
            } else {
                notice = "Save failed: $error"
            }
        }
    }

    BackHandler {
        if (dirty) showDiscard = true else onClose()
    }

    Surface(color = NexColors.Bg, modifier = Modifier.fillMaxSize()) {
        Box(Modifier.fillMaxSize()) {
            Column(
                Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .imePadding()
            ) {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(start = 4.dp, end = 10.dp, top = 6.dp, bottom = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = { if (dirty) showDiscard = true else onClose() }) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = NexColors.TextPrimary)
                    }
                    Column(Modifier.weight(1f)) {
                        Text(
                            file.name,
                            color = NexColors.TextPrimary,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            when {
                                loadError != null -> "Read only"
                                dirty -> "Unsaved changes"
                                else -> "Text editor"
                            },
                            color = if (dirty) NexColors.Amber else NexColors.TextSecondary,
                            fontSize = 11.5.sp
                        )
                    }
                    IconButton(onClick = { showRename = true }, enabled = !dirty && loadError == null) {
                        Icon(
                            Icons.Rounded.DriveFileRenameOutline,
                            contentDescription = "Rename file",
                            tint = if (!dirty && loadError == null) NexColors.TextSecondary else NexColors.TextSecondary.copy(alpha = 0.35f)
                        )
                    }
                    if (saving) {
                        CircularProgressIndicator(color = NexColors.Mint, strokeWidth = 2.5.dp, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(8.dp))
                    }
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = if (dirty) NexColors.Mint else NexColors.Surface2,
                        border = BorderStroke(1.dp, if (dirty) NexColors.Mint else NexColors.Outline),
                        modifier = Modifier
                            .clip(RoundedCornerShape(14.dp))
                            .clickable(enabled = dirty && !saving) { save() }
                    ) {
                        Row(
                            Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                Icons.Rounded.Save,
                                contentDescription = null,
                                tint = if (dirty) NexColors.OnMint else NexColors.TextSecondary,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                "Save",
                                color = if (dirty) NexColors.OnMint else NexColors.TextSecondary,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
                HorizontalDivider(color = NexColors.Outline.copy(alpha = 0.7f))

                Box(Modifier.weight(1f).fillMaxWidth()) {
                    when {
                        loading -> LoadingBox("Opening file…")
                        loadError != null -> Column(
                            Modifier.fillMaxSize().padding(28.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = androidx.compose.foundation.layout.Arrangement.Center
                        ) {
                            Icon(Icons.Rounded.Warning, contentDescription = null, tint = NexColors.Amber, modifier = Modifier.size(42.dp))
                            Spacer(Modifier.height(12.dp))
                            Text(
                                loadError ?: "",
                                color = NexColors.TextSecondary,
                                fontSize = 14.sp,
                                textAlign = TextAlign.Center,
                                lineHeight = 20.sp
                            )
                        }
                        else -> BasicTextField(
                            value = content,
                            onValueChange = { content = it },
                            modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 12.dp),
                            textStyle = TextStyle(
                                color = NexColors.TextPrimary,
                                fontFamily = FontFamily.Monospace,
                                fontSize = 14.sp,
                                lineHeight = 22.sp
                            ),
                            cursorBrush = SolidColor(NexColors.Mint)
                        )
                    }
                }

                Row(
                    Modifier
                        .fillMaxWidth()
                        .background(NexColors.Surface)
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val lines = if (content.isEmpty()) 1 else content.count { it == '\n' } + 1
                    Text(
                        "$lines line${if (lines == 1) "" else "s"} · ${content.length} chars",
                        color = NexColors.TextSecondary,
                        fontSize = 11.5.sp
                    )
                    Spacer(Modifier.weight(1f))
                    Text(
                        "UTF-8 · ${FileRepository.formatSize(fileSize)}",
                        color = NexColors.TextSecondary,
                        fontSize = 11.5.sp
                    )
                }
            }

            TransientNotice(
                message = notice,
                onExpire = { notice = null },
                modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 60.dp)
            )
        }
    }

    if (showDiscard) {
        AlertDialog(
            onDismissRequest = { showDiscard = false },
            containerColor = NexColors.Surface,
            shape = RoundedCornerShape(24.dp),
            title = { Text("Discard changes?", color = NexColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 18.sp) },
            text = {
                Text(
                    "Your edits will be lost if you leave without saving.",
                    color = NexColors.TextSecondary,
                    fontSize = 14.sp,
                    lineHeight = 20.sp
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    showDiscard = false
                    onClose()
                }) {
                    Text("Discard", color = NexColors.Red, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDiscard = false }) {
                    Text("Keep editing", color = NexColors.TextSecondary)
                }
            }
        )
    }

    if (showRename) {
        var newName by remember { mutableStateOf(file.name) }
        AlertDialog(
            onDismissRequest = { showRename = false },
            containerColor = NexColors.Surface,
            shape = RoundedCornerShape(24.dp),
            title = { Text("Rename file", color = NexColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 18.sp) },
            text = {
                NexTextField(
                    value = newName,
                    onValueChange = { newName = it },
                    placeholder = "New name",
                    autoFocus = true,
                    modifier = Modifier.fillMaxWidth(),
                    onImeAction = {
                        if (newName.isNotBlank()) {
                            showRename = false
                            onRename(newName)
                        }
                    }
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showRename = false
                        onRename(newName)
                    },
                    enabled = newName.isNotBlank() && newName != file.name
                ) {
                    Text(
                        "Rename",
                        color = if (newName.isNotBlank() && newName != file.name) NexColors.Mint else NexColors.TextSecondary,
                        fontWeight = FontWeight.Bold
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { showRename = false }) {
                    Text("Cancel", color = NexColors.TextSecondary)
                }
            }
        )
    }
}
