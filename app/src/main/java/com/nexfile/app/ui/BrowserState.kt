package com.nexfile.app.ui

import com.nexfile.app.data.FileItem
import com.nexfile.app.data.FileRepository
import com.nexfile.app.data.SortMode
import com.nexfile.app.data.ViewerKind
import java.io.File

data class Snack(val text: String, val id: Long)

data class ClipboardData(val cut: Boolean, val files: List<File>)

data class BrowserUiState(
    val currentDir: File,
    val items: List<FileItem> = emptyList(),
    val loading: Boolean = true,
    val selected: Set<String> = emptySet(),
    val sort: SortMode = SortMode.NAME,
    val ascending: Boolean = true,
    val showHidden: Boolean = false,
    val grid: Boolean = false,
    val clipboard: ClipboardData? = null,
    val searchActive: Boolean = false,
    val searchQuery: String = "",
    val searchResults: List<FileItem> = emptyList(),
    val searching: Boolean = false,
    val editorFile: File? = null,
    val viewerFile: File? = null,
    val viewerForcedKind: ViewerKind? = null,
    val openAsFile: File? = null,
    val message: Snack? = null,
    val operationLabel: String? = null,
    val confirmDelete: Boolean = false,
    val compact: Boolean = false,
    val thumbnails: Boolean = true,
    val listThumbnails: Boolean = true,
    val keepScreenOn: Boolean = true,
    val autoPlayNext: Boolean = true,
    val autoUpdateCheck: Boolean = true
) {
    val atRoot: Boolean
        get() = currentDir.absolutePath == FileRepository.root.absolutePath

    val visibleItems: List<FileItem>
        get() = if (searchActive && searchQuery.isNotBlank()) searchResults else items
}
