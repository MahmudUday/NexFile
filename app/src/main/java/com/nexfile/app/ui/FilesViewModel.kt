package com.nexfile.app.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.nexfile.app.data.FileItem
import com.nexfile.app.data.FileRepository
import com.nexfile.app.data.OpenAsKind
import com.nexfile.app.data.Prefs
import com.nexfile.app.data.SortMode
import com.nexfile.app.data.TrashManager
import com.nexfile.app.data.UpdateManager
import com.nexfile.app.data.ViewerKind
import com.nexfile.app.data.ZipManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

class FilesViewModel(app: Application) : AndroidViewModel(app) {

    private val prefs = Prefs(app)
    private val trashManager = TrashManager(app)

    private val _state = MutableStateFlow(
        BrowserUiState(
            currentDir = FileRepository.root,
            sort = prefs.sort,
            ascending = prefs.ascending,
            showHidden = prefs.showHidden,
            grid = prefs.grid,
            confirmDelete = prefs.confirmDelete,
            compact = prefs.compact,
            thumbnails = prefs.thumbnails,
            keepScreenOn = prefs.keepScreenOn,
            autoPlayNext = prefs.autoPlayNext,
            listThumbnails = prefs.listThumbnails,
            autoUpdateCheck = prefs.autoUpdateCheck
        )
    )
    val state: StateFlow<BrowserUiState> = _state.asStateFlow()

    private var searchJob: Job? = null
    private var loadJob: Job? = null
    private var messageCounter = 0L

    init {
        load(FileRepository.root)
    }

    // ---------- Messages ----------

    private fun toast(text: String) {
        messageCounter++
        _state.update { it.copy(message = Snack(text, messageCounter)) }
    }

    fun dismissMessage(id: Long) {
        _state.update { if (it.message?.id == id) it.copy(message = null) else it }
    }

    fun notify(text: String) {
        toast(text)
    }

    // ---------- Navigation ----------

    fun load(dir: File) {
        loadJob?.cancel()
        searchJob?.cancel()
        if (!dir.exists() || !dir.isDirectory) {
            toast("Folder not found")
            return
        }
        if (!dir.canRead()) {
            toast("Permission denied: cannot open this folder")
            return
        }
        _state.update {
            it.copy(
                currentDir = dir,
                items = emptyList(),
                loading = true,
                selected = emptySet(),
                searchActive = false,
                searchQuery = "",
                searchResults = emptyList(),
                searching = false
            )
        }
        val snapshot = _state.value
        loadJob = viewModelScope.launch {
            val items = withContext(Dispatchers.IO) {
                try {
                    FileRepository.list(dir, snapshot.showHidden, snapshot.sort, snapshot.ascending)
                } catch (_: Exception) {
                    emptyList()
                }
            }
            _state.update {
                if (it.currentDir.absolutePath == dir.absolutePath) it.copy(items = items, loading = false) else it
            }
        }
    }

