package com.nexfile.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.nexfile.app.data.ArchiveTools
import com.nexfile.app.data.FileCategory
import com.nexfile.app.data.FileRepository
import com.nexfile.app.data.ImageTools
import com.nexfile.app.data.PdfTools
import com.nexfile.app.data.imageDimensions
import com.nexfile.app.ui.components.ChoiceChip
import com.nexfile.app.ui.components.NexTextField
import com.nexfile.app.ui.components.OperationOverlay
import com.nexfile.app.ui.theme.NexColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

// ============================================================
// Archive manager
// ============================================================

@Composable
fun ArchiveScreen(onBack: () -> Unit) {
    val scope = rememberCoroutineScope()
    var mode by remember { mutableStateOf(0) } // 1 = picking archive, 2 = picking sources
    var archive by remember { mutableStateOf<File?>(null) }
    var sources by remember { mutableStateOf<List<File>>(emptyList()) }
    var password by remember { mutableStateOf("") }
    var archiveName by remember { mutableStateOf("NexFile_Archive") }
    var busy by remember { mutableStateOf<String?>(null) }
    var notice by remember { mutableStateOf<String?>(null) }
    var noticeOk by remember { mutableStateOf(true) }
    var archiveInfo by remember { mutableStateOf("") }

    LaunchedEffect(archive) {
        val file = archive ?: return@LaunchedEffect
        archiveInfo = withContext(Dispatchers.IO) { ArchiveTools.describe(file) }
    }

    if (mode == 1) {
        ToolFilePicker(
            title = "Extract archive",
            subtitle = "ZIP, 7Z, TAR, GZIP, BZIP2, XZ and RAR (RAR4 and RAR5)",
            accept = { ArchiveTools.isArchive(it) },
            onBack = { mode = 0 },
            onPick = { list ->
                archive = list.firstOrNull()
                mode = 0
                notice = null
            }
        )
        return
    }
    if (mode == 2) {
        ToolFilePicker(
            title = "Create archive",
            subtitle = "Pick files and folders to pack",
            multi = true,
            onBack = { mode = 0 },
            onPick = {
                sources = it
                mode = 0
                notice = null
            }
        )
        return
    }

    Box(Modifier.fillMaxSize()) {
        ToolScreenFrame(
            title = "Archive manager",
            subtitle = "Extract ZIP, 7Z, TAR, GZIP, BZIP2, XZ and RAR · create password-protected ZIP",
            onBack = onBack
        ) {
            ToolCard(tint = NexColors.Blue.copy(alpha = 0.35f)) {
                ToolTitle("Extract an archive", "Files are extracted into a new folder next to the archive. Unsafe paths and oversized archives are blocked.")
                ToolButton(
                    text = archive?.let { "Archive: ${it.name}" } ?: "Choose archive",
                    onClick = { mode = 1 },
                    modifier = Modifier.fillMaxWidth(),
                    tint = NexColors.Sky
                )
                if (archive != null && archiveInfo.isNotBlank()) {
                    ToolNote(archiveInfo)
                }
                NexTextField(
                    value = password,
                    onValueChange = { password = it },
                    placeholder = "Password (only for protected ZIP / 7Z)"
                )
                ToolPrimaryButton(
                    text = "Extract now",
                    onClick = {
                        val src = archive ?: return@ToolPrimaryButton
                        if (busy != null) return@ToolPrimaryButton
                        busy = "Extracting…"
                        notice = null
                        scope.launch {
                            val destDir = FileRepository.uniqueFile(src.parentFile ?: FileRepository.root, src.nameWithoutExtension.ifEmpty { "Extracted" })
                            var lastError: String? = null
                            withContext(Dispatchers.IO) {
                                lastError = ArchiveTools.extract(
                                    archive = src,
                                    destDir = destDir,
                                    password = password.ifBlank { null },
                                    onProgress = { p -> busy = p },
                                    cancelled = { false }
                                )
                            }
                            busy = null
                            noticeOk = lastError == null
                            notice = lastError ?: "Extracted to ${destDir.name}"
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    enabled = archive != null && busy == null
                )
            }

            ToolCard(tint = NexColors.Indigo.copy(alpha = 0.30f)) {
                ToolTitle("Create an archive", "Leave the password empty for a normal ZIP. A password creates an AES-256 encrypted ZIP.")
                NexTextField(
                    value = archiveName,
                    onValueChange = { archiveName = it },
                    placeholder = "Archive name (without .zip)"
                )
                NexTextField(
                    value = password,
                    onValueChange = { password = it },
                    placeholder = "Password (optional)"
                )
                ToolButton(
                    text = if (sources.isEmpty()) "Choose files and folders" else "${sources.size} item${if (sources.size == 1) "" else "s"} selected · Change",
                    onClick = { mode = 2 },
                    modifier = Modifier.fillMaxWidth(),
                    tint = NexColors.Mint
                )
                ToolPrimaryButton(
                    text = if (password.isBlank()) "Create ZIP" else "Create encrypted ZIP (AES-256)",
                    onClick = {
                        if (sources.isEmpty() || busy != null) return@ToolPrimaryButton
                        val srcs = sources
                        val pwd = password.ifBlank { null }
                        busy = "Compressing…"
                        notice = null
                        scope.launch {
                            val dir = srcs.first().parentFile ?: FileRepository.root
                            val rawName = archiveName.trim().ifEmpty { "NexFile_Archive" }
                            val baseName = if (rawName.endsWith(".zip", ignoreCase = true)) rawName else "$rawName.zip"
                            val dest = FileRepository.uniqueFile(dir, baseName)
                            val error = withContext(Dispatchers.IO) {
                                ArchiveTools.createArchive(srcs, dest, pwd) { p -> busy = p }
                            }
                            busy = null
                            noticeOk = error == null
                            notice = error ?: "Created ${dest.name} (${FileRepository.formatSize(dest.length())})"
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    enabled = sources.isNotEmpty() && busy == null
                )
            }
            notice?.let { ToolNote(it, if (noticeOk) NexColors.Mint else NexColors.Amber) }
            ToolNote("Note: RAR4 and RAR5 archives can be extracted. Password-protected RAR archives are not supported by the built-in extractor.", NexColors.TextSecondary)
        }
        busy?.let { OperationOverlay(it) }
    }
}

// ============================================================
// PDF studio
// ============================================================

@Composable
fun PdfStudioScreen(onBack: () -> Unit) {
    val scope = rememberCoroutineScope()
    var mode by remember { mutableStateOf(0) } // 1 = pick pdf, 2 = pick merge files
    var file by remember { mutableStateOf<File?>(null) }
    var pages by remember { mutableStateOf<Int?>(null) }
    var pageError by remember { mutableStateOf<String?>(null) }
    var rangeText by remember { mutableStateOf("1-2") }
    var busy by remember { mutableStateOf<String?>(null) }
    var notice by remember { mutableStateOf<String?>(null) }
    var noticeOk by remember { mutableStateOf(true) }

    LaunchedEffect(file) {
        val f = file ?: return@LaunchedEffect
        pages = null
        pageError = null
        busy = "Reading PDF…"
        val result = withContext(Dispatchers.IO) {
            try {
                PdfTools.pageCount(f)
            } catch (e: Exception) {
                -1
            }
        }
        busy = null
        if (result > 0) {
            pages = result
        } else {
            pageError = "Could not open this PDF. It may be password protected or damaged."
        }
    }

    if (mode == 1) {
        ToolFilePicker(
            title = "Choose PDF",
            accept = { it.extension.equals("pdf", ignoreCase = true) },
            onBack = { mode = 0 },
            onPick = { list ->
                file = list.firstOrNull()
                mode = 0
                notice = null
            }
        )
        return
    }
    if (mode == 2) {
        ToolFilePicker(
            title = "Merge PDFs",
            subtitle = "Pick two or more PDF files in the order you want",
            multi = true,
            accept = { it.extension.equals("pdf", ignoreCase = true) },
            onBack = { mode = 0 },
            onPick = { list ->
                mode = 0
                if (list.size < 2) {
                    noticeOk = false
                    notice = "Pick at least two PDF files to merge"
                    return@ToolFilePicker
                }
                busy = "Merging ${list.size} PDFs…"
                notice = null
                scope.launch {
                    val dir = list.first().parentFile ?: FileRepository.root
                    val out = FileRepository.uniqueFile(dir, "NexFile_Merged.pdf")
                    val error = withContext(Dispatchers.IO) { PdfTools.merge(list, out) }
                    busy = null
                    noticeOk = error == null
                    notice = error ?: "Merged into ${out.name} (${FileRepository.formatSize(out.length())})"
                }
            }
        )
        return
    }

    Box(Modifier.fillMaxSize()) {
        ToolScreenFrame(
            title = "PDF studio",
            subtitle = "Merge, split, extract pages and rotate",
            onBack = onBack
        ) {
            ToolCard(tint = NexColors.Sky.copy(alpha = 0.35f)) {
                ToolTitle("Source PDF")
                ToolButton(
                    text = file?.let { it.name } ?: "Choose PDF",
                    onClick = { mode = 1 },
                    modifier = Modifier.fillMaxWidth(),
                    tint = NexColors.Sky
                )
                pageError?.let { ToolNote(it, NexColors.Amber) }
                val count = pages
                if (count != null) {
                    ToolNote("$count page${if (count == 1) "" else "s"} · ${FileRepository.formatSize(file?.length() ?: 0L)}", NexColors.Mint)
                }
            }
            val src = file
            if (src != null && pages != null) {
                ToolCard {
                    ToolTitle("Rotate", "Turns every page 90° clockwise")
                    ToolPrimaryButton(
                        text = "Rotate 90° and save a copy",
                        onClick = {
                            if (busy != null) return@ToolPrimaryButton
                            busy = "Rotating pages…"
                            notice = null
                            scope.launch {
                                val out = FileRepository.uniqueFile(src.parentFile ?: FileRepository.root, "${src.nameWithoutExtension}_rotated.pdf")
                                val error = withContext(Dispatchers.IO) { PdfTools.rotate(src, out, 90) }
                                busy = null
                                noticeOk = error == null
                                notice = error ?: "Saved ${out.name} (${FileRepository.formatSize(out.length())})"
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                        enabled = busy == null
                    )
                }
                ToolCard {
                    ToolTitle("Extract pages", "Type page numbers or ranges, for example 1-3,5")
                    NexTextField(value = rangeText, onValueChange = { rangeText = it }, placeholder = "1-3,5")
                    ToolPrimaryButton(
                        text = "Extract and save a new PDF",
                        onClick = {
                            if (busy != null) return@ToolPrimaryButton
                            val indices = PdfTools.parseRange(rangeText, pages ?: 0)
                            if (indices == null) {
                                noticeOk = false
                                notice = "Enter a valid page range between 1 and ${pages ?: 0}"
                                return@ToolPrimaryButton
                            }
                            busy = "Extracting pages…"
                            notice = null
                            scope.launch {
                                val out = FileRepository.uniqueFile(src.parentFile ?: FileRepository.root, "${src.nameWithoutExtension}_pages.pdf")
                                val error = withContext(Dispatchers.IO) { PdfTools.extractPages(src, out, indices) }
                                busy = null
                                noticeOk = error == null
                                notice = error ?: "Saved ${out.name} with ${indices.size} page${if (indices.size == 1) "" else "s"}"
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                        enabled = busy == null
                    )
                }
                ToolCard {
                    ToolTitle("Split", "Saves every page as its own PDF in a new folder")
                    ToolPrimaryButton(
                        text = "Split all ${pages ?: 0} pages",
                        onClick = {
                            if (busy != null) return@ToolPrimaryButton
                            busy = "Splitting pages…"
                            notice = null
                            scope.launch {
                                val outDir = FileRepository.uniqueFile(src.parentFile ?: FileRepository.root, "${src.nameWithoutExtension}_split")
                                val (files, error) = withContext(Dispatchers.IO) {
                                    PdfTools.splitAll(src, outDir, src.nameWithoutExtension.ifEmpty { "document" })
                                }
                                busy = null
                                noticeOk = error == null
                                notice = error ?: "Saved ${files.size} PDF files into ${outDir.name}/"
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                        enabled = busy == null
                    )
                }
            }
            ToolCard {
                ToolTitle("Merge PDFs", "Pick two or more PDFs and join them in order")
                ToolButton(
                    text = "Choose PDFs to merge",
                    onClick = { mode = 2 },
                    modifier = Modifier.fillMaxWidth(),
                    tint = NexColors.Indigo
                )
            }
            notice?.let { ToolNote(it, if (noticeOk) NexColors.Mint else NexColors.Amber) }
            ToolNote("Pages are re-rendered when saved so rotated and extracted output stays valid PDF. Password-protected PDFs cannot be opened.", NexColors.TextSecondary)
        }
        busy?.let { OperationOverlay(it) }
    }
}

// ============================================================
// Image studio
// ============================================================

@Composable
fun ImageStudioScreen(onBack: () -> Unit) {
    val scope = rememberCoroutineScope()
    var picking by remember { mutableStateOf(true) }
    var file by remember { mutableStateOf<File?>(null) }
    var format by remember { mutableStateOf("JPG") }
    var quality by remember { mutableStateOf(85) }
    var maxDim by remember { mutableStateOf(0) }
    var rotate by remember { mutableStateOf(0) }
    var square by remember { mutableStateOf(false) }
    var dims by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf<String?>(null) }
    var notice by remember { mutableStateOf<String?>(null) }
    var noticeOk by remember { mutableStateOf(true) }

    LaunchedEffect(file) {
        val f = file ?: return@LaunchedEffect
        val d = withContext(Dispatchers.IO) { imageDimensions(f) }
        dims = d?.let { "${it.first} × ${it.second} px" }
    }

    if (picking) {
        ToolFilePicker(
            title = "Image studio",
            subtitle = "Pick an image to compress, resize or convert",
            accept = { FileRepository.categoryOf(it) == FileCategory.IMAGES },
            onBack = onBack,
            onPick = {
                file = it.firstOrNull()
                picking = false
                notice = null
            }
        )
        return
    }

    val src = file
    Box(Modifier.fillMaxSize()) {
        ToolScreenFrame(
            title = "Image studio",
            subtitle = "Compress, resize, convert, rotate and crop",
            onBack = onBack,
            trailing = { ToolButton(text = "Change", onClick = { picking = true }, tint = NexColors.Sky) }
        ) {
            ToolCard(tint = NexColors.Indigo.copy(alpha = 0.35f)) {
                ToolTitle(src?.name ?: "No image", "${FileRepository.formatSize(src?.length() ?: 0L)}${if (dims != null) " · $dims" else ""}")
            }
            ToolCard {
                ToolTitle("Output format")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ImageTools.formats.forEach { f ->
                        ChoiceChip(f, format == f) { format = f }
                    }
                }
                Spacer(Modifier.height(4.dp))
                ToolTitle("Quality", if (format == "PNG") "PNG is always lossless" else "$quality%")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(60, 75, 85, 95).forEach { q ->
                        ChoiceChip("$q%", quality == q) { quality = q }
                    }
                }
                Spacer(Modifier.height(4.dp))
                ToolTitle("Maximum size")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ChoiceChip("Original", maxDim == 0) { maxDim = 0 }
                    ChoiceChip("1920", maxDim == 1920) { maxDim = 1920 }
                    ChoiceChip("1080", maxDim == 1080) { maxDim = 1080 }
                    ChoiceChip("720", maxDim == 720) { maxDim = 720 }
                }
                Spacer(Modifier.height(4.dp))
                ToolTitle("Rotate")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(0, 90, 180, 270).forEach { r ->
                        ChoiceChip("$r°", rotate == r) { rotate = r }
                    }
                }
                Spacer(Modifier.height(4.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    ChoiceChip("Square center crop", square) { square = !square }
                }
            }
            ToolPrimaryButton(
                text = "Save a processed copy",
                onClick = {
                    val s = src ?: return@ToolPrimaryButton
                    if (busy != null) return@ToolPrimaryButton
                    busy = "Processing image…"
                    notice = null
                    scope.launch {
                        val result = withContext(Dispatchers.IO) {
                            ImageTools.process(
                                src = s,
                                format = format,
                                quality = quality,
                                maxDim = maxDim,
                                rotate = rotate,
                                squareCrop = square
                            )
                        }
                        busy = null
                        val out = result.output
                        if (out == null) {
                            noticeOk = false
                            notice = result.error ?: "Could not process the image"
                        } else {
                            noticeOk = true
                            val saved = if (result.newSize < result.originalSize) {
                                "saved ${(100 - result.newSize * 100 / result.originalSize.coerceAtLeast(1))}%"
                            } else {
                                "new size ${FileRepository.formatSize(result.newSize)}"
                            }
                            notice = "Saved ${out.name} · ${result.width} × ${result.height} px · ${FileRepository.formatSize(result.originalSize)} → ${FileRepository.formatSize(result.newSize)} ($saved)"
                        }
                    }
                },
                modifier = Modifier.fillMaxWidth(),
                enabled = src != null && busy == null
            )
            notice?.let { ToolNote(it, if (noticeOk) NexColors.Mint else NexColors.Amber) }
            ToolNote("The original image is never changed. A new file is saved next to it.", NexColors.TextSecondary)
        }
        busy?.let { OperationOverlay(it) }
    }
}
