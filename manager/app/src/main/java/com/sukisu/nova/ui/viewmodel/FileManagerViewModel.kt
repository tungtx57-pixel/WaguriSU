package com.sukisu.nova.ui.viewmodel

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.webkit.MimeTypeMap
import androidx.core.content.FileProvider
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sukisu.nova.R
import com.sukisu.nova.ksuApp
import com.sukisu.nova.ui.screen.filemanager.ApkInspector
import com.sukisu.nova.ui.screen.filemanager.ArchiveEngine
import com.sukisu.nova.ui.screen.filemanager.ArchiveSession
import com.sukisu.nova.ui.screen.filemanager.AxmlDecoder
import com.sukisu.nova.ui.screen.filemanager.BookmarkItem
import com.sukisu.nova.ui.screen.filemanager.CompressFormat
import com.sukisu.nova.ui.screen.filemanager.DiffViewerState
import com.sukisu.nova.ui.screen.filemanager.FileCategory
import com.sukisu.nova.ui.screen.filemanager.FileEntry
import com.sukisu.nova.ui.screen.filemanager.FileManagerDialog
import com.sukisu.nova.ui.screen.filemanager.FileManagerUiState
import com.sukisu.nova.ui.screen.filemanager.FilePropertiesInfo
import com.sukisu.nova.ui.screen.filemanager.FileSystemEngine
import com.sukisu.nova.ui.screen.filemanager.HexViewerState
import com.sukisu.nova.ui.screen.filemanager.ImageViewerState
import com.sukisu.nova.ui.screen.filemanager.NewItemKind
import com.sukisu.nova.ui.screen.filemanager.PaneSide
import com.sukisu.nova.ui.screen.filemanager.PaneState
import com.sukisu.nova.ui.screen.filemanager.RcRunMode
import com.sukisu.nova.ui.screen.filemanager.ScriptEnvMode
import com.sukisu.nova.ui.screen.filemanager.ScriptExecutionEngine
import com.sukisu.nova.ui.screen.filemanager.ScriptOutputKind
import com.sukisu.nova.ui.screen.filemanager.ScriptOutputLine
import com.sukisu.nova.ui.screen.filemanager.ScriptRunnerState
import com.sukisu.nova.ui.screen.filemanager.SortMode
import com.sukisu.nova.ui.screen.filemanager.TextDiffEngine
import com.sukisu.nova.ui.screen.filemanager.TextEditorState
import com.sukisu.nova.ui.util.rootAvailable
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.BufferedWriter
import java.io.File
import java.io.InputStream
import java.io.InputStreamReader
import java.nio.charset.Charset
import java.util.Locale
import java.util.concurrent.atomic.AtomicLong

class FileManagerViewModel : ViewModel() {

    private val _uiState = MutableStateFlow(FileManagerUiState())
    val uiState: StateFlow<FileManagerUiState> = _uiState.asStateFlow()

    private val prefs = ksuApp.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private var searchJob: Job? = null

    private var scriptJob: Job? = null
    @Volatile private var scriptProcess: Process? = null
    @Volatile private var scriptWriter: BufferedWriter? = null
    @Volatile private var scriptShellPid: Long = -1L
    @Volatile private var scriptTempFiles: List<String> = emptyList()
    @Volatile private var scriptAsRoot: Boolean = false
    private val scriptLineId = AtomicLong(0L)
    private val scriptLock = Any()

    init {
        viewModelScope.launch {
            val hasRoot = withContext(Dispatchers.IO) {
                runCatching { rootAvailable() }.getOrDefault(false)
            }
            val rightStart = if (hasRoot) "/data/adb" else "/sdcard/Download"
            _uiState.update {
                it.copy(
                    isRootEnabled = hasRoot,
                    bookmarks = loadBookmarks(),
                    leftPane = it.leftPane.copy(currentPath = "/sdcard"),
                    rightPane = it.rightPane.copy(currentPath = rightStart),
                )
            }
            loadPane(PaneSide.LEFT, "/sdcard", pushHistory = false)
            loadPane(PaneSide.RIGHT, rightStart, pushHistory = false)
        }
    }

    private fun updatePane(side: PaneSide, transform: (PaneState) -> PaneState) {
        _uiState.update { state ->
            if (side == PaneSide.LEFT) {
                state.copy(leftPane = transform(state.leftPane))
            } else {
                state.copy(rightPane = transform(state.rightPane))
            }
        }
    }

    private fun pane(side: PaneSide): PaneState =
        if (side == PaneSide.LEFT) _uiState.value.leftPane else _uiState.value.rightPane

    fun setActivePane(side: PaneSide) {
        _uiState.update { it.copy(activePane = side) }
    }

    fun toggleDualPane() {
        _uiState.update { it.copy(isDualPane = !it.isDualPane) }
    }

    fun swapPanes() {
        _uiState.update { state ->
            val newLeft = state.rightPane.copy(side = PaneSide.LEFT)
            val newRight = state.leftPane.copy(side = PaneSide.RIGHT)
            val newActive = if (state.activePane == PaneSide.LEFT) PaneSide.RIGHT else PaneSide.LEFT
            state.copy(leftPane = newLeft, rightPane = newRight, activePane = newActive)
        }
    }

    fun syncActiveToOpposite() {
        val active = _uiState.value.activePaneState
        val opposite = if (active.side == PaneSide.LEFT) PaneSide.RIGHT else PaneSide.LEFT
        if (active.archive != null) {
            updatePane(opposite) {
                it.copy(
                    currentPath = active.currentPath,
                    archive = active.archive,
                    selectedPaths = emptySet(),
                    filterQuery = "",
                )
            }
            reloadArchivePane(opposite)
        } else {
            loadPane(opposite, active.currentPath, pushHistory = true)
        }
    }

    fun setRootEnabled(enable: Boolean) {
        viewModelScope.launch {
            if (enable) {
                val hasRoot = withContext(Dispatchers.IO) {
                    runCatching { rootAvailable() }.getOrDefault(false)
                }
                if (!hasRoot) {
                    _uiState.update {
                        it.copy(
                            isRootEnabled = false,
                            toastMessage = ksuApp.getString(R.string.fm_root_unavailable),
                        )
                    }
                    return@launch
                }
            }
            _uiState.update { it.copy(isRootEnabled = enable) }
            refreshBoth()
        }
    }

    fun refreshBoth() {
        refreshPane(PaneSide.LEFT)
        refreshPane(PaneSide.RIGHT)
    }

    fun refreshPane(side: PaneSide) {
        val p = pane(side)
        if (p.archive != null) {
            reloadArchivePane(side)
        } else {
            loadPane(side, p.currentPath, pushHistory = false)
        }
    }