    fun refresh() {
        val snapshot = _state.value
        val dir = snapshot.currentDir
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            val items = withContext(Dispatchers.IO) {
                try {
                    FileRepository.list(dir, snapshot.showHidden, snapshot.sort, snapshot.ascending)
                } catch (_: Exception) {
                    emptyList()
                }
            }
            _state.update { if (it.currentDir.absolutePath == dir.absolutePath) it.copy(items = items, loading = false) else it }
        }
    }

    fun goUp() {
        val dir = _state.value.currentDir
        val rootPath = FileRepository.root.absolutePath
        if (dir.absolutePath == rootPath) return
        val parent = dir.parentFile ?: return
        if (parent.absolutePath.startsWith(rootPath)) load(parent)
    }

    fun openQuick(folderName: String) {
        val dir = File(FileRepository.root, folderName)
        if (dir.exists() && dir.isDirectory) {
            load(dir)
        } else {
            toast("$folderName folder not found on this device")
        }
    }

    fun openItem(item: FileItem) {
        if (item.isDirectory) {
            load(item.file)
            return
        }
        val file = item.file
        if (FileRepository.isTextFile(file)) {
            _state.update { it.copy(editorFile = file) }
            return
        }
        if (FileRepository.isApk(file)) {
            FileRepository.installApk(getApplication(), file)?.let { toast(it) }
            return
        }
        if (FileRepository.viewerKind(file) != null) {
            _state.update { it.copy(viewerFile = file, viewerForcedKind = null) }
            return
        }
        // Unknown file type: let the user choose how to open it.
        _state.update { it.copy(openAsFile = file) }
    }

    fun askOpenAs(file: File) {
        _state.update { it.copy(openAsFile = file) }
    }

    fun dismissOpenAs() {
        _state.update { it.copy(openAsFile = null) }
    }

    /** Opens a file with the type the user picked in the "Open as" dialog. */
    fun openAs(file: File, kind: OpenAsKind) {
        _state.update { it.copy(openAsFile = null) }
        when (kind) {
            OpenAsKind.TEXT -> _state.update { it.copy(editorFile = file) }
            OpenAsKind.IMAGE -> _state.update { it.copy(viewerFile = file, viewerForcedKind = ViewerKind.IMAGE) }
            OpenAsKind.AUDIO -> _state.update { it.copy(viewerFile = file, viewerForcedKind = ViewerKind.AUDIO) }
            OpenAsKind.VIDEO -> _state.update { it.copy(viewerFile = file, viewerForcedKind = ViewerKind.VIDEO) }
            OpenAsKind.PDF -> _state.update { it.copy(viewerFile = file, viewerForcedKind = ViewerKind.PDF) }
            OpenAsKind.APK -> FileRepository.installApk(getApplication(), file)?.let { toast(it) }
            OpenAsKind.OTHER -> FileRepository.openWithOtherApp(getApplication(), file)?.let { toast(it) }
        }
    }

    fun closeEditor() {
        _state.update { it.copy(editorFile = null) }
        refresh()
    }

    fun closeViewer() {
        _state.update { it.copy(viewerFile = null, viewerForcedKind = null) }
        refresh()
    }

    // ---------- Sorting & view prefs ----------

    fun setSort(sort: SortMode) {
        prefs.sort = sort
        _state.update { it.copy(sort = sort) }
        reloadCurrent()
    }

    fun setAscending(ascending: Boolean) {
        prefs.ascending = ascending
        _state.update { it.copy(ascending = ascending) }
        reloadCurrent()
    }

    fun setShowHidden(show: Boolean) {
        prefs.showHidden = show
        _state.update { it.copy(showHidden = show) }
        reloadCurrent()
    }

    fun setGrid(grid: Boolean) {
        prefs.grid = grid
        _state.update { it.copy(grid = grid) }
    }

    fun setConfirmDelete(value: Boolean) {
        prefs.confirmDelete = value
        _state.update { it.copy(confirmDelete = value) }
    }

    fun setCompact(value: Boolean) {
        prefs.compact = value
        _state.update { it.copy(compact = value) }
    }

    fun setThumbnails(value: Boolean) {
        prefs.thumbnails = value
        _state.update { it.copy(thumbnails = value) }
    }

    fun setKeepScreenOn(value: Boolean) {
        prefs.keepScreenOn = value
        _state.update { it.copy(keepScreenOn = value) }
    }

    fun setAutoPlayNext(value: Boolean) {
        prefs.autoPlayNext = value
        _state.update { it.copy(autoPlayNext = value) }
    }

    fun setListThumbnails(value: Boolean) {
        prefs.listThumbnails = value
        _state.update { it.copy(listThumbnails = value) }
    }

    fun setAutoUpdateCheck(value: Boolean) {
        prefs.autoUpdateCheck = value
        _state.update { it.copy(autoUpdateCheck = value) }
        UpdateManager.schedule(getApplication(), value)
    }

    fun resetPreferences() {
        prefs.reset()
        _state.update {
            it.copy(
                sort = SortMode.NAME,
                ascending = true,
                showHidden = false,
                grid = false,
                confirmDelete = false,
                compact = false,
                thumbnails = true,
                keepScreenOn = true,
                autoPlayNext = true,
                listThumbnails = true,
                autoUpdateCheck = true
            )
        }
        UpdateManager.schedule(getApplication(), true)
        reloadCurrent()
        toast("Preferences reset")
    }

    fun clearTrash() {
        viewModelScope.launch {
            val error = withContext(Dispatchers.IO) {
                try {
                    trashManager.empty()
                    null
                } catch (e: Exception) {
                    e.message ?: "Could not empty Recycle Bin"
                }
            }
            toast(error ?: "Recycle Bin emptied")
        }
    }

    private fun reloadCurrent() {
        val s = _state.value
        val dir = s.currentDir
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            val items = withContext(Dispatchers.IO) {
                try {
                    FileRepository.list(dir, _state.value.showHidden, _state.value.sort, _state.value.ascending)
                } catch (_: Exception) {
                    emptyList()
                }
            }
            _state.update { if (it.currentDir.absolutePath == dir.absolutePath) it.copy(items = items) else it }
        }
    }

    // ---------- Selection ----------

    fun toggleSelect(file: File) {
        _state.update { s ->
            val path = file.absolutePath
            val selected = if (path in s.selected) s.selected - path else s.selected + path
            s.copy(selected = selected)
        }
    }

    fun selectAll() {
        _state.update { s ->
            s.copy(selected = s.visibleItems.map { it.file.absolutePath }.toSet())
        }
    }

    fun clearSelection() {
        _state.update { it.copy(selected = emptySet()) }
    }

    // ---------- Clipboard ----------

    fun copySelected() {
        val files = _state.value.selected.map { File(it) }
        if (files.isEmpty()) return
        _state.update { it.copy(clipboard = ClipboardData(false, files), selected = emptySet()) }
        toast("Copied ${files.size} item${if (files.size == 1) "" else "s"}")
    }

    fun cutSelected() {
        val files = _state.value.selected.map { File(it) }
        if (files.isEmpty()) return
        _state.update { it.copy(clipboard = ClipboardData(true, files), selected = emptySet()) }
        toast("Ready to move ${files.size} item${if (files.size == 1) "" else "s"}")
    }

    fun clearClipboard() {
        _state.update { it.copy(clipboard = null) }
    }

    fun paste() {
        val clip = _state.value.clipboard ?: return
        val dir = _state.value.currentDir
        var failed = 0
        runOperation(
            label = if (clip.cut) "Moving…" else "Copying…",
            successMessage = "Pasted ${clip.files.size} item${if (clip.files.size == 1) "" else "s"}"
        ) { progress ->
            for (src in clip.files) {
                if (!src.exists()) continue
                progress("${if (clip.cut) "Moving" else "Copying"} ${src.name}")
                if (src.absolutePath.startsWith(dir.absolutePath + File.separator) && clip.cut) {
                    failed++
                    continue
                }
                val dest = FileRepository.uniqueFile(dir, src.name)
                val ok = if (clip.cut) FileRepository.moveRecursive(src, dest) else FileRepository.copyRecursive(src, dest)
                if (!ok) failed++
            }
            if (failed > 0) "$failed item${if (failed == 1) "" else "s"} could not be pasted" else null
        }
        if (clip.cut) {
            _state.update { it.copy(clipboard = null) }
        }
    }

    // ---------- Operations ----------

    private fun runOperation(
        label: String,
        successMessage: String,
        block: suspend (progress: (String) -> Unit) -> String?
    ) {
        if (_state.value.operationLabel != null) return
        _state.update { it.copy(operationLabel = label, selected = emptySet()) }
        viewModelScope.launch {
            val error = withContext(Dispatchers.IO) {
                try {
                    block { text -> _state.update { it.copy(operationLabel = text) } }
                } catch (e: Exception) {
                    e.message ?: "Operation failed"
                }
            }
            val snapshot = _state.value
            val items = withContext(Dispatchers.IO) {
                try {
                    FileRepository.list(snapshot.currentDir, snapshot.showHidden, snapshot.sort, snapshot.ascending)
                } catch (_: Exception) {
                    emptyList()
                }
            }
            _state.update { it.copy(items = items, operationLabel = null) }
            if (snapshot.searchActive && snapshot.searchQuery.isNotBlank()) {
                onSearchQueryChange(snapshot.searchQuery)
            }
            toast(error ?: successMessage)
        }
    }

    fun deleteSelected() {
        val files = _state.value.selected.map { File(it) }
        if (files.isEmpty()) return
        var failed = 0
        runOperation(
            label = "Moving to Trash…",
            successMessage = "${files.size} item${if (files.size == 1) "" else "s"} moved to Trash"
        ) { progress ->
            for (file in files) {
                progress("Deleting ${file.name}")
                if (trashManager.moveToTrash(file) != null) failed++
            }
            if (failed > 0) "$failed item${if (failed == 1) "" else "s"} could not be deleted" else null
        }
    }

    fun zipSelected() {
        val files = _state.value.selected.map { File(it) }
        if (files.isEmpty()) return
        if (files.size == 1 && FileRepository.isZip(files[0])) {
            clearSelection()
            toast("This file is already a ZIP archive")
            return
        }
        val dir = _state.value.currentDir
        val baseName = when {
            files.size > 1 -> "NexFile_Archive.zip"
            files[0].isDirectory -> "${files[0].name}.zip"
            else -> "${files[0].nameWithoutExtension}.zip"
        }
        val dest = FileRepository.uniqueFile(dir, baseName)
        runOperation(label = "Compressing…", successMessage = "Created ${dest.name}") { progress ->
            ZipManager.zip(files, dest, progress)
        }
    }

    fun extract(file: File) {
        if (!FileRepository.isZip(file)) {
            toast("Not a ZIP archive")
            return
        }
        val dir = _state.value.currentDir
        val base = file.nameWithoutExtension.ifEmpty { "Extracted" }
        val destDir = FileRepository.uniqueFile(dir, base)
        runOperation(label = "Extracting…", successMessage = "Extracted to ${destDir.name}") { progress ->
            ZipManager.unzip(file, destDir, progress)
        }
    }

    private fun validName(name: String): String? {
        return when {
            name.isEmpty() -> "Name cannot be empty"
            name.contains('/') -> "Name cannot contain /"
            name == "." || name == ".." -> "Invalid name"
            name.length > 200 -> "Name is too long"
            else -> null
        }
    }

    fun createFolder(rawName: String) {
        val name = rawName.trim()
        validName(name)?.let { toast(it); return }
        val dir = _state.value.currentDir
        viewModelScope.launch {
            val error = withContext(Dispatchers.IO) {
                val target = File(dir, name)
                when {
                    target.exists() -> "A file or folder with this name already exists"
                    target.mkdirs() -> null
                    else -> "Could not create folder"
                }
            }
            refresh()
            toast(error ?: "Folder created")
        }
    }

    fun createTextFile(rawName: String) {
        var name = rawName.trim()
        validName(name)?.let { toast(it); return }
        if (!name.contains('.')) name = "$name.txt"
        val dir = _state.value.currentDir
        viewModelScope.launch {
            val created = withContext(Dispatchers.IO) {
                val target = File(dir, name)
                if (target.exists()) {
                    null
                } else {
                    try {
                        if (target.createNewFile()) target else null
                    } catch (_: Exception) {
                        null
                    }
                }
            }
            if (created == null) {
                toast("Could not create file. A file with this name may already exist.")
            } else {
                refresh()
                _state.update { it.copy(editorFile = created) }
            }
        }
    }

    fun rename(file: File, rawName: String) {
        val name = rawName.trim()
        validName(name)?.let { toast(it); return }
        if (name == file.name) return
        viewModelScope.launch {
            val error = withContext(Dispatchers.IO) {
                val target = File(file.parentFile, name)
                when {
                    target.exists() -> "A file or folder with this name already exists"
                    file.renameTo(target) -> null
                    else -> "Could not rename ${file.name}"
                }
            }
            refresh()
            val s = _state.value
            if (s.searchActive && s.searchQuery.isNotBlank()) onSearchQueryChange(s.searchQuery)
            toast(error ?: "Renamed to $name")
        }
    }

    fun renameOpenFile(newName: String) {
        val current = _state.value.editorFile ?: return
        val name = newName.trim()
        validName(name)?.let { toast(it); return }
        if (name == current.name) return
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                val target = File(current.parentFile, name)
                when {
                    target.exists() -> null
                    current.renameTo(target) -> target
                    else -> null
                }
            }
            if (result == null) {
                toast("Could not rename the file")
            } else {
                _state.update { it.copy(editorFile = result) }
                refresh()
                toast("Renamed to $name")
            }
        }
    }

    // ---------- Search ----------

    fun setSearchActive(active: Boolean) {
        searchJob?.cancel()
        _state.update {
            it.copy(
                searchActive = active,
                searchQuery = if (active) it.searchQuery else "",
                searchResults = if (active) it.searchResults else emptyList(),
                searching = false,
                selected = emptySet()
            )
        }
    }

    fun onSearchQueryChange(query: String) {
        val q = query.trim()
        searchJob?.cancel()
        if (q.isEmpty()) {
            _state.update { it.copy(searchQuery = query, searchResults = emptyList(), searching = false) }
            return
        }
        _state.update { it.copy(searchQuery = query, searching = true) }
        searchJob = viewModelScope.launch {
            val results = withContext(Dispatchers.IO) {
                val list = ArrayList<FileItem>()
                FileRepository.search(
                    root = FileRepository.root,
                    query = q,
                    maxResults = 300,
                    onResult = { list.add(it) },
                    cancelled = { !isActive }
                )
                list
            }
            if (isActive) {
                _state.update { it.copy(searchResults = results, searching = false) }
            }
        }
    }

    // ---------- Helpers for UI ----------

    fun breadcrumbs(): List<Pair<File, String>> {
        val root = FileRepository.root
        val current = _state.value.currentDir
        val rootPath = root.absolutePath
        val result = ArrayList<Pair<File, String>>()
        result.add(root to "Internal storage")
        val relative = current.absolutePath.removePrefix(rootPath).trim('/')
        if (relative.isNotEmpty()) {
            var acc: File = root
            for (segment in relative.split('/')) {
                acc = File(acc, segment)
                result.add(acc to segment)
            }
        }
        return result
    }

}
