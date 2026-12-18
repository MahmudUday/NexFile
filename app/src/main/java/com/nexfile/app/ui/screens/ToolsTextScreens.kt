package com.nexfile.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nexfile.app.data.FileRepository
import com.nexfile.app.data.FileTools
import com.nexfile.app.ui.components.GlassCard
import com.nexfile.app.ui.components.OperationOverlay
import com.nexfile.app.ui.theme.NexColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale

// ============================================================
// JSON formatter
// ============================================================

@Composable
fun JsonFormatterScreen(onBack: () -> Unit) {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    var mode by remember { mutableStateOf(0) } // 1 = pick file
    var sourceFile by remember { mutableStateOf<File?>(null) }
    var input by remember { mutableStateOf("") }
    var output by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf<String?>(null) }
    var notice by remember { mutableStateOf<String?>(null) }

    fun formatNow() {
        error = null
        output = ""
        try {
            output = FileTools.formatJson(input, 2)
        } catch (e: Exception) {
            error = e.message?.take(200) ?: "Invalid JSON"
        }
    }

    if (mode == 1) {
        ToolFilePicker(
            title = "Open JSON file",
            accept = { it.extension.equals("json", ignoreCase = true) || it.extension.equals("txt", ignoreCase = true) },
            onBack = { mode = 0 },
            onPick = { list ->
                mode = 0
                val f = list.firstOrNull() ?: return@ToolFilePicker
                if (f.length() > 2L * 1024 * 1024) {
                    error = "File is larger than 2 MB"
                    return@ToolFilePicker
                }
                sourceFile = f
                input = try {
                    f.readText()
                } catch (_: Exception) {
                    ""
                }
                formatNow()
            }
        )
        return
    }

    Box(Modifier.fillMaxSize()) {
        ToolScreenFrame(
            title = "JSON formatter",
            subtitle = "Validate and pretty print JSON locally",
            onBack = onBack
        ) {
            ToolCard {
                ToolTitle("Input")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ToolButton(text = "Open file", onClick = { mode = 1 }, tint = NexColors.Sky)
                    ToolButton(
                        text = "Paste",
                        onClick = {
                            val text = clipboard.getText()?.text ?: ""
                            if (text.isNotBlank()) {
                                input = text
                                sourceFile = null
                                error = null
                                output = ""
                            } else {
                                error = "Clipboard is empty"
                            }
                        },
                        tint = NexColors.Lavender
                    )
                    ToolButton(text = "Format", onClick = { formatNow() }, tint = NexColors.Mint)
                }
                if (sourceFile != null) ToolNote("File: ${sourceFile?.name}")
                Text(
                    if (input.isBlank()) "(No JSON loaded. Open a file or paste from clipboard.)" else input.take(1500) + if (input.length > 1500) "\n…" else "",
                    color = NexColors.TextSecondary,
                    fontSize = 11.5.sp,
                    fontFamily = FontFamily.Monospace,
                    lineHeight = 16.sp
                )
            }
            error?.let { ToolNote("Error: $it", NexColors.Amber) }
            if (output.isNotBlank()) {
                ToolCard(tint = NexColors.Mint.copy(alpha = 0.30f)) {
                    ToolTitle("Formatted JSON", "${output.length} characters")
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ToolButton(
                            text = "Copy",
                            onClick = {
                                clipboard.setText(AnnotatedString(output))
                                notice = "Formatted JSON copied"
                            },
                            tint = NexColors.Mint,
                            icon = Icons.Rounded.ContentCopy
                        )
                        ToolButton(
                            text = "Save copy",
                            onClick = {
                                if (busy != null) return@ToolButton
                                busy = "Saving…"
                                scope.launch {
                                    val err = withContext(Dispatchers.IO) {
                                        try {
                                            val dir = sourceFile?.parentFile ?: File(FileRepository.root, "Download")
                                            if (!dir.exists()) dir.mkdirs()
                                            val base = sourceFile?.nameWithoutExtension ?: "formatted"
                                            val out = FileRepository.uniqueFile(dir, "${base}_formatted.json")
                                            out.writeText(output)
                                            notice = "Saved ${out.absolutePath}"
                                            null
                                        } catch (e: Exception) {
                                            e.message ?: "Could not save file"
                                        }
                                    }
                                    busy = null
                                    if (err != null) error = err
                                }
                            },
                            tint = NexColors.Sky
                        )
                    }
                    Text(
                        output.take(8000) + if (output.length > 8000) "\n… (${output.length - 8000} more characters)" else "",
                        color = NexColors.TextPrimary,
                        fontSize = 11.5.sp,
                        fontFamily = FontFamily.Monospace,
                        lineHeight = 16.sp
                    )
                }
            }
            notice?.let { ToolNote(it, NexColors.Mint) }
        }
        busy?.let { OperationOverlay(it) }
    }
}

// ============================================================
// Office preview (DOCX / XLSX / PPTX)
// ============================================================

@Composable
fun OfficePreviewScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var picking by remember { mutableStateOf(true) }
    var file by remember { mutableStateOf<File?>(null) }
    var text by remember { mutableStateOf("") }
    var loading by remember { mutableStateOf(false) }
    var notice by remember { mutableStateOf<String?>(null) }

    if (picking) {
        ToolFilePicker(
            title = "Office preview",
            subtitle = "Pick a DOCX, XLSX or PPTX file",
            accept = { it.extension.lowercase(Locale.US) in setOf("docx", "xlsx", "pptx") },
            onBack = onBack,
            onPick = {
                file = it.firstOrNull()
                picking = false
            }
        )
        return
    }

    val src = file
    LaunchedEffect(src) {
        val f = src ?: return@LaunchedEffect
        loading = true
        text = withContext(Dispatchers.IO) { FileTools.officeText(f) }
        loading = false
    }

    ToolScreenFrame(
        title = "Office preview",
        subtitle = src?.name ?: "",
        onBack = onBack,
        trailing = { ToolButton(text = "Change", onClick = { picking = true }, tint = NexColors.Sky) }
    ) {
        ToolCard(tint = NexColors.Lavender.copy(alpha = 0.3f)) {
            ToolTitle(src?.name ?: "", "${FileRepository.formatSize(src?.length() ?: 0L)} · text preview")
            if (src != null) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ToolButton(
                        text = "Open with another app",
                        onClick = {
                            FileRepository.openFile(context, src)?.let { msg ->
                                notice = msg
                            }
                        },
                        tint = NexColors.Mint
                    )
                }
            }
        }
        if (loading) {
            ToolNote("Reading document…")
        } else {
            GlassCard(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(22.dp),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(14.dp)
            ) {
                Column {
                    Text(
                        text.ifBlank { "No readable text found in this document." },
                        color = NexColors.TextPrimary,
                        fontSize = 13.sp,
                        lineHeight = 19.sp
                    )
                }
            }
        }
        notice?.let { ToolNote(it, NexColors.Mint) }
        ToolNote("Only text is extracted from DOCX, XLSX and PPTX files. Images and exact layout are not shown.", NexColors.TextSecondary)
    }
}

@Suppress("unused")
private val unusedLockIcon = Icons.Rounded.Lock
@Suppress("unused")
private val unusedSize = 2