    fun loadPane(side: PaneSide, rawPath: String, pushHistory: Boolean = true) {
        val clean = FileSystemEngine.normalizePath(rawPath)
        val oldPane = pane(side)
        val useRoot = _uiState.value.isRootEnabled
        updatePane(side) {
            it.copy(
                isLoading = true,
                error = null,
                selectedPaths = emptySet(),
                archive = null,
                backStack = if (pushHistory && it.currentPath != clean && it.archive == null) {
                    (it.backStack + it.currentPath).takeLast(32)
                } else {
                    it.backStack
                },
                forwardStack = if (pushHistory) emptyList() else it.forwardStack,
                currentPath = clean,
            )
        }
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                FileSystemEngine.listDirectory(clean, useRoot)
            }
            result.onSuccess { list ->
                updatePane(side) { p ->
                    val sorted = sortEntries(list, p.sortMode, p.sortAscending)
                    p.copy(entries = sorted, isLoading = false, error = null)
                }
            }.onFailure { err ->
                updatePane(side) { p ->
                    p.copy(
                        entries = if (p.currentPath == clean) emptyList() else p.entries,
                        isLoading = false,
                        error = err.message ?: "Failed to list $clean",
                    )
                }
            }
        }
    }

    fun navigateUp(side: PaneSide): Boolean {
        val p = pane(side)
        val archive = p.archive
        if (archive != null) {
            if (archive.innerDir.isNotEmpty()) {
                val parentInner = archive.innerDir.trim('/').substringBeforeLast('/', "")
                updatePane(side) {
                    it.copy(
                        archive = archive.copy(innerDir = parentInner),
                        selectedPaths = emptySet(),
                    )
                }
                reloadArchivePane(side)
            } else {
                val exitDir = FileSystemEngine.parentOf(archive.archivePath)
                updatePane(side) { it.copy(archive = null, selectedPaths = emptySet()) }
                loadPane(side, exitDir, pushHistory = false)
            }
            return true
        }
        if (p.currentPath == "/") return false
        loadPane(side, FileSystemEngine.parentOf(p.currentPath), pushHistory = true)
        return true
    }

    fun navigateBack(side: PaneSide): Boolean {
        val p = pane(side)
        if (p.archive != null) {
            return navigateUp(side)
        }
        val prev = p.backStack.lastOrNull() ?: return false
        updatePane(side) {
            it.copy(
                backStack = it.backStack.dropLast(1),
                forwardStack = (it.forwardStack + it.currentPath).takeLast(32),
            )
        }
        loadPane(side, prev, pushHistory = false)
        return true
    }

    fun exitArchive(side: PaneSide) {
        val archive = pane(side).archive ?: return
        val parentDir = FileSystemEngine.parentOf(archive.archivePath)
        updatePane(side) { it.copy(archive = null, selectedPaths = emptySet()) }
        loadPane(side, parentDir, pushHistory = false)
    }

    private fun reloadArchivePane(side: PaneSide) {
        val p = pane(side)
        val archive = p.archive ?: return
        updatePane(side) { it.copy(isLoading = true, error = null) }
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                ArchiveEngine.listArchiveEntries(File(archive.stagedFilePath), archive.innerDir)
            }
            result.onSuccess { list ->
                updatePane(side) { st ->
                    st.copy(
                        entries = sortEntries(list, st.sortMode, st.sortAscending),
                        isLoading = false,
                        error = null,
                    )
                }
            }.onFailure { err ->
                updatePane(side) { st ->
                    st.copy(isLoading = false, error = err.message ?: "Archive read failed")
                }
            }
        }
    }

    fun toggleSelect(side: PaneSide, path: String) {
        setActivePane(side)
        updatePane(side) { p ->
            val next = if (path in p.selectedPaths) p.selectedPaths - path else p.selectedPaths + path
            p.copy(selectedPaths = next)
        }
    }

    fun selectAll(side: PaneSide) {
        val visible = visibleEntries(pane(side))
        updatePane(side) { it.copy(selectedPaths = visible.map { e -> e.path }.toSet()) }
    }

    fun invertSelection(side: PaneSide) {
        val visible = visibleEntries(pane(side)).map { it.path }.toSet()
        updatePane(side) { p ->
            p.copy(selectedPaths = visible - p.selectedPaths)
        }
    }

    fun clearSelection(side: PaneSide) {
        updatePane(side) { it.copy(selectedPaths = emptySet()) }
    }

    fun setFilter(side: PaneSide, query: String) {
        updatePane(side) { it.copy(filterQuery = query) }
    }

    fun setSort(mode: SortMode, ascending: Boolean) {
        val side = _uiState.value.activePane
        updatePane(side) { p ->
            p.copy(
                sortMode = mode,
                sortAscending = ascending,
                entries = sortEntries(p.entries, mode, ascending),
            )
        }
        dismissDialog()
    }

    fun toggleShowHidden() {
        val side = _uiState.value.activePane
        updatePane(side) { it.copy(showHidden = !it.showHidden) }
    }

    fun visibleEntries(pane: PaneState): List<FileEntry> {
        val q = pane.filterQuery.trim()
        return pane.entries.filter { entry ->
            (pane.showHidden || !entry.name.startsWith('.')) &&
                (q.isEmpty() || entry.name.contains(q, ignoreCase = true))
        }
    }

    private fun sortEntries(entries: List<FileEntry>, mode: SortMode, asc: Boolean): List<FileEntry> {
        val comparator: Comparator<FileEntry> = when (mode) {
            SortMode.NAME -> compareBy { it.name.lowercase(Locale.ROOT) }
            SortMode.SIZE -> compareBy { it.size }
            SortMode.DATE -> compareBy { it.lastModified }
            SortMode.TYPE -> compareBy<FileEntry> {
                it.name.substringAfterLast('.', "").lowercase(Locale.ROOT)
            }.thenBy { it.name.lowercase(Locale.ROOT) }
        }
        val ordered = if (asc) comparator else comparator.reversed()
        return entries.sortedWith(compareBy<FileEntry> { !it.isDirectory }.then(ordered))
    }

    fun onEntryClick(
        side: PaneSide,
        entry: FileEntry,
        onFlashModule: (Uri) -> Unit = {},
    ) {
        setActivePane(side)
        val p = pane(side)
        if (p.selectedPaths.isNotEmpty()) {
            toggleSelect(side, entry.path)
            return
        }

        val archive = p.archive
        if (archive != null && entry.isArchiveEntry) {
            if (entry.isDirectory) {
                updatePane(side) {
                    it.copy(
                        archive = archive.copy(innerDir = entry.archiveEntryPath.orEmpty()),
                        selectedPaths = emptySet(),
                    )
                }
                reloadArchivePane(side)
            } else {
                openArchiveEntry(archive, entry)
            }
            return
        }

        if (entry.isDirectory) {
            loadPane(side, entry.path, pushHistory = true)
            return
        }

        when (FileSystemEngine.classifyFile(entry)) {
            FileCategory.APK -> openApkInspector(entry)
            FileCategory.ARCHIVE -> openArchiveInPane(side, entry)
            FileCategory.IMAGE -> openImageViewer(entry)
            FileCategory.SCRIPT -> openScriptActionDialog(entry)
            FileCategory.CODE, FileCategory.TEXT -> openTextEditor(entry)
            else -> {
                val isZip = ArchiveEngine.isZipLike(entry.name)
                viewModelScope.launch {
                    val isModule = if (isZip) {
                        withContext(Dispatchers.IO) {
                            FileSystemEngine.stageToCache(entry.path, _uiState.value.isRootEnabled, "fm_probe")
                                .map { f -> ArchiveEngine.isKsuModuleZip(f).also { f.delete() } }
                                .getOrDefault(false)
                        }
                    } else false
                    _uiState.update { it.copy(activeDialog = FileManagerDialog.OpenAs(entry, isModule)) }
                }
            }
        }
    }

    fun onEntryLongClick(side: PaneSide, entry: FileEntry) {
        setActivePane(side)
        _uiState.update { it.copy(activeDialog = FileManagerDialog.ItemMenu(entry)) }
    }

    fun openDialog(dialog: FileManagerDialog) {
        _uiState.update { it.copy(activeDialog = dialog) }
    }

    fun dismissDialog() {
        searchJob?.cancel()
        _uiState.update { it.copy(activeDialog = null) }
    }

    fun consumeToast() {
        _uiState.update { it.copy(toastMessage = null) }
    }

    fun showToast(msg: String) {
        _uiState.update { it.copy(toastMessage = msg) }
    }

    private fun runBusy(label: String, block: suspend () -> Unit) {
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, busyLabel = label) }
            try {
                block()
            } finally {
                _uiState.update { it.copy(isBusy = false, busyLabel = "") }
            }
        }
    }

    fun selectedOrSingleEntries(): List<FileEntry> {
        val p = _uiState.value.activePaneState
        if (p.selectedPaths.isEmpty()) return emptyList()
        return p.entries.filter { it.path in p.selectedPaths }
    }

    fun copyToOpposite(entries: List<FileEntry> = selectedOrSingleEntries()) {
        if (entries.isEmpty()) return
        val srcPane = _uiState.value.activePaneState
        val dstPane = _uiState.value.oppositePaneState
        val useRoot = _uiState.value.isRootEnabled

        // Inside archive -> extract selected entries to opposite pane.
        val srcArchive = srcPane.archive
        if (srcArchive != null) {
            extractArchiveEntries(srcArchive, entries.mapNotNull { it.archiveEntryPath }, dstPane.currentPath)
            return
        }
        // Opposite pane is a modifiable ZIP -> add files to that ZIP!
        val dstArchive = dstPane.archive
        if (dstArchive != null && dstArchive.isModifiableZip) {
            runBusy(ksuApp.getString(R.string.fm_add_to_archive)) {
                val res = withContext(Dispatchers.IO) {
                    runCatching {
                        val f = File(dstArchive.stagedFilePath)
                        ArchiveEngine.addFilesToZip(f, entries.map { it.path }, dstArchive.innerDir, useRoot).getOrThrow()
                        FileSystemEngine.syncFileToDestination(f, dstArchive.archivePath, dstArchive.isRootSource).getOrThrow()
                    }
                }
                res.onSuccess {
                    showToast(ksuApp.getString(R.string.fm_op_success))
                    refreshPane(dstPane.side)
                }.onFailure {
                    showToast(ksuApp.getString(R.string.fm_op_failed, it.message ?: "zip"))
                }
            }
            return
        }

        if (dstPane.archive != null) return
        runBusy(ksuApp.getString(R.string.fm_copy_to_other)) {
            val res = withContext(Dispatchers.IO) {
                FileSystemEngine.copyItems(entries.map { it.path }, dstPane.currentPath, useRoot)
            }
            res.onSuccess {
                showToast(ksuApp.getString(R.string.fm_op_success))
                clearSelection(srcPane.side)
                refreshBoth()
            }.onFailure {
                showToast(ksuApp.getString(R.string.fm_op_failed, it.message ?: "error"))
            }
        }
    }

    fun moveToOpposite(entries: List<FileEntry> = selectedOrSingleEntries()) {
        if (entries.isEmpty()) return
        val srcPane = _uiState.value.activePaneState
        val dstPane = _uiState.value.oppositePaneState
        if (srcPane.archive != null || dstPane.archive != null) return
        val useRoot = _uiState.value.isRootEnabled
        runBusy(ksuApp.getString(R.string.fm_move_to_other)) {
            val res = withContext(Dispatchers.IO) {
                FileSystemEngine.moveItems(entries.map { it.path }, dstPane.currentPath, useRoot)
            }
            res.onSuccess {
                showToast(ksuApp.getString(R.string.fm_op_success))
                clearSelection(srcPane.side)
                refreshBoth()
            }.onFailure {
                showToast(ksuApp.getString(R.string.fm_op_failed, it.message ?: "error"))
            }
        }
    }

    fun deleteEntries(entries: List<FileEntry>) {
        if (entries.isEmpty()) return
        dismissDialog()
        val active = _uiState.value.activePaneState
        val archive = active.archive
        val useRoot = _uiState.value.isRootEnabled
        runBusy(ksuApp.getString(R.string.fm_delete)) {
            val res = withContext(Dispatchers.IO) {
                if (archive != null && archive.isModifiableZip) {
                    val f = File(archive.stagedFilePath)
                    val targetPaths = entries.mapNotNull { it.archiveEntryPath }.toSet()
                    ArchiveEngine.deleteEntriesFromZip(f, targetPaths).getOrThrow()
                    FileSystemEngine.syncFileToDestination(f, archive.archivePath, archive.isRootSource)
                } else {
                    FileSystemEngine.deleteItems(entries.map { it.path }, useRoot)
                }
            }
            res.onSuccess {
                showToast(ksuApp.getString(R.string.fm_op_success))
                clearSelection(active.side)
                refreshPane(active.side)
            }.onFailure {
                showToast(ksuApp.getString(R.string.fm_op_failed, it.message ?: "error"))
            }
        }
    }

    fun renameEntry(entry: FileEntry, newName: String) {
        dismissDialog()
        val useRoot = _uiState.value.isRootEnabled
        runBusy(ksuApp.getString(R.string.fm_rename)) {
            val res = withContext(Dispatchers.IO) {
                FileSystemEngine.renameItem(entry.path, newName, useRoot)
            }
            res.onSuccess {
                showToast(ksuApp.getString(R.string.fm_op_success))
                refreshBoth()
            }.onFailure {
                showToast(ksuApp.getString(R.string.fm_op_failed, it.message ?: "error"))
            }
        }
    }

    fun batchRename(
        entries: List<FileEntry>,
        prefix: String,
        suffix: String,
        find: String,
        replace: String,
        addNumber: Boolean,
    ) {
        dismissDialog()
        val useRoot = _uiState.value.isRootEnabled
        runBusy(ksuApp.getString(R.string.fm_batch_rename)) {
            val res = withContext(Dispatchers.IO) {
                runCatching {
                    entries.forEachIndexed { idx, entry ->
                        val newName = computeBatchRename(entry.name, idx + 1, prefix, suffix, find, replace, addNumber)
                        if (newName != entry.name && newName.isNotBlank()) {
                            FileSystemEngine.renameItem(entry.path, newName, useRoot).getOrThrow()
                        }
                    }
                }
            }
            res.onSuccess {
                showToast(ksuApp.getString(R.string.fm_op_success))
                clearSelection(_uiState.value.activePane)
                refreshBoth()
            }.onFailure {
                showToast(ksuApp.getString(R.string.fm_op_failed, it.message ?: "error"))
            }
        }
    }

    fun createNewItem(kind: NewItemKind, name: String, symlinkTarget: String = "") {
        dismissDialog()
        val p = _uiState.value.activePaneState
        if (p.archive != null) return
        val useRoot = _uiState.value.isRootEnabled
        runBusy(ksuApp.getString(R.string.fm_new_item)) {
            val res = withContext(Dispatchers.IO) {
                when (kind) {
                    NewItemKind.FOLDER -> FileSystemEngine.createDirectory(p.currentPath, name, useRoot)
                    NewItemKind.FILE -> FileSystemEngine.createFile(p.currentPath, name, useRoot)
                    NewItemKind.SYMLINK -> FileSystemEngine.createSymlink(p.currentPath, name, symlinkTarget, useRoot)
                }
            }
            res.onSuccess {
                showToast(ksuApp.getString(R.string.fm_op_success))
                refreshPane(p.side)
            }.onFailure {
                showToast(ksuApp.getString(R.string.fm_op_failed, it.message ?: "error"))
            }
        }
    }

    fun openPermissionsDialog(entries: List<FileEntry>) {
        if (entries.isEmpty()) return
        val useRoot = _uiState.value.isRootEnabled
        _uiState.update { it.copy(activeDialog = FileManagerDialog.Permissions(entries)) }
        if (useRoot && entries.size == 1) {
            viewModelScope.launch {
                val ctx = withContext(Dispatchers.IO) {
                    FileSystemEngine.getSelinuxContext(entries.first().path, true)
                }
                _uiState.update { state ->
                    val cur = state.activeDialog as? FileManagerDialog.Permissions ?: return@update state
                    state.copy(activeDialog = cur.copy(selinuxContext = ctx))
                }
            }
        }
    }

    fun applyPermissions(
        entries: List<FileEntry>,
        octal: String,
        owner: String,
        group: String,
        selinuxContext: String,
        recursive: Boolean,
    ) {
        dismissDialog()
        val useRoot = _uiState.value.isRootEnabled
        runBusy(ksuApp.getString(R.string.fm_permissions)) {
            val res = withContext(Dispatchers.IO) {
                FileSystemEngine.applyPermissions(
                    paths = entries.map { it.path },
                    octalMode = octal,
                    owner = owner,
                    group = group,
                    selinuxContext = selinuxContext,
                    recursive = recursive,
                    useRoot = useRoot,
                )
            }
            res.onSuccess {
                showToast(ksuApp.getString(R.string.fm_op_success))
                refreshBoth()
            }.onFailure {
                showToast(ksuApp.getString(R.string.fm_op_failed, it.message ?: "error"))
            }
        }
    }

    fun openProperties(entry: FileEntry) {
        val useRoot = _uiState.value.isRootEnabled
        val initial = FilePropertiesInfo(entry = entry)
        _uiState.update { it.copy(activeDialog = FileManagerDialog.Properties(initial)) }
        viewModelScope.launch {
            val selinux = withContext(Dispatchers.IO) {
                if (entry.isArchiveEntry) "" else FileSystemEngine.getSelinuxContext(entry.path, useRoot)
            }
            val folderSummary = withContext(Dispatchers.IO) {
                if (entry.isDirectory && !entry.isArchiveEntry) {
                    FileSystemEngine.getDirectorySummary(entry.path, useRoot)
                } else null
            }
            _uiState.update { state ->
                val dlg = state.activeDialog as? FileManagerDialog.Properties ?: return@update state
                if (dlg.info.entry.path != entry.path) return@update state
                state.copy(
                    activeDialog = FileManagerDialog.Properties(
                        dlg.info.copy(selinuxContext = selinux, folderSummary = folderSummary),
                    ),
                )
            }
        }
    }

    fun calculateHashes(entry: FileEntry) {
        if (entry.isDirectory || entry.isArchiveEntry) return
        val useRoot = _uiState.value.isRootEnabled
        _uiState.update { state ->
            val dlg = state.activeDialog as? FileManagerDialog.Properties ?: return@update state
            state.copy(activeDialog = FileManagerDialog.Properties(dlg.info.copy(isCalculatingHashes = true)))
        }
        viewModelScope.launch {
            val res = withContext(Dispatchers.IO) {
                FileSystemEngine.computeFileHashes(entry.path, useRoot)
            }
            _uiState.update { state ->
                val dlg = state.activeDialog as? FileManagerDialog.Properties ?: return@update state
                if (dlg.info.entry.path != entry.path) return@update state
                res.fold(
                    onSuccess = { h ->
                        state.copy(
                            activeDialog = FileManagerDialog.Properties(
                                dlg.info.copy(
                                    md5 = h.md5,
                                    sha1 = h.sha1,
                                    sha256 = h.sha256,
                                    crc32 = h.crc32,
                                    isCalculatingHashes = false,
                                ),
                            ),
                        )
                    },
                    onFailure = {
                        state.copy(
                            activeDialog = FileManagerDialog.Properties(
                                dlg.info.copy(isCalculatingHashes = false),
                            ),
                            toastMessage = ksuApp.getString(R.string.fm_op_failed, it.message ?: "hash"),
                        )
                    },
                )
            }
        }
    }

    fun remount(writable: Boolean) {
        val path = _uiState.value.activePaneState.currentPath
        if (!_uiState.value.isRootEnabled) {
            showToast(ksuApp.getString(R.string.fm_root_unavailable))
            return
        }
        runBusy(if (writable) "RW" else "RO") {
            val res = withContext(Dispatchers.IO) {
                FileSystemEngine.remountMountPoint(path, writable)
            }
            res.onSuccess { mp ->
                showToast(ksuApp.getString(R.string.fm_remount_success, mp, if (writable) "RW" else "RO"))
            }.onFailure {
                showToast(ksuApp.getString(R.string.fm_remount_failed, path))
            }
        }
    }

    fun openArchiveInPane(side: PaneSide, entry: FileEntry) {
        dismissDialog()
        val useRoot = _uiState.value.isRootEnabled
        runBusy(ksuApp.getString(R.string.fm_archive_mode)) {
            val stagedRes = withContext(Dispatchers.IO) {
                FileSystemEngine.stageToCache(entry.path, useRoot, "fm_archives")
            }
            stagedRes.onSuccess { staged ->
                val isZip = ArchiveEngine.isZipLike(entry.name)
                val isModule = withContext(Dispatchers.IO) { ArchiveEngine.isKsuModuleZip(staged) }
                updatePane(side) {
                    it.copy(
                        selectedPaths = emptySet(),
                        filterQuery = "",
                        archive = ArchiveSession(
                            archivePath = entry.path,
                            stagedFilePath = staged.absolutePath,
                            isRootSource = useRoot,
                            innerDir = "",
                            isModifiableZip = isZip,
                            isKsuModule = isModule,
                        ),
                    )
                }
                reloadArchivePane(side)
            }.onFailure {
                showToast(ksuApp.getString(R.string.fm_op_failed, it.message ?: "archive"))
            }
        }
    }

    fun extractArchiveEntries(archive: ArchiveSession, entryPaths: List<String>?, destDir: String) {
        val useRoot = _uiState.value.isRootEnabled
        runBusy(ksuApp.getString(R.string.fm_extract)) {
            val res = withContext(Dispatchers.IO) {
                ArchiveEngine.extractArchive(File(archive.stagedFilePath), entryPaths, destDir, useRoot)
            }
            res.onSuccess {
                showToast(ksuApp.getString(R.string.fm_op_success))
                refreshBoth()
            }.onFailure {
                showToast(ksuApp.getString(R.string.fm_op_failed, it.message ?: "extract"))
            }
        }
    }

    fun extractHere(entry: FileEntry) {
        dismissDialog()
        val active = _uiState.value.activePaneState
        val useRoot = _uiState.value.isRootEnabled
        val targetFolderName = entry.name.substringBeforeLast('.').ifBlank { "extracted" }
        val destDir = FileSystemEngine.joinPath(active.currentPath, targetFolderName)
        runBusy(ksuApp.getString(R.string.fm_extract)) {
            val res = withContext(Dispatchers.IO) {
                runCatching {
                    val staged = FileSystemEngine.stageToCache(entry.path, useRoot, "fm_archives").getOrThrow()
                    try {
                        ArchiveEngine.extractArchive(staged, null, destDir, useRoot).getOrThrow()
                    } finally {
                        staged.delete()
                    }
                }
            }
            res.onSuccess {
                showToast(ksuApp.getString(R.string.fm_op_success))
                refreshPane(active.side)
            }.onFailure {
                showToast(ksuApp.getString(R.string.fm_op_failed, it.message ?: "extract"))
            }
        }
    }

    fun compressEntries(entries: List<FileEntry>, baseName: String, format: CompressFormat) {
        dismissDialog()
        val active = _uiState.value.activePaneState
        if (active.archive != null || entries.isEmpty()) return
        val useRoot = _uiState.value.isRootEnabled
        val fileName = if (baseName.endsWith(".${format.ext}", ignoreCase = true)) {
            baseName
        } else {
            "$baseName.${format.ext}"
        }
        val outPath = FileSystemEngine.joinPath(active.currentPath, fileName)
        runBusy(ksuApp.getString(R.string.fm_compress)) {
            val res = withContext(Dispatchers.IO) {
                ArchiveEngine.compressItems(entries.map { it.path }, outPath, format, useRoot)
            }
            res.onSuccess {
                showToast(ksuApp.getString(R.string.fm_op_success))
                clearSelection(active.side)
                refreshPane(active.side)
            }.onFailure {
                showToast(ksuApp.getString(R.string.fm_op_failed, it.message ?: "compress"))
            }
        }
    }

    fun stageAndFlashModule(entry: FileEntry, onFlash: (Uri) -> Unit) {
        dismissDialog()
        val useRoot = _uiState.value.isRootEnabled
        runBusy(ksuApp.getString(R.string.fm_flash_module)) {
            val staged = withContext(Dispatchers.IO) {
                FileSystemEngine.stageToCache(entry.path, useRoot, "fm_modules")
            }
            staged.onSuccess { file ->
                onFlash(Uri.fromFile(file))
            }.onFailure {
                showToast(ksuApp.getString(R.string.fm_op_failed, it.message ?: "module"))
            }
        }
    }

    fun openTextEditor(entry: FileEntry, encoding: String = "UTF-8") {
        dismissDialog()
        val useRoot = _uiState.value.isRootEnabled
        runBusy(ksuApp.getString(R.string.fm_editor_title)) {
            val res = withContext(Dispatchers.IO) {
                FileSystemEngine.readFileBytes(entry.path, useRoot, maxBytes = 2 * 1024 * 1024)
            }
            res.onSuccess { bytes ->
                val isAxml = entry.name.lowercase(Locale.ROOT).endsWith(".xml") && AxmlDecoder.isBinaryXml(bytes)
                val decoded = if (isAxml) {
                    AxmlDecoder.decode(bytes)
                } else {
                    String(bytes, runCatching { Charset.forName(encoding) }.getOrDefault(Charsets.UTF_8))
                }
                _uiState.update {
                    it.copy(
                        textEditor = TextEditorState(
                            title = entry.name,
                            sourcePath = entry.path,
                            isRoot = useRoot,
                            content = decoded,
                            originalContent = decoded,
                            encoding = encoding,
                            readOnly = isAxml,
                            isAxmlDecoded = isAxml,
                        ),
                    )
                }
            }.onFailure {
                showToast(ksuApp.getString(R.string.fm_op_failed, it.message ?: "read"))
            }
        }
    }

    private fun openArchiveEntry(archive: ArchiveSession, entry: FileEntry) {
        val entryPath = entry.archiveEntryPath ?: return
        val lower = entry.name.lowercase(Locale.ROOT)
        runBusy(entry.name) {
            val bytesRes = withContext(Dispatchers.IO) {
                ArchiveEngine.readArchiveEntryBytes(File(archive.stagedFilePath), entryPath, 2 * 1024 * 1024)
            }
            bytesRes.onSuccess { bytes ->
                when {
                    lower.endsWith(".png") || lower.endsWith(".jpg") || lower.endsWith(".jpeg") || lower.endsWith(".webp") -> {
                        val imgFile = withContext(Dispatchers.IO) {
                            File(ksuApp.cacheDir, "fm_img_${System.currentTimeMillis()}_${entry.name.replace('/', '_')}")
                                .apply { writeBytes(bytes) }
                        }
                        _uiState.update {
                            it.copy(
                                imageViewer = ImageViewerState(
                                    title = entry.name,
                                    displayFilePath = imgFile.absolutePath,
                                    sizeBytes = bytes.size.toLong(),
                                ),
                            )
                        }
                    }
                    lower.endsWith(".xml") && AxmlDecoder.isBinaryXml(bytes) -> {
                        val xml = withContext(Dispatchers.Default) { AxmlDecoder.decode(bytes) }
                        _uiState.update {
                            it.copy(
                                textEditor = TextEditorState(
                                    title = entry.name,
                                    sourcePath = entry.path,
                                    isRoot = archive.isRootSource,
                                    archivePath = archive.archivePath,
                                    archiveEntryPath = entryPath,
                                    archiveStagedPath = archive.stagedFilePath,
                                    content = xml,
                                    originalContent = xml,
                                    readOnly = true,
                                    isAxmlDecoded = true,
                                ),
                            )
                        }
                    }
                    FileSystemEngine.isLikelyText(entry) || lower.endsWith(".arsc").not() && looksLikeText(bytes) -> {
                        val content = bytes.toString(Charsets.UTF_8)
                        _uiState.update {
                            it.copy(
                                textEditor = TextEditorState(
                                    title = entry.name,
                                    sourcePath = entry.path,
                                    isRoot = archive.isRootSource,
                                    archivePath = archive.archivePath,
                                    archiveEntryPath = entryPath,
                                    archiveStagedPath = archive.stagedFilePath,
                                    content = content,
                                    originalContent = content,
                                    readOnly = !archive.isModifiableZip,
                                ),
                            )
                        }
                    }
                    else -> {
                        val hexFile = withContext(Dispatchers.IO) {
                            File(ksuApp.cacheDir, "fm_hex_${System.currentTimeMillis()}_${entry.name.replace('/', '_')}")
                                .apply { writeBytes(bytes) }
                        }
                        openHexViewer(
                            FileEntry(
                                name = entry.name,
                                path = hexFile.absolutePath,
                                isDirectory = false,
                                size = bytes.size.toLong(),
                            ),
                            forceNonRoot = true,
                            isArchiveReadOnly = true,
                        )
                    }
                }
            }.onFailure {
                showToast(ksuApp.getString(R.string.fm_op_failed, it.message ?: "entry"))
            }
        }
    }

    private fun looksLikeText(bytes: ByteArray): Boolean {
        if (bytes.isEmpty()) return true
        val sample = minOf(bytes.size, 1024)
        var nonPrintable = 0
        for (i in 0 until sample) {
            val b = bytes[i].toInt() and 0xFF
            if (b == 0) return false
            if (b < 0x09 || (b in 0x0E..0x1F)) nonPrintable++
        }
        return nonPrintable * 10 < sample
    }

    fun updateEditorContent(newContent: String) {
        _uiState.update { state ->
            val ed = state.textEditor ?: return@update state
            if (ed.readOnly || ed.content == newContent) return@update state
            state.copy(
                textEditor = ed.copy(
                    undoStack = (ed.undoStack + ed.content).takeLast(30),
                    redoStack = emptyList(),
                    content = newContent,
                ),
            )
        }
    }

    fun editorUndo() {
        _uiState.update { state ->
            val ed = state.textEditor ?: return@update state
            val prev = ed.undoStack.lastOrNull() ?: return@update state
            state.copy(
                textEditor = ed.copy(
                    content = prev,
                    undoStack = ed.undoStack.dropLast(1),
                    redoStack = (ed.redoStack + ed.content).takeLast(30),
                ),
            )
        }
    }

    fun editorRedo() {
        _uiState.update { state ->
            val ed = state.textEditor ?: return@update state
            val next = ed.redoStack.lastOrNull() ?: return@update state
            state.copy(
                textEditor = ed.copy(
                    content = next,
                    redoStack = ed.redoStack.dropLast(1),
                    undoStack = (ed.undoStack + ed.content).takeLast(30),
                ),
            )
        }
    }

    fun setEditorEncoding(encoding: String) {
        val ed = _uiState.value.textEditor ?: return
        if (ed.archivePath != null || ed.isAxmlDecoded) return
        viewModelScope.launch {
            val bytes = withContext(Dispatchers.IO) {
                FileSystemEngine.readFileBytes(ed.sourcePath, ed.isRoot, 2 * 1024 * 1024).getOrNull()
            } ?: return@launch
            val text = String(bytes, runCatching { Charset.forName(encoding) }.getOrDefault(Charsets.UTF_8))
            _uiState.update { state ->
                val cur = state.textEditor ?: return@update state
                state.copy(textEditor = cur.copy(content = text, originalContent = text, encoding = encoding, undoStack = emptyList(), redoStack = emptyList()))
            }
        }
    }

    fun saveEditor() {
        val ed = _uiState.value.textEditor ?: return
        if (ed.readOnly || ed.isSaving) return
        _uiState.update { it.copy(textEditor = ed.copy(isSaving = true)) }
        viewModelScope.launch {
            val charset = runCatching { Charset.forName(ed.encoding) }.getOrDefault(Charsets.UTF_8)
            val bytes = ed.content.toByteArray(charset)
            val res = withContext(Dispatchers.IO) {
                if (ed.archivePath != null && ed.archiveEntryPath != null && ed.archiveStagedPath != null) {
                    val f = File(ed.archiveStagedPath)
                    ArchiveEngine.updateEntryInZip(f, ed.archiveEntryPath, bytes).getOrThrow()
                    FileSystemEngine.syncFileToDestination(f, ed.archivePath, ed.isRoot)
                } else {
                    FileSystemEngine.writeFileBytes(ed.sourcePath, bytes, ed.isRoot)
                }
            }
            res.onSuccess {
                _uiState.update { state ->
                    val cur = state.textEditor ?: return@update state
                    state.copy(
                        textEditor = cur.copy(originalContent = cur.content, isSaving = false),
                        toastMessage = ksuApp.getString(R.string.fm_editor_saved),
                    )
                }
                refreshBoth()
            }.onFailure { err ->
                _uiState.update { state ->
                    val cur = state.textEditor ?: return@update state
                    state.copy(
                        textEditor = cur.copy(isSaving = false),
                        toastMessage = ksuApp.getString(R.string.fm_editor_save_failed, err.message ?: "error"),
                    )
                }
            }
        }
    }

    fun closeTextEditor() {
        _uiState.update { it.copy(textEditor = null) }
    }

    fun openHexViewer(entry: FileEntry, forceNonRoot: Boolean = false, isArchiveReadOnly: Boolean = false) {
        dismissDialog()
        val useRoot = if (forceNonRoot) false else _uiState.value.isRootEnabled
        runBusy(ksuApp.getString(R.string.fm_hex_title)) {
            val (size, bytes) = withContext(Dispatchers.IO) {
                val total = FileSystemEngine.getFileSize(entry.path, useRoot)
                val chunk = FileSystemEngine.readHexChunk(entry.path, 0L, 4096, useRoot).getOrDefault(ByteArray(0))
                total to chunk
            }
            _uiState.update {
                it.copy(
                    hexViewer = HexViewerState(
                        title = entry.name,
                        sourcePath = entry.path,
                        isRoot = useRoot,
                        totalSize = size,
                        pageOffset = 0L,
                        bytes = bytes,
                        isArchiveReadOnly = isArchiveReadOnly,
                    ),
                )
            }
        }
    }

    fun loadHexPage(offset: Long, highlightOffset: Long? = null) {
        val hex = _uiState.value.hexViewer ?: return
        val aligned = ((offset.coerceIn(0L, (hex.totalSize - 1).coerceAtLeast(0L))) / hex.pageSize) * hex.pageSize
        _uiState.update { it.copy(hexViewer = hex.copy(isLoading = true)) }
        viewModelScope.launch {
            val bytes = withContext(Dispatchers.IO) {
                FileSystemEngine.readHexChunk(hex.sourcePath, aligned, hex.pageSize, hex.isRoot).getOrDefault(ByteArray(0))
            }
            _uiState.update { state ->
                val cur = state.hexViewer ?: return@update state
                state.copy(
                    hexViewer = cur.copy(
                        pageOffset = aligned,
                        bytes = bytes,
                        isLoading = false,
                        highlightOffset = highlightOffset,
                    ),
                )
            }
        }
    }

    fun searchHex(query: String, isHexMode: Boolean) {
        val hex = _uiState.value.hexViewer ?: return
        val needle = if (isHexMode) {
            val cleaned = query.replace(" ", "").trim()
            if (cleaned.isEmpty() || cleaned.length % 2 != 0) return
            runCatching {
                ByteArray(cleaned.length / 2) { i ->
                    cleaned.substring(i * 2, i * 2 + 2).toInt(16).toByte()
                }
            }.getOrNull() ?: return
        } else {
            query.toByteArray(Charsets.UTF_8)
        }
        val start = (hex.highlightOffset ?: hex.pageOffset) + 1L
        viewModelScope.launch {
            val found = withContext(Dispatchers.IO) {
                FileSystemEngine.searchHexPattern(hex.sourcePath, needle, start, hex.isRoot)
                    ?: FileSystemEngine.searchHexPattern(hex.sourcePath, needle, 0L, hex.isRoot)
            }
            if (found != null) {
                loadHexPage(found, highlightOffset = found)
            } else {
                showToast(ksuApp.getString(R.string.fm_search_no_results))
            }
        }
    }

    fun patchHexByte(absoluteOffset: Long, newHex: String) {
        val hex = _uiState.value.hexViewer ?: return
        if (hex.isArchiveReadOnly) return
        val value = newHex.trim().removePrefix("0x").toIntOrNull(16) ?: return
        if (value !in 0..255) return
        viewModelScope.launch {
            val res = withContext(Dispatchers.IO) {
                FileSystemEngine.patchHexByte(hex.sourcePath, absoluteOffset, value, hex.isRoot)
            }
            res.onSuccess {
                showToast(ksuApp.getString(R.string.fm_hex_saved))
                loadHexPage(hex.pageOffset, highlightOffset = absoluteOffset)
            }.onFailure {
                showToast(ksuApp.getString(R.string.fm_op_failed, it.message ?: "patch"))
            }
        }
    }

    fun closeHexViewer() {
        _uiState.update { it.copy(hexViewer = null) }
    }

    fun openImageViewer(entry: FileEntry) {
        dismissDialog()
        val useRoot = _uiState.value.isRootEnabled
        runBusy(entry.name) {
            val res = withContext(Dispatchers.IO) {
                if (useRoot) FileSystemEngine.stageToCache(entry.path, true, "fm_images")
                else Result.success(File(entry.path))
            }
            res.onSuccess { f ->
                _uiState.update {
                    it.copy(
                        imageViewer = ImageViewerState(
                            title = entry.name,
                            displayFilePath = f.absolutePath,
                            sizeBytes = entry.size,
                        ),
                    )
                }
            }.onFailure {
                showToast(ksuApp.getString(R.string.fm_op_failed, it.message ?: "image"))
            }
        }
    }

    fun closeImageViewer() {
        _uiState.update { it.copy(imageViewer = null) }
    }

    fun compareSelectedFiles() {
        val activeSelected = _uiState.value.activePaneState.let { p ->
            p.entries.filter { it.path in p.selectedPaths && !it.isDirectory }
        }
        val oppositeSelected = _uiState.value.oppositePaneState.let { p ->
            p.entries.filter { it.path in p.selectedPaths && !it.isDirectory }
        }
        val pair = when {
            activeSelected.size == 2 -> activeSelected[0] to activeSelected[1]
            activeSelected.size == 1 && oppositeSelected.size == 1 -> activeSelected[0] to oppositeSelected[0]
            else -> {
                showToast(ksuApp.getString(R.string.fm_diff_need_two))
                return
            }
        }
        val useRoot = _uiState.value.isRootEnabled
        runBusy(ksuApp.getString(R.string.fm_diff_title)) {
            val res = withContext(Dispatchers.IO) {
                runCatching {
                    val leftBytes = FileSystemEngine.readFileBytes(pair.first.path, useRoot, 1024 * 1024).getOrThrow()
                    val rightBytes = FileSystemEngine.readFileBytes(pair.second.path, useRoot, 1024 * 1024).getOrThrow()
                    TextDiffEngine.computeDiff(leftBytes.toString(Charsets.UTF_8), rightBytes.toString(Charsets.UTF_8))
                }
            }
            res.onSuccess { (lines, added, removed) ->
                _uiState.update {
                    it.copy(
                        diffViewer = DiffViewerState(
                            leftTitle = pair.first.name,
                            rightTitle = pair.second.name,
                            lines = lines,
                            addedCount = added,
                            removedCount = removed,
                        ),
                    )
                }
            }.onFailure {
                showToast(ksuApp.getString(R.string.fm_op_failed, it.message ?: "diff"))
            }
        }
    }

    fun closeDiffViewer() {
        _uiState.update { it.copy(diffViewer = null) }
    }

    fun openApkInspector(entry: FileEntry) {
        dismissDialog()
        val useRoot = _uiState.value.isRootEnabled
        _uiState.update { it.copy(activeDialog = FileManagerDialog.ApkInspector(null, isLoading = true)) }
        viewModelScope.launch {
            val res = withContext(Dispatchers.IO) {
                runCatching {
                    val staged = FileSystemEngine.stageToCache(entry.path, useRoot, "fm_apk").getOrThrow()
                    ApkInspector.inspectApk(ksuApp, entry.path, staged).getOrThrow()
                }
            }
            _uiState.update { state ->
                if (state.activeDialog !is FileManagerDialog.ApkInspector) return@update state
                res.fold(
                    onSuccess = { info ->
                        state.copy(activeDialog = FileManagerDialog.ApkInspector(info, isLoading = false))
                    },
                    onFailure = { err ->
                        state.copy(activeDialog = FileManagerDialog.ApkInspector(null, isLoading = false, error = err.message))
                    },
                )
            }
        }
    }

    fun installApk(context: Context, stagedPath: String) {
        val stagedFile = File(stagedPath)
        if (_uiState.value.isRootEnabled) {
            _uiState.update { state ->
                val cur = state.activeDialog as? FileManagerDialog.ApkInspector ?: return@update state
                state.copy(activeDialog = cur.copy(isInstalling = true))
            }
            viewModelScope.launch {
                val (ok, msg) = withContext(Dispatchers.IO) { ApkInspector.installApkRoot(stagedFile) }
                _uiState.update { state ->
                    val cur = state.activeDialog as? FileManagerDialog.ApkInspector ?: return@update state
                    state.copy(
                        activeDialog = cur.copy(isInstalling = false),
                        toastMessage = if (ok) {
                            ksuApp.getString(R.string.fm_apk_install_ok)
                        } else {
                            ksuApp.getString(R.string.fm_apk_install_fail, msg)
                        },
                    )
                }
            }
        } else {
            openWithSystem(context, stagedFile)
        }
    }

    fun openSystemOrShare(context: Context, entry: FileEntry, share: Boolean) {
        dismissDialog()
        val useRoot = _uiState.value.isRootEnabled
        runBusy(entry.name) {
            val staged = withContext(Dispatchers.IO) {
                FileSystemEngine.stageToCache(entry.path, useRoot, "fm_share")
            }
            staged.onSuccess { file ->
                if (share) shareFile(context, file) else openWithSystem(context, file)
            }.onFailure {
                showToast(ksuApp.getString(R.string.fm_op_failed, it.message ?: "share"))
            }
        }
    }

    private fun openWithSystem(context: Context, file: File) {
        runCatching {
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            val ext = file.extension.lowercase(Locale.ROOT)
            val mime = MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext) ?: "*/*"
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, mime)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(Intent.createChooser(intent, file.name).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }.onFailure {
            showToast(ksuApp.getString(R.string.fm_op_failed, it.message ?: "intent"))
        }
    }

    private fun shareFile(context: Context, file: File) {
        runCatching {
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            val ext = file.extension.lowercase(Locale.ROOT)
            val mime = MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext) ?: "*/*"
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = mime
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(intent, file.name).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }.onFailure {
            showToast(ksuApp.getString(R.string.fm_op_failed, it.message ?: "share"))
        }
    }

    fun runSearch(nameQuery: String, contentQuery: String, isRegex: Boolean) {
        searchJob?.cancel()
        val rootDir = _uiState.value.activePaneState.currentPath
        val useRoot = _uiState.value.isRootEnabled
        _uiState.update { it.copy(activeDialog = FileManagerDialog.Search(isRunning = true, hasSearched = true)) }
        searchJob = viewModelScope.launch {
            val results = withContext(Dispatchers.IO) {
                FileSystemEngine.searchFiles(rootDir, nameQuery, contentQuery, isRegex, useRoot)
            }
            _uiState.update { state ->
                if (state.activeDialog !is FileManagerDialog.Search) return@update state
                state.copy(activeDialog = FileManagerDialog.Search(results = results, isRunning = false, hasSearched = true))
            }
        }
    }

    fun jumpToPath(path: String) {
        dismissDialog()
        loadPane(_uiState.value.activePane, path, pushHistory = true)
    }

    fun addCurrentBookmark() {
        val path = _uiState.value.activePaneState.currentPath
        val label = path.substringAfterLast('/').ifBlank { "/" }
        val custom = loadCustomBookmarks().filterNot { it.path == path } + BookmarkItem(label, path, isCustom = true)
        saveCustomBookmarks(custom)
        _uiState.update {
            it.copy(
                bookmarks = loadBookmarks(),
                toastMessage = ksuApp.getString(R.string.fm_bookmark_added),
            )
        }
    }

    fun removeCustomBookmark(path: String) {
        val custom = loadCustomBookmarks().filterNot { it.path == path }
        saveCustomBookmarks(custom)
        _uiState.update { it.copy(bookmarks = loadBookmarks()) }
    }

    private fun loadCustomBookmarks(): List<BookmarkItem> {
        val raw = prefs.getStringSet(KEY_BOOKMARKS, emptySet()).orEmpty()
        return raw.mapNotNull { line ->
            val parts = line.split('\t', limit = 2)
            if (parts.size == 2) BookmarkItem(parts[0], parts[1], isCustom = true) else null
        }.sortedBy { it.path }
    }

    private fun saveCustomBookmarks(items: List<BookmarkItem>) {
        prefs.edit().putStringSet(KEY_BOOKMARKS, items.map { "${it.label}\t${it.path}" }.toSet()).apply()
    }

    private fun loadBookmarks(): List<BookmarkItem> {
        val defaults = listOf(
            BookmarkItem("Internal Storage", "/sdcard"),
            BookmarkItem("Downloads", "/sdcard/Download"),
            BookmarkItem("Root /", "/"),
            BookmarkItem("Data ADB", "/data/adb"),
            BookmarkItem("Local Tmp", "/data/local/tmp"),
            BookmarkItem("KSU Modules", "/data/adb/modules"),
            BookmarkItem("App Data", "/data/data"),
            BookmarkItem("System", "/system"),
            BookmarkItem("Vendor", "/vendor"),
        )
        return defaults + loadCustomBookmarks()
    }

    fun openAppExtractor(includeSystem: Boolean = false) {
        _uiState.update {
            it.copy(activeDialog = FileManagerDialog.AppExtractor(isLoading = true, includeSystem = includeSystem))
        }
        viewModelScope.launch {
            val apps = withContext(Dispatchers.IO) {
                ApkInspector.listInstalledApps(ksuApp, includeSystem)
            }
            _uiState.update { state ->
                if (state.activeDialog !is FileManagerDialog.AppExtractor) return@update state
                state.copy(
                    activeDialog = FileManagerDialog.AppExtractor(
                        apps = apps,
                        isLoading = false,
                        includeSystem = includeSystem,
                    ),
                )
            }
        }
    }

    fun extractInstalledApp(app: com.sukisu.nova.ui.screen.filemanager.InstalledAppEntry) {
        val destDir = _uiState.value.activePaneState.currentPath
        val useRoot = _uiState.value.isRootEnabled
        val safeName = "${app.appName.replace(Regex("[^a-zA-Z0-9._-]"), "_")}_${app.packageName}.apk"
        val destPath = FileSystemEngine.joinPath(destDir, safeName)
        runBusy(ksuApp.getString(R.string.fm_extract_apps)) {
            val res = withContext(Dispatchers.IO) {
                runCatching {
                    if (useRoot) {
                        val shell = com.sukisu.nova.ui.util.getRootShell(globalMnt = true)
                        val r = shell.newJob().add("cp -f '${app.apkPath.replace("'", "'\\''")}' '${destPath.replace("'", "'\\''")}'")
                            .to(ArrayList<String>(), ArrayList<String>()).exec()
                        check(r.isSuccess) { r.err.joinToString("\n").ifBlank { "cp failed" } }
                    } else {
                        File(app.apkPath).copyTo(File(destPath), overwrite = true)
                    }
                }
            }
            res.onSuccess {
                showToast(ksuApp.getString(R.string.fm_extract_app_done, destPath))
                refreshPane(_uiState.value.activePane)
            }.onFailure {
                showToast(ksuApp.getString(R.string.fm_op_failed, it.message ?: "apk"))
            }
        }
    }

    private fun loadScriptEnvMode(): ScriptEnvMode {
        val raw = prefs.getString(KEY_SCRIPT_ENV_MODE, ScriptEnvMode.SYSTEM.name)
        return runCatching { ScriptEnvMode.valueOf(raw ?: ScriptEnvMode.SYSTEM.name) }
            .getOrDefault(ScriptEnvMode.SYSTEM)
    }

    private fun loadScriptExecRoot(): Boolean =
        prefs.getBoolean(KEY_SCRIPT_EXEC_ROOT, _uiState.value.isRootEnabled)

    fun openScriptActionDialog(entry: FileEntry) {
        _uiState.update {
            it.copy(
                activeDialog = FileManagerDialog.ScriptAction(
                    entry = entry,
                    envMode = loadScriptEnvMode(),
                    executeAsRoot = loadScriptExecRoot(),
                    rcMode = RcRunMode.AUTO,
                    showPreferences = true,
                ),
            )
        }
    }

    fun updateScriptDialogPrefs(
        envMode: ScriptEnvMode? = null,
        executeAsRoot: Boolean? = null,
        rcMode: RcRunMode? = null,
        togglePreferences: Boolean = false,
    ) {
        val editor = prefs.edit()
        var changed = false
        if (envMode != null) {
            editor.putString(KEY_SCRIPT_ENV_MODE, envMode.name)
            changed = true
        }
        if (executeAsRoot != null) {
            editor.putBoolean(KEY_SCRIPT_EXEC_ROOT, executeAsRoot)
            changed = true
        }
        if (changed) editor.apply()

        _uiState.update { state ->
            val cur = state.activeDialog as? FileManagerDialog.ScriptAction ?: return@update state
            state.copy(
                activeDialog = cur.copy(
                    envMode = envMode ?: cur.envMode,
                    executeAsRoot = executeAsRoot ?: cur.executeAsRoot,
                    rcMode = rcMode ?: cur.rcMode,
                    showPreferences = if (togglePreferences) !cur.showPreferences else cur.showPreferences,
                ),
            )
        }
    }

    fun executeScript(
        entry: FileEntry,
        envMode: ScriptEnvMode,
        asRoot: Boolean,
        rcMode: RcRunMode,
    ) {
        dismissDialog()
        stopScriptProcessInternal(markStopped = false)

        val workDir = FileSystemEngine.parentOf(entry.path)
        val now = System.currentTimeMillis()
        scriptAsRoot = asRoot
        scriptShellPid = -1L
        scriptTempFiles = emptyList()

        _uiState.update {
            it.copy(
                scriptRunner = ScriptRunnerState(
                    title = entry.name,
                    scriptPath = entry.path,
                    workingDir = workDir,
                    envMode = envMode,
                    asRoot = asRoot,
                    rcMode = rcMode,
                    resolvedModeLabel = if (FileSystemEngine.isRcFile(entry.name) && rcMode == RcRunMode.INIT_RC) "INIT.RC" else "SH",
                    lines = listOf(
                        ScriptOutputLine(
                            id = scriptLineId.incrementAndGet(),
                            text = "$ ${entry.path}",
                            kind = ScriptOutputKind.SYSTEM,
                        ),
                    ),
                    partialLine = "",
                    isRunning = true,
                    exitCode = null,
                    wasStopped = false,
                    startedAtMs = now,
                    finishedAtMs = null,
                ),
            )
        }

        scriptJob = viewModelScope.launch {
            val launchResult = withContext(Dispatchers.IO) {
                ScriptExecutionEngine.launchScript(
                    scriptPath = entry.path,
                    workingDir = workDir,
                    envMode = envMode,
                    asRoot = asRoot,
                    rcMode = rcMode,
                )
            }

            if (launchResult.isFailure) {
                val msg = launchResult.exceptionOrNull()?.message ?: "Failed to launch script"
                appendScriptLine(msg, ScriptOutputKind.STDERR)
                _uiState.update { state ->
                    val cur = state.scriptRunner ?: return@update state
                    state.copy(
                        scriptRunner = cur.copy(
                            isRunning = false,
                            exitCode = -1,
                            finishedAtMs = System.currentTimeMillis(),
                        ),
                    )
                }
                return@launch
            }

            val launched = launchResult.getOrThrow()
            scriptProcess = launched.process
            scriptWriter = launched.writer
            scriptTempFiles = launched.tempFilesToClean

            _uiState.update { state ->
                val cur = state.scriptRunner ?: return@update state
                state.copy(scriptRunner = cur.copy(resolvedModeLabel = launched.resolvedModeLabel))
            }

            val exitCode = withContext(Dispatchers.IO) {
                try {
                    coroutineScope {
                        val stdoutJob = launch {
                            readScriptStream(launched.process.inputStream, ScriptOutputKind.STDOUT, capturePid = true)
                        }
                        val stderrJob = launch {
                            readScriptStream(launched.process.errorStream, ScriptOutputKind.STDERR, capturePid = false)
                        }
                        stdoutJob.join()
                        stderrJob.join()
                    }
                    runCatching { launched.process.waitFor() }.getOrDefault(-1)
                } finally {
                    val temps = scriptTempFiles
                    scriptTempFiles = emptyList()
                    ScriptExecutionEngine.cleanupTempFiles(temps, asRoot)
                    runCatching { launched.writer.close() }
                    if (scriptProcess === launched.process) {
                        scriptProcess = null
                        scriptWriter = null
                        scriptShellPid = -1L
                    }
                }
            }

            flushScriptPartialLine()
            _uiState.update { state ->
                val cur = state.scriptRunner ?: return@update state
                if (cur.wasStopped) return@update state
                state.copy(
                    scriptRunner = cur.copy(
                        isRunning = false,
                        exitCode = exitCode,
                        partialLine = "",
                        finishedAtMs = System.currentTimeMillis(),
                    ),
                )
            }
        }
    }

    private fun readScriptStream(
        stream: InputStream,
        kind: ScriptOutputKind,
        capturePid: Boolean,
    ) {
        val reader = InputStreamReader(stream, Charsets.UTF_8)
        val buffer = CharArray(2048)
        val lineBuf = StringBuilder()
        var pidCaptured = !capturePid

        try {
            while (true) {
                val read = reader.read(buffer)
                if (read < 0) break
                if (read == 0) continue

                val chunk = ScriptExecutionEngine.stripAnsi(String(buffer, 0, read))
                val completed = mutableListOf<String>()

                for (ch in chunk) {
                    when (ch) {
                        '\n' -> {
                            val line = lineBuf.toString()
                            lineBuf.clear()
                            if (!pidCaptured && line.startsWith(ScriptExecutionEngine.PID_MARKER)) {
                                scriptShellPid = line.removePrefix(ScriptExecutionEngine.PID_MARKER).trim().toLongOrNull() ?: -1L
                                pidCaptured = true
                            } else {
                                completed += line
                            }
                        }

                        '\r' -> {
                            lineBuf.clear()
                        }

                        else -> lineBuf.append(ch)
                    }
                }

                val partial = if (!pidCaptured && lineBuf.toString().startsWith(ScriptExecutionEngine.PID_MARKER)) {
                    ""
                } else {
                    lineBuf.toString()
                }
                publishScriptChunk(completed, kind, if (kind == ScriptOutputKind.STDOUT) partial else null)
            }
        } catch (_: Throwable) {
            // Stream closed on process termination/stop.
        } finally {
            val remaining = lineBuf.toString()
            if (remaining.isNotEmpty() && !(capturePid && !pidCaptured && remaining.startsWith(ScriptExecutionEngine.PID_MARKER))) {
                appendScriptLine(remaining, kind)
            }
            runCatching { reader.close() }
        }
    }

    private fun publishScriptChunk(
        completed: List<String>,
        kind: ScriptOutputKind,
        partialStdout: String?,
    ) {
        if (completed.isEmpty() && partialStdout == null) return
        synchronized(scriptLock) {
            _uiState.update { state ->
                val cur = state.scriptRunner ?: return@update state
                val newLines = if (completed.isEmpty()) {
                    cur.lines
                } else {
                    val merged = ArrayList<ScriptOutputLine>(cur.lines.size + completed.size)
                    merged.addAll(cur.lines)
                    for (text in completed) {
                        merged.add(ScriptOutputLine(scriptLineId.incrementAndGet(), text, kind))
                    }
                    if (merged.size > MAX_SCRIPT_LINES) {
                        merged.subList(merged.size - MAX_SCRIPT_LINES, merged.size).toList()
                    } else {
                        merged
                    }
                }
                state.copy(
                    scriptRunner = cur.copy(
                        lines = newLines,
                        partialLine = partialStdout ?: cur.partialLine,
                    ),
                )
            }
        }
    }

    private fun appendScriptLine(text: String, kind: ScriptOutputKind) {
        publishScriptChunk(listOf(text), kind, if (kind == ScriptOutputKind.STDOUT) "" else null)
    }

    private fun flushScriptPartialLine() {
        synchronized(scriptLock) {
            _uiState.update { state ->
                val cur = state.scriptRunner ?: return@update state
                if (cur.partialLine.isEmpty()) return@update state
                val updated = (cur.lines + ScriptOutputLine(scriptLineId.incrementAndGet(), cur.partialLine, ScriptOutputKind.STDOUT))
                    .takeLast(MAX_SCRIPT_LINES)
                state.copy(scriptRunner = cur.copy(lines = updated, partialLine = ""))
            }
        }
    }

    fun sendScriptInput(input: String, appendNewline: Boolean = true) {
        val writer = scriptWriter ?: return
        val echo = input.ifEmpty { "↵" }
        appendScriptLine("> $echo", ScriptOutputKind.INPUT)
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                writer.write(if (appendNewline) "$input\n" else input)
                writer.flush()
            }.onFailure { err ->
                appendScriptLine("stdin error: ${err.message}", ScriptOutputKind.STDERR)
            }
        }
    }

    fun stopRunningScript() {
        stopScriptProcessInternal(markStopped = true)
    }

    private fun stopScriptProcessInternal(markStopped: Boolean) {
        val proc = scriptProcess
        val pid = scriptShellPid
        val asRoot = scriptAsRoot
        val temps = scriptTempFiles
        scriptProcess = null
        scriptWriter = null
        scriptShellPid = -1L
        scriptTempFiles = emptyList()
        scriptJob?.cancel()
        scriptJob = null

        if (markStopped) {
            _uiState.update { state ->
                val cur = state.scriptRunner ?: return@update state
                val flushedLines = if (cur.partialLine.isNotEmpty()) {
                    cur.lines + ScriptOutputLine(scriptLineId.incrementAndGet(), cur.partialLine, ScriptOutputKind.STDOUT)
                } else {
                    cur.lines
                }
                state.copy(
                    scriptRunner = cur.copy(
                        lines = (flushedLines + ScriptOutputLine(
                            scriptLineId.incrementAndGet(),
                            ksuApp.getString(R.string.fm_script_stopped),
                            ScriptOutputKind.SYSTEM,
                        )).takeLast(MAX_SCRIPT_LINES),
                        partialLine = "",
                        isRunning = false,
                        wasStopped = true,
                        finishedAtMs = System.currentTimeMillis(),
                    ),
                )
            }
        }

        if (proc != null || pid > 0L || temps.isNotEmpty()) {
            viewModelScope.launch(Dispatchers.IO) {
                ScriptExecutionEngine.killScriptProcess(proc, pid, asRoot)
                ScriptExecutionEngine.cleanupTempFiles(temps, asRoot)
            }
        }
    }

    fun rerunScript() {
        val cur = _uiState.value.scriptRunner ?: return
        val entry = FileEntry(
            name = cur.title,
            path = cur.scriptPath,
            isDirectory = false,
        )
        executeScript(entry, cur.envMode, cur.asRoot, cur.rcMode)
    }

    fun clearScriptOutput() {
        synchronized(scriptLock) {
            _uiState.update { state ->
                val cur = state.scriptRunner ?: return@update state
                state.copy(scriptRunner = cur.copy(lines = emptyList(), partialLine = ""))
            }
        }
    }

    fun saveScriptOutput() {
        val cur = _uiState.value.scriptRunner ?: return
        val text = buildString {
            for (line in cur.lines) append(line.text).append('\n')
            if (cur.partialLine.isNotEmpty()) append(cur.partialLine).append('\n')
        }
        val logName = "${cur.title.substringBeforeLast('.')}.log"
        val destPath = FileSystemEngine.joinPath(cur.workingDir, logName)
        viewModelScope.launch {
            val res = withContext(Dispatchers.IO) {
                FileSystemEngine.writeFileBytes(destPath, text.toByteArray(Charsets.UTF_8), cur.asRoot)
            }
            res.onSuccess {
                showToast(ksuApp.getString(R.string.fm_script_log_saved, destPath))
                refreshPane(_uiState.value.activePane)
            }.onFailure {
                showToast(ksuApp.getString(R.string.fm_op_failed, it.message ?: "log"))
            }
        }
    }

    fun closeScriptRunner() {
        if (_uiState.value.scriptRunner?.isRunning == true) {
            stopScriptProcessInternal(markStopped = true)
        }
        _uiState.update { it.copy(scriptRunner = null) }
        refreshPane(_uiState.value.activePane)
    }

    override fun onCleared() {
        val proc = scriptProcess
        val pid = scriptShellPid
        val asRoot = scriptAsRoot
        val temps = scriptTempFiles
        scriptJob?.cancel()
        if (proc != null || pid > 0L || temps.isNotEmpty()) {
            Thread {
                ScriptExecutionEngine.killScriptProcess(proc, pid, asRoot)
                ScriptExecutionEngine.cleanupTempFiles(temps, asRoot)
            }.start()
        }
        super.onCleared()
    }

    companion object {
        private const val PREFS_NAME = "wagurisu_fm_prefs"
        private const val KEY_BOOKMARKS = "custom_bookmarks"
        private const val KEY_SCRIPT_ENV_MODE = "script_env_mode"
        private const val KEY_SCRIPT_EXEC_ROOT = "script_exec_root"
        private const val MAX_SCRIPT_LINES = 2000

        fun computeBatchRename(
            original: String,
            index: Int,
            prefix: String,
            suffix: String,
            find: String,
            replace: String,
            addNumber: Boolean,
        ): String {
            val dot = original.lastIndexOf('.')
            var stem = if (dot > 0) original.substring(0, dot) else original
            val ext = if (dot > 0) original.substring(dot) else ""
            if (find.isNotEmpty()) {
                stem = stem.replace(find, replace)
            }
            val num = if (addNumber) String.format(Locale.ROOT, "_%02d", index) else ""
            return "$prefix$stem$suffix$num$ext"
        }
    }
}
