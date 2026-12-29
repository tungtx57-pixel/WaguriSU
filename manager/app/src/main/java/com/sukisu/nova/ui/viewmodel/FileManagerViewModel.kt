package com.sukisu.nova.ui.viewmodel

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.webkit.MimeTypeMap
import androidx.core.content.FileProvider
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sukisu.nova.R
import com.sukisu.nova.ui.screen.filemanager.terminalCompletion
import com.sukisu.nova.ui.screen.terminal.TerminalService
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
import com.sukisu.nova.ui.screen.filemanager.homeKey
import com.sukisu.nova.ui.screen.filemanager.defaultHome
import com.sukisu.nova.ui.screen.filemanager.menuEntries
import com.sukisu.nova.ui.screen.filemanager.FileSystemEngine
import com.sukisu.nova.ui.screen.filemanager.HexViewerState
import com.sukisu.nova.ui.screen.filemanager.ImageViewerState
import androidx.compose.ui.graphics.Color
import com.sukisu.nova.ui.screen.filemanager.InstalledAppEntry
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
import com.sukisu.nova.ui.screen.filemanager.StorageSpaceInfo
import com.sukisu.nova.ui.screen.filemanager.TerminalPreferences
import com.sukisu.nova.ui.screen.filemanager.DocumentStats
import com.sukisu.nova.ui.screen.filemanager.EditorFontChoice
import com.sukisu.nova.ui.screen.filemanager.EditorLineEnding
import com.sukisu.nova.ui.screen.filemanager.EditorSearchMatch
import com.sukisu.nova.ui.screen.filemanager.EditorSyntaxMode
import com.sukisu.nova.ui.screen.filemanager.EditorTabSummary
import com.sukisu.nova.ui.screen.filemanager.PagedTextDocument
import com.sukisu.nova.ui.screen.filemanager.TextDiffEngine
import com.sukisu.nova.ui.screen.filemanager.TextEditorPreferences
import com.sukisu.nova.ui.screen.filemanager.TextEditorState
import com.sukisu.nova.ui.screen.filemanager.VideoViewerState
import com.sukisu.nova.ui.screen.filemanager.Vt100TerminalEmulator
import com.sukisu.nova.ui.util.rootAvailable
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.charset.Charset
import java.util.Locale
import java.util.concurrent.atomic.AtomicBoolean

class FileManagerViewModel(
    private val terminalDir: String? = null,
    private val initialRoot: Boolean? = null,
) : ViewModel() {

    private data class EditorSessionHolder(
        val tabId: String,
        val title: String,
        val sourcePath: String,
        val isRoot: Boolean,
        val archivePath: String? = null,
        val archiveEntryPath: String? = null,
        val archiveStagedPath: String? = null,
        val doc: PagedTextDocument,
        var encoding: String = "UTF-8",
        var lineEnding: EditorLineEnding = EditorLineEnding.LF,
        var syntaxMode: EditorSyntaxMode = EditorSyntaxMode.AUTO,
        var readOnly: Boolean = false,
        val isAxmlDecoded: Boolean = false,
        var isSmoothMode: Boolean = false,
        val isDiskPagedReadOnly: Boolean = false,
        var totalFileBytes: Long = 0L,
        var fileLastModifiedAtLoad: Long = 0L,
        var externalModifiedPrompt: Boolean = false,
    )

    private val _uiState = MutableStateFlow(FileManagerUiState())
    val uiState: StateFlow<FileManagerUiState> = _uiState.asStateFlow()

    private val prefs = ksuApp.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val listingJobs = mutableMapOf<PaneSide, Job>()
    private var searchJob: Job? = null

    private val editorSessions = linkedMapOf<String, EditorSessionHolder>()
    private var activeEditorTabId: String? = null
    private var editorTabSeq: Long = 0L
    private var editorSyncSeq: Long = 0L
    @Volatile private var stagedVideoPath: String? = null

    private val pinToken = Any()
    private val terminalEmulator = Vt100TerminalEmulator(initialCols = 56, initialRows = 32, reply = ::sendTerminalText)
    private var scriptJob: Job? = null
    private var snapshotTickerJob: Job? = null
    private var ptyResizeJob: Job? = null
    private val terminalWriteQueue = Channel<Pair<ScriptExecutionEngine.TerminalSessionHandle, ByteArray>>(Channel.UNLIMITED)
    @Volatile private var activeSession: ScriptExecutionEngine.TerminalSessionHandle? = null
    @Volatile private var scriptTempFiles: List<String> = emptyList()
    @Volatile private var scriptAsRoot: Boolean = false
    @Volatile private var lastTerminalCols: Int = 56
    @Volatile private var lastTerminalRows: Int = 32
    private val snapshotDirty = AtomicBoolean(false)

    private val terminalDefaultFg = Color(0xFFF2F2F2)
    private val terminalDefaultBg = Color(0xFF000000)
    private val terminalCursorBg = Color(0xFFBDBDBD)
    private val terminalCursorFg = Color(0xFF000000)

    init {
        viewModelScope.launch(Dispatchers.IO) {
            for ((handle, bytes) in terminalWriteQueue) {
                runCatching {
                    handle.outputStream.write(bytes)
                    handle.outputStream.flush()
                }
            }
        }
        viewModelScope.launch {
            if (terminalDir != null) {
                val (root, dir, pack) = withContext(Dispatchers.IO) {
                    val root = initialRoot != false && runCatching { rootAvailable() }.getOrDefault(false)
                    val dir = terminalDir.takeIf { it.startsWith("/") && (root || File(it).canRead()) }
                        ?: if (root) "/" else ksuApp.filesDir.absolutePath
                    Triple(root, dir, ScriptExecutionEngine.detectExpansionPack())
                }
                _uiState.update { it.copy(terminalPrefs = loadTerminalPreferences(), editorPrefs = loadEditorPreferences(), expansionPackLabel = pack) }
                openTerminalSimulator(dir, root)
                return@launch
            }
            val (hasRoot, rootSpace, sdSpace, extLabel) = withContext(Dispatchers.IO) {
                val root = runCatching { rootAvailable() }.getOrDefault(false)
                val rSpace = FileSystemEngine.getStorageSpace("/")
                val sSpace = FileSystemEngine.getStorageSpace("/sdcard")
                val pack = ScriptExecutionEngine.detectExpansionPack()
                Tuple4(root, rSpace, sSpace, pack)
            }
            val homeDir = loadHomeDirectory(PaneSide.LEFT, hasRoot)
            val rightStart = loadHomeDirectory(PaneSide.RIGHT, hasRoot)
            _uiState.update {
                it.copy(
                    isRootEnabled = hasRoot,
                    bookmarks = loadBookmarks(),
                    leftPane = it.leftPane.copy(currentPath = homeDir),
                    rightPane = it.rightPane.copy(currentPath = rightStart),
                    rootStorage = rootSpace,
                    internalStorage = sdSpace,
                    activeDiskInfo = FileSystemEngine.getStorageSpace(homeDir) ?: sdSpace,
                    terminalPrefs = loadTerminalPreferences(),
                    editorPrefs = loadEditorPreferences(),
                    expansionPackLabel = extLabel,
                )
            }
            loadPane(PaneSide.LEFT, homeDir, pushHistory = false)
            loadPane(PaneSide.RIGHT, rightStart, pushHistory = false)
        }
    }

    private data class Tuple4<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)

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
        if (_uiState.value.activePane == side) return
        _uiState.update { it.copy(activePane = side) }
        refreshActiveDiskInfo()
    }

    fun openDrawer() {
        _uiState.update { it.copy(showDrawer = true) }
        refreshStorageStats()
    }

    fun closeDrawer() {
        _uiState.update { it.copy(showDrawer = false) }
    }

    fun toggleInlineFilter() {
        _uiState.update { st ->
            val next = !st.inlineFilterVisible
            if (!next) {
                st.copy(
                    inlineFilterVisible = false,
                    leftPane = st.leftPane.copy(filterQuery = ""),
                    rightPane = st.rightPane.copy(filterQuery = ""),
                )
            } else {
                st.copy(inlineFilterVisible = true)
            }
        }
    }

    private fun refreshStorageStats() {
        val activePath = _uiState.value.activePaneState.currentPath
        viewModelScope.launch {
            val (rSpace, sSpace, aSpace) = withContext(Dispatchers.IO) {
                Triple(
                    FileSystemEngine.getStorageSpace("/"),
                    FileSystemEngine.getStorageSpace("/sdcard"),
                    FileSystemEngine.getStorageSpace(activePath),
                )
            }
            _uiState.update {
                it.copy(rootStorage = rSpace, internalStorage = sSpace, activeDiskInfo = aSpace ?: it.activeDiskInfo)
            }
        }
    }

    private fun refreshActiveDiskInfo() {
        val activePath = _uiState.value.activePaneState.currentPath
        viewModelScope.launch {
            val aSpace = withContext(Dispatchers.IO) {
                FileSystemEngine.getStorageSpace(activePath)
            }
            if (aSpace != null) {
                _uiState.update {
                    if (it.activePaneState.currentPath == activePath) it.copy(activeDiskInfo = aSpace) else it
                }
            }
        }
    }

    private fun loadHomeDirectory(side: PaneSide, root: Boolean): String {
        val fallback = side.defaultHome(root)
        return FileSystemEngine.normalizePath(prefs.getString(side.homeKey, fallback) ?: fallback)
    }

    fun setHomeDirectory() {
        val active = _uiState.value.activePaneState
        if (active.archive != null) return
        val clean = FileSystemEngine.normalizePath(active.currentPath)
        prefs.edit().putString(active.side.homeKey, clean).apply()
        val label = if (active.side == PaneSide.LEFT) R.string.fm_pane_left else R.string.fm_pane_right
        showToast(ksuApp.getString(R.string.fm_home_set_ok, "${ksuApp.getString(label)} · $clean"))
    }

    fun goHome() {
        val state = _uiState.value
        loadPane(state.activePane, loadHomeDirectory(state.activePane, state.isRootEnabled), pushHistory = true)
    }

    fun toggleDualPane() {
        _uiState.update { it.copy(isDualPane = !it.isDualPane) }
    }

    fun swapPanes() {
        val current = _uiState.value
        if (current.isBusy || current.leftPane.isLoading || current.rightPane.isLoading) return
        _uiState.update { state ->
            val newLeft = state.rightPane.copy(side = PaneSide.LEFT)
            val newRight = state.leftPane.copy(side = PaneSide.RIGHT)
            val newActive = if (state.activePane == PaneSide.LEFT) PaneSide.RIGHT else PaneSide.LEFT
            state.copy(leftPane = newLeft, rightPane = newRight, activePane = newActive)
        }
        refreshActiveDiskInfo()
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
        refreshStorageStats()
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
        listingJobs[side]?.cancel()
        listingJobs[side] = viewModelScope.launch {
            val (result, diskInfo) = withContext(Dispatchers.IO) {
                FileSystemEngine.listDirectory(clean, useRoot) to
                    if (side == _uiState.value.activePane) FileSystemEngine.getStorageSpace(clean) else null
            }
            result.onSuccess { list ->
                updatePane(side) { p ->
                    val sorted = sortEntries(list, p.sortMode, p.sortAscending)
                    p.copy(entries = sorted, isLoading = false, error = null)
                }
                if (diskInfo != null && side == _uiState.value.activePane) {
                    _uiState.update { it.copy(activeDiskInfo = diskInfo) }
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

    fun navigateBack(side: PaneSide): Boolean =
        if (pane(side).archive != null) navigateUp(side) else navigateHistory(side, -1)

    // Both stacks end at the nearest directory. Preserve skipped paths for the reverse trip.
    fun navigateHistory(side: PaneSide, offset: Int): Boolean {
        val current = pane(side)
        if (current.archive != null || offset == 0) return false
        val timeline = current.backStack + current.currentPath + current.forwardStack.asReversed()
        val index = current.backStack.size + offset
        val destination = timeline.getOrNull(index) ?: return false
        updatePane(side) {
            it.copy(
                backStack = timeline.take(index).takeLast(32),
                forwardStack = timeline.drop(index + 1).asReversed().takeLast(32),
            )
        }
        loadPane(side, destination, pushHistory = false)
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
        listingJobs[side]?.cancel()
        listingJobs[side] = viewModelScope.launch {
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
        updatePane(side) { it.copy(filterQuery = query).keepVisibleSelection() }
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
        updatePane(side) { it.copy(showHidden = !it.showHidden).keepVisibleSelection() }
    }

    private fun PaneState.keepVisibleSelection(): PaneState {
        if (selectedPaths.isEmpty()) return this
        return copy(selectedPaths = visibleEntries(this).mapNotNull { it.path.takeIf(selectedPaths::contains) }.toSet())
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
            FileCategory.VIDEO -> openVideoPlayer(entry)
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
        _uiState.update { it.copy(activeDialog = FileManagerDialog.ItemMenu(it.activePaneState.menuEntries(entry))) }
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

    fun openCopyMoveConfirm(entries: List<FileEntry> = selectedOrSingleEntries(), isMove: Boolean) {
        if (entries.isEmpty()) return
        val dstPane = _uiState.value.oppositePaneState
        if (dstPane.archive != null) {
            if (!isMove) copyToOpposite(entries)
            return
        }
        _uiState.update {
            it.copy(
                activeDialog = FileManagerDialog.CopyMoveConfirm(
                    entries = entries,
                    destDir = dstPane.currentPath,
                    isMove = isMove,
                ),
            )
        }
    }

    fun copyToOpposite(entries: List<FileEntry> = selectedOrSingleEntries()) {
        if (entries.isEmpty()) return
        dismissDialog()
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
        val destTargets = entries.map { FileSystemEngine.joinPath(dstPane.currentPath, it.name) }.toSet()
        runBusy(ksuApp.getString(R.string.fm_copy_to_other)) {
            val res = withContext(Dispatchers.IO) {
                FileSystemEngine.copyItems(entries.map { it.path }, dstPane.currentPath, useRoot)
            }
            res.onSuccess {
                _uiState.update { st -> st.copy(highlightedPaths = destTargets) }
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
        dismissDialog()
        val srcPane = _uiState.value.activePaneState
        val dstPane = _uiState.value.oppositePaneState
        if (srcPane.archive != null || dstPane.archive != null) return
        val useRoot = _uiState.value.isRootEnabled
        val destTargets = entries.map { FileSystemEngine.joinPath(dstPane.currentPath, it.name) }.toSet()
        runBusy(ksuApp.getString(R.string.fm_move_to_other)) {
            val res = withContext(Dispatchers.IO) {
                FileSystemEngine.moveItems(entries.map { it.path }, dstPane.currentPath, useRoot)
            }
            res.onSuccess {
                _uiState.update { st -> st.copy(highlightedPaths = destTargets) }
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
        val newPath = FileSystemEngine.joinPath(FileSystemEngine.parentOf(entry.path), newName)
        runBusy(ksuApp.getString(R.string.fm_rename)) {
            val res = withContext(Dispatchers.IO) {
                FileSystemEngine.renameItem(entry.path, newName, useRoot)
            }
            res.onSuccess {
                _uiState.update { st -> st.copy(highlightedPaths = st.highlightedPaths + newPath) }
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
        val newPath = FileSystemEngine.joinPath(p.currentPath, name)
        runBusy(ksuApp.getString(R.string.fm_new_item)) {
            val res = withContext(Dispatchers.IO) {
                when (kind) {
                    NewItemKind.FOLDER -> FileSystemEngine.createDirectory(p.currentPath, name, useRoot)
                    NewItemKind.FILE -> FileSystemEngine.createFile(p.currentPath, name, useRoot)
                    NewItemKind.SYMLINK -> FileSystemEngine.createSymlink(p.currentPath, name, symlinkTarget, useRoot)
                }
            }
            res.onSuccess {
                _uiState.update { st -> st.copy(highlightedPaths = st.highlightedPaths + newPath) }
                showToast(ksuApp.getString(R.string.fm_op_success))
                refreshPane(p.side)
            }.onFailure {
                showToast(ksuApp.getString(R.string.fm_op_failed, it.message ?: "error"))
            }
        }
    }

    fun openPermissionsDialog(entries: List<FileEntry>, ownership: Boolean) {
        if (entries.isEmpty()) return
        val useRoot = _uiState.value.isRootEnabled
        _uiState.update { it.copy(activeDialog = FileManagerDialog.Permissions(entries, ownership)) }
        if (ownership && useRoot && entries.size == 1) {
            viewModelScope.launch {
                val ctx = withContext(Dispatchers.IO) {
                    FileSystemEngine.getSelinuxContext(entries.first().path, true)
                }
                _uiState.update { state ->
                    val cur = state.activeDialog as? FileManagerDialog.Permissions ?: return@update state
                    if (cur.entries != entries) state else state.copy(activeDialog = cur.copy(selinuxContext = ctx))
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
                _uiState.update { st -> st.copy(highlightedPaths = st.highlightedPaths + destDir) }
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
                _uiState.update { st -> st.copy(highlightedPaths = st.highlightedPaths + outPath) }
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

    private fun publishEditorState(
        session: EditorSessionHolder? = activeEditorTabId?.let { editorSessions[it] },
        bumpSync: Boolean = false,
        pendingCursorOffset: Int? = null,
        pendingJumpLineInPage: Int? = null,
        isSaving: Boolean = false,
        showPreferences: Boolean = _uiState.value.textEditor?.showPreferences ?: false,
        toast: String? = null,
    ) {
        if (bumpSync) editorSyncSeq++
        val tabs = editorSessions.values.map { s ->
            EditorTabSummary(
                tabId = s.tabId,
                title = s.title,
                sourcePath = s.sourcePath,
                isDirty = s.doc.isDirty,
                readOnly = s.readOnly,
            )
        }
        val stateSnap = session?.let { s ->
            val page = s.doc.currentPage()
            TextEditorState(
                tabId = s.tabId,
                title = s.title,
                sourcePath = s.sourcePath,
                isRoot = s.isRoot,
                archivePath = s.archivePath,
                archiveEntryPath = s.archiveEntryPath,
                archiveStagedPath = s.archiveStagedPath,
                encoding = s.encoding,
                lineEnding = s.lineEnding,
                syntaxMode = s.syntaxMode,
                readOnly = s.readOnly,
                isAxmlDecoded = s.isAxmlDecoded,
                isSmoothMode = s.isSmoothMode,
                isDiskPagedReadOnly = s.isDiskPagedReadOnly,
                totalFileBytes = s.totalFileBytes,
                totalCharCount = s.doc.totalCharCount(),
                totalLineCount = s.doc.totalLineCount(),
                pageCount = s.doc.pageCount(),
                currentPageIndex = s.doc.currentPageIndex,
                currentPageStartLine = page.startLineOneBased,
                currentPageText = page.content,
                isDirty = !s.readOnly && s.doc.isDirty,
                canUndo = s.doc.canUndo,
                canRedo = s.doc.canRedo,
                canGoPrevPosition = s.doc.canGoPrevPosition,
                canGoNextPosition = s.doc.canGoNextPosition,
                isSaving = isSaving,
                showPreferences = showPreferences,
                externalSyncVersion = editorSyncSeq,
                pendingCursorOffset = pendingCursorOffset,
                pendingJumpLineInPage = pendingJumpLineInPage,
                fileLastModifiedAtLoad = s.fileLastModifiedAtLoad,
                externalModifiedPrompt = s.externalModifiedPrompt,
            )
        }
        _uiState.update { st ->
            st.copy(
                textEditor = stateSnap,
                openEditorTabs = tabs,
                toastMessage = toast ?: st.toastMessage,
            )
        }
    }

    private fun createEditorSession(
        title: String,
        sourcePath: String,
        isRoot: Boolean,
        rawText: String,
        totalBytes: Long,
        encoding: String = "UTF-8",
        readOnly: Boolean = false,
        isAxmlDecoded: Boolean = false,
        isDiskPagedReadOnly: Boolean = false,
        archivePath: String? = null,
        archiveEntryPath: String? = null,
        archiveStagedPath: String? = null,
        lastModified: Long = 0L,
    ): EditorSessionHolder {
        val prefsNow = _uiState.value.editorPrefs
        val doc = PagedTextDocument.fromRawText(rawText, prefsNow.autoPageSizeChars)
        val totalChars = doc.totalCharCount()
        val autoSmooth = totalChars > prefsNow.smoothModeThresholdChars || doc.pageCount() > 1 || isDiskPagedReadOnly
        val tabId = "tab_${++editorTabSeq}"
        val holder = EditorSessionHolder(
            tabId = tabId,
            title = title,
            sourcePath = sourcePath,
            isRoot = isRoot,
            archivePath = archivePath,
            archiveEntryPath = archiveEntryPath,
            archiveStagedPath = archiveStagedPath,
            doc = doc,
            encoding = encoding,
            lineEnding = doc.originalLineEnding,
            syntaxMode = EditorSyntaxMode.AUTO,
            readOnly = readOnly || isDiskPagedReadOnly,
            isAxmlDecoded = isAxmlDecoded,
            isSmoothMode = autoSmooth,
            isDiskPagedReadOnly = isDiskPagedReadOnly,
            totalFileBytes = if (totalBytes > 0L) totalBytes else rawText.length.toLong(),
            fileLastModifiedAtLoad = lastModified,
        )
        editorSessions[tabId] = holder
        activeEditorTabId = tabId
        return holder
    }

    fun openTextEditor(entry: FileEntry, encoding: String = "UTF-8") {
        dismissDialog()
        val existing = editorSessions.values.firstOrNull { it.archivePath == null && it.sourcePath == entry.path }
        if (existing != null) {
            activeEditorTabId = existing.tabId
            publishEditorState(existing, bumpSync = true, showPreferences = false)
            checkEditorExternalModified()
            return
        }
        val useRoot = _uiState.value.isRootEnabled
        runBusy(ksuApp.getString(R.string.fm_editor_title)) {
            val charset = runCatching { Charset.forName(encoding) }.getOrDefault(Charsets.UTF_8)
            val res = withContext(Dispatchers.IO) {
                FileSystemEngine.readFileStreamedText(
                    path = entry.path,
                    useRoot = useRoot,
                    charset = charset,
                    maxBytes = MAX_EDITABLE_FILE_BYTES,
                )
            }
            res.onSuccess { streamed ->
                val isAxml = entry.name.lowercase(Locale.ROOT).endsWith(".xml") &&
                    streamed.text.length >= 4 &&
                    withContext(Dispatchers.IO) {
                        FileSystemEngine.readFileBytes(entry.path, useRoot, maxBytes = 2 * 1024 * 1024)
                            .map { b -> if (AxmlDecoder.isBinaryXml(b)) b else null }
                            .getOrNull()
                    } != null
                val decodedText = if (isAxml) {
                    withContext(Dispatchers.Default) {
                        val rawBytes = FileSystemEngine.readFileBytes(entry.path, useRoot, maxBytes = 8 * 1024 * 1024).getOrNull()
                        if (rawBytes != null && AxmlDecoder.isBinaryXml(rawBytes)) AxmlDecoder.decode(rawBytes) else streamed.text
                    }
                } else {
                    streamed.text
                }
                val session = withContext(Dispatchers.Default) {
                    createEditorSession(
                        title = entry.name,
                        sourcePath = entry.path,
                        isRoot = useRoot,
                        rawText = decodedText,
                        totalBytes = streamed.totalFileBytes,
                        encoding = encoding,
                        readOnly = isAxml || streamed.truncatedByCap,
                        isAxmlDecoded = isAxml,
                        isDiskPagedReadOnly = streamed.truncatedByCap,
                        lastModified = streamed.lastModified,
                    )
                }
                val toast = when {
                    streamed.truncatedByCap -> ksuApp.getString(R.string.fm_editor_large_readonly_notice, FileSystemEngine.formatFileSize(streamed.totalFileBytes))
                    session.isSmoothMode && session.doc.pageCount() > 1 -> ksuApp.getString(R.string.fm_editor_paged_notice, session.doc.pageCount())
                    else -> null
                }
                publishEditorState(session, bumpSync = true, pendingCursorOffset = 0, showPreferences = false, toast = toast)
            }.onFailure {
                showToast(ksuApp.getString(R.string.fm_op_failed, it.message ?: "read"))
            }
        }
    }

    private fun openArchiveEntry(archive: ArchiveSession, entry: FileEntry) {
        val entryPath = entry.archiveEntryPath ?: return
        val lower = entry.name.lowercase(Locale.ROOT)
        runBusy(entry.name) {
            if (FileSystemEngine.isVideoFile(entry.name)) {
                val destDir = File(ksuApp.cacheDir, "fm_video").apply { mkdirs() }
                val safeName = entry.name.replace(Regex("[^a-zA-Z0-9._-]"), "_")
                val targetFile = File(destDir, "${System.currentTimeMillis()}_$safeName")
                val extractRes = withContext(Dispatchers.IO) {
                    ArchiveEngine.extractEntryToFile(File(archive.stagedFilePath), entryPath, targetFile)
                }
                extractRes.onSuccess { extracted ->
                    cleanupStagedVideo()
                    stagedVideoPath = extracted.absolutePath
                    _uiState.update {
                        it.copy(
                            videoViewer = VideoViewerState(
                                title = entry.name,
                                sourcePath = extracted.absolutePath,
                                playFilePath = extracted.absolutePath,
                                sizeBytes = extracted.length(),
                                isTempStaged = true,
                            ),
                        )
                    }
                }.onFailure {
                    targetFile.delete()
                    showToast(ksuApp.getString(R.string.fm_op_failed, it.message ?: "video"))
                }
                return@runBusy
            }

            val isImage = lower.endsWith(".png") || lower.endsWith(".jpg") || lower.endsWith(".jpeg") || lower.endsWith(".webp")
            val capBytes = if (isImage) 16 * 1024 * 1024 else MAX_EDITABLE_FILE_BYTES.toInt()
            val bytesRes = withContext(Dispatchers.IO) {
                ArchiveEngine.readArchiveEntryBytes(File(archive.stagedFilePath), entryPath, capBytes)
            }
            bytesRes.onSuccess { bytes ->
                when {
                    isImage -> {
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
                        val session = withContext(Dispatchers.Default) {
                            createEditorSession(
                                title = entry.name,
                                sourcePath = entry.path,
                                isRoot = archive.isRootSource,
                                rawText = xml,
                                totalBytes = bytes.size.toLong(),
                                readOnly = true,
                                isAxmlDecoded = true,
                                archivePath = archive.archivePath,
                                archiveEntryPath = entryPath,
                                archiveStagedPath = archive.stagedFilePath,
                            )
                        }
                        publishEditorState(session, bumpSync = true, pendingCursorOffset = 0, showPreferences = false)
                    }
                    FileSystemEngine.isLikelyText(entry) || (lower.endsWith(".arsc").not() && looksLikeText(bytes)) -> {
                        val content = bytes.toString(Charsets.UTF_8)
                        val truncated = bytes.size >= capBytes
                        val session = withContext(Dispatchers.Default) {
                            createEditorSession(
                                title = entry.name,
                                sourcePath = entry.path,
                                isRoot = archive.isRootSource,
                                rawText = content,
                                totalBytes = maxOf(entry.size, bytes.size.toLong()),
                                readOnly = !archive.isModifiableZip || truncated,
                                isDiskPagedReadOnly = truncated,
                                archivePath = archive.archivePath,
                                archiveEntryPath = entryPath,
                                archiveStagedPath = archive.stagedFilePath,
                            )
                        }
                        publishEditorState(session, bumpSync = true, pendingCursorOffset = 0, showPreferences = false)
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

    fun updateEditorPageText(newText: String, cursorBefore: Int, cursorAfter: Int) {
        val s = activeEditorTabId?.let { editorSessions[it] } ?: return
        if (s.readOnly || s.isDiskPagedReadOnly) return
        if (!s.doc.applyPageEdit(newText, cursorBefore, cursorAfter, coalesce = true)) return
        publishEditorState(s, bumpSync = false)
    }

    fun replaceEditorRangeInSmoothMode(start: Int, end: Int, replacement: String) {
        val s = activeEditorTabId?.let { editorSessions[it] } ?: return
        if (s.readOnly || s.isDiskPagedReadOnly) return
        if (!s.doc.applyRangeEdit(s.doc.currentPageIndex, start, end, replacement)) return
        publishEditorState(s, bumpSync = true)
    }

    fun editorUndo() {
        val s = activeEditorTabId?.let { editorSessions[it] } ?: return
        val restoredCursor = s.doc.undo() ?: return
        publishEditorState(s, bumpSync = true, pendingCursorOffset = restoredCursor)
    }

    fun editorRedo() {
        val s = activeEditorTabId?.let { editorSessions[it] } ?: return
        val restoredCursor = s.doc.redo() ?: return
        publishEditorState(s, bumpSync = true, pendingCursorOffset = restoredCursor)
    }

    fun switchEditorPage(pageIndex: Int) {
        val s = activeEditorTabId?.let { editorSessions[it] } ?: return
        s.doc.switchPage(pageIndex)
        publishEditorState(s, bumpSync = true, pendingCursorOffset = 0, pendingJumpLineInPage = 0)
    }

    fun jumpToEditorLine(lineOneBased: Int) {
        val s = activeEditorTabId?.let { editorSessions[it] } ?: return
        val (pageIdx, lineInPage) = s.doc.findPageAndLineForGlobalLine(lineOneBased)
        s.doc.switchPage(pageIdx)
        val offset = s.doc.offsetForLineInPage(pageIdx, lineInPage)
        publishEditorState(s, bumpSync = true, pendingCursorOffset = offset, pendingJumpLineInPage = lineInPage)
    }

    fun recordEditorCursorPosition(offsetInPage: Int) {
        val s = activeEditorTabId?.let { editorSessions[it] } ?: return
        s.doc.recordCursorJump(s.doc.currentPageIndex, offsetInPage)
    }

    fun editorPrevPosition() {
        val s = activeEditorTabId?.let { editorSessions[it] } ?: return
        val bm = s.doc.goPreviousPosition() ?: return
        val (lineInPage, _) = s.doc.lineAndColumnForOffset(bm.pageIndex, bm.offsetInPage)
        val relLine = (lineInPage - s.doc.pageAt(bm.pageIndex).startLineOneBased).coerceAtLeast(0)
        publishEditorState(s, bumpSync = true, pendingCursorOffset = bm.offsetInPage, pendingJumpLineInPage = relLine)
    }

    fun editorNextPosition() {
        val s = activeEditorTabId?.let { editorSessions[it] } ?: return
        val bm = s.doc.goNextPosition() ?: return
        val (lineInPage, _) = s.doc.lineAndColumnForOffset(bm.pageIndex, bm.offsetInPage)
        val relLine = (lineInPage - s.doc.pageAt(bm.pageIndex).startLineOneBased).coerceAtLeast(0)
        publishEditorState(s, bumpSync = true, pendingCursorOffset = bm.offsetInPage, pendingJumpLineInPage = relLine)
    }

    suspend fun searchEditorAllPages(
        query: String,
        caseSensitive: Boolean,
        regex: Boolean,
        wholeWord: Boolean,
    ): List<EditorSearchMatch> {
        val s = activeEditorTabId?.let { editorSessions[it] } ?: return emptyList()
        return s.doc.searchAllPages(query, caseSensitive, regex, wholeWord)
    }

    fun replaceEditorMatch(match: EditorSearchMatch, replacement: String) {
        val s = activeEditorTabId?.let { editorSessions[it] } ?: return
        if (s.readOnly || s.isDiskPagedReadOnly) return
        val cursor = s.doc.replaceMatch(match, replacement) ?: return
        publishEditorState(s, bumpSync = true, pendingCursorOffset = cursor)
    }

    fun replaceAllEditorMatches(
        query: String,
        replacement: String,
        caseSensitive: Boolean,
        regex: Boolean,
        wholeWord: Boolean,
    ) {
        val s = activeEditorTabId?.let { editorSessions[it] } ?: return
        if (s.readOnly || s.isDiskPagedReadOnly) return
        viewModelScope.launch {
            val count = withContext(Dispatchers.Default) {
                s.doc.replaceAll(query, replacement, caseSensitive, regex, wholeWord)
            }
            publishEditorState(
                s,
                bumpSync = true,
                toast = ksuApp.getString(R.string.fm_editor_replaced_count, count),
            )
        }
    }

    fun computeEditorStats(): DocumentStats {
        val s = activeEditorTabId?.let { editorSessions[it] }
            ?: return DocumentStats(0L, 0L, 1, 1, 0L)
        return s.doc.computeStats(s.totalFileBytes)
    }

    fun setEditorSyntaxMode(mode: EditorSyntaxMode) {
        val s = activeEditorTabId?.let { editorSessions[it] } ?: return
        s.syntaxMode = mode
        publishEditorState(s, bumpSync = false)
    }

    fun setEditorLineEnding(lineEnding: EditorLineEnding) {
        val s = activeEditorTabId?.let { editorSessions[it] } ?: return
        s.lineEnding = lineEnding
        publishEditorState(s, bumpSync = false)
    }

    fun toggleEditorReadOnly() {
        val s = activeEditorTabId?.let { editorSessions[it] } ?: return
        if (s.isAxmlDecoded || s.isDiskPagedReadOnly) return
        s.readOnly = !s.readOnly
        publishEditorState(s, bumpSync = false)
    }

    fun toggleEditorSmoothMode() {
        val s = activeEditorTabId?.let { editorSessions[it] } ?: return
        s.isSmoothMode = !s.isSmoothMode
        publishEditorState(s, bumpSync = true, pendingCursorOffset = 0)
    }

    fun dismissEditorExternalModified() {
        val s = activeEditorTabId?.let { editorSessions[it] } ?: return
        s.externalModifiedPrompt = false
        publishEditorState(s, bumpSync = false)
    }

    private fun checkEditorExternalModified() {
        if (!_uiState.value.editorPrefs.checkFileModified) return
        val s = activeEditorTabId?.let { editorSessions[it] } ?: return
        if (s.archivePath != null || s.fileLastModifiedAtLoad <= 0L) return
        viewModelScope.launch {
            val mtime = withContext(Dispatchers.IO) {
                FileSystemEngine.getFileLastModified(s.sourcePath, s.isRoot)
            }
            if (mtime > s.fileLastModifiedAtLoad && !s.externalModifiedPrompt) {
                s.externalModifiedPrompt = true
                publishEditorState(s, bumpSync = false)
            }
        }
    }

    fun reloadEditorFile() {
        val s = activeEditorTabId?.let { editorSessions[it] } ?: return
        if (s.archivePath != null) return
        val tabId = s.tabId
        runBusy(s.title) {
            val charset = runCatching { Charset.forName(s.encoding) }.getOrDefault(Charsets.UTF_8)
            val res = withContext(Dispatchers.IO) {
                FileSystemEngine.readFileStreamedText(s.sourcePath, s.isRoot, charset, MAX_EDITABLE_FILE_BYTES)
            }
            res.onSuccess { streamed ->
                val rebuilt = withContext(Dispatchers.Default) {
                    PagedTextDocument.fromRawText(streamed.text, _uiState.value.editorPrefs.autoPageSizeChars)
                }
                val newHolder = s.copy(
                    doc = rebuilt,
                    lineEnding = rebuilt.originalLineEnding,
                    totalFileBytes = streamed.totalFileBytes,
                    fileLastModifiedAtLoad = streamed.lastModified,
                    externalModifiedPrompt = false,
                )
                editorSessions[tabId] = newHolder
                publishEditorState(newHolder, bumpSync = true, pendingCursorOffset = 0, toast = ksuApp.getString(R.string.fm_editor_reloaded))
            }.onFailure {
                showToast(ksuApp.getString(R.string.fm_op_failed, it.message ?: "reload"))
            }
        }
    }

    fun setEditorEncoding(encoding: String) {
        val s = activeEditorTabId?.let { editorSessions[it] } ?: return
        if (s.archivePath != null || s.isAxmlDecoded) return
        val tabId = s.tabId
        viewModelScope.launch {
            val charset = runCatching { Charset.forName(encoding) }.getOrDefault(Charsets.UTF_8)
            val streamed = withContext(Dispatchers.IO) {
                FileSystemEngine.readFileStreamedText(s.sourcePath, s.isRoot, charset, MAX_EDITABLE_FILE_BYTES).getOrNull()
            } ?: return@launch
            val rebuilt = withContext(Dispatchers.Default) {
                PagedTextDocument.fromRawText(streamed.text, _uiState.value.editorPrefs.autoPageSizeChars)
            }
            val updated = s.copy(
                doc = rebuilt,
                encoding = encoding,
                lineEnding = rebuilt.originalLineEnding,
                totalFileBytes = streamed.totalFileBytes,
                fileLastModifiedAtLoad = streamed.lastModified,
                externalModifiedPrompt = false,
            )
            editorSessions[tabId] = updated
            publishEditorState(updated, bumpSync = true, pendingCursorOffset = 0)
        }
    }

    fun saveEditor() {
        val s = activeEditorTabId?.let { editorSessions[it] } ?: return
        if (s.readOnly || s.isDiskPagedReadOnly) return
        publishEditorState(s, isSaving = true)
        viewModelScope.launch {
            val charset = runCatching { Charset.forName(s.encoding) }.getOrDefault(Charsets.UTF_8)
            val res = withContext(Dispatchers.IO) {
                if (s.archivePath != null && s.archiveEntryPath != null && s.archiveStagedPath != null) {
                    val bytes = s.doc.reassemble(s.lineEnding).toByteArray(charset)
                    val f = File(s.archiveStagedPath)
                    ArchiveEngine.updateEntryInZip(f, s.archiveEntryPath, bytes).getOrThrow()
                    FileSystemEngine.syncFileToDestination(f, s.archivePath, s.isRoot)
                } else {
                    FileSystemEngine.writeTextStream(s.sourcePath, s.isRoot, charset) { writer ->
                        s.doc.writeTo(writer, s.lineEnding)
                    }
                }
            }
            res.onSuccess {
                s.doc.markSaved()
                s.externalModifiedPrompt = false
                if (s.archivePath == null) {
                    val newMtime = withContext(Dispatchers.IO) {
                        FileSystemEngine.getFileLastModified(s.sourcePath, s.isRoot)
                    }
                    s.fileLastModifiedAtLoad = newMtime
                    s.totalFileBytes = withContext(Dispatchers.IO) { FileSystemEngine.getFileSize(s.sourcePath, s.isRoot) }
                }
                publishEditorState(s, isSaving = false, toast = ksuApp.getString(R.string.fm_editor_saved))
                refreshBoth()
            }.onFailure { err ->
                publishEditorState(
                    s,
                    isSaving = false,
                    toast = ksuApp.getString(R.string.fm_editor_save_failed, err.message ?: "error"),
                )
            }
        }
    }

    fun saveEditorAs(destPath: String) {
        val s = activeEditorTabId?.let { editorSessions[it] } ?: return
        if (s.isDiskPagedReadOnly || destPath.isBlank()) return
        val normalized = FileSystemEngine.normalizePath(destPath)
        val useRoot = _uiState.value.isRootEnabled
        publishEditorState(s, isSaving = true)
        viewModelScope.launch {
            val charset = runCatching { Charset.forName(s.encoding) }.getOrDefault(Charsets.UTF_8)
            val res = withContext(Dispatchers.IO) {
                FileSystemEngine.writeTextStream(normalized, useRoot, charset) { writer ->
                    s.doc.writeTo(writer, s.lineEnding)
                }
            }
            res.onSuccess {
                s.doc.markSaved()
                val newMtime = withContext(Dispatchers.IO) { FileSystemEngine.getFileLastModified(normalized, useRoot) }
                val newSize = withContext(Dispatchers.IO) { FileSystemEngine.getFileSize(normalized, useRoot) }
                val updated = s.copy(
                    title = normalized.substringAfterLast('/'),
                    sourcePath = normalized,
                    isRoot = useRoot,
                    archivePath = null,
                    archiveEntryPath = null,
                    archiveStagedPath = null,
                    readOnly = false,
                    totalFileBytes = newSize,
                    fileLastModifiedAtLoad = newMtime,
                    externalModifiedPrompt = false,
                )
                editorSessions[s.tabId] = updated
                publishEditorState(updated, isSaving = false, toast = ksuApp.getString(R.string.fm_editor_saved))
                refreshBoth()
            }.onFailure { err ->
                publishEditorState(
                    s,
                    isSaving = false,
                    toast = ksuApp.getString(R.string.fm_editor_save_failed, err.message ?: "error"),
                )
            }
        }
    }

    fun switchEditorTab(tabId: String) {
        val target = editorSessions[tabId] ?: return
        activeEditorTabId = tabId
        publishEditorState(target, bumpSync = true, showPreferences = false)
        checkEditorExternalModified()
    }

    fun minimizeTextEditor() {
        _uiState.update { it.copy(textEditor = null) }
    }

    fun resumeOrOpenTextEditor() {
        closeDrawer()
        val active = activeEditorTabId?.let { editorSessions[it] } ?: editorSessions.values.lastOrNull()
        if (active != null) {
            activeEditorTabId = active.tabId
            publishEditorState(active, bumpSync = true, showPreferences = false)
            checkEditorExternalModified()
        } else {
            openTextEditorBlank()
        }
    }

    fun closeEditorTab(tabId: String) {
        editorSessions.remove(tabId)
        if (activeEditorTabId == tabId) {
            activeEditorTabId = editorSessions.keys.lastOrNull()
        }
        val next = activeEditorTabId?.let { editorSessions[it] }
        publishEditorState(next, bumpSync = true, showPreferences = false)
    }

    fun closeAllEditorTabs() {
        editorSessions.clear()
        activeEditorTabId = null
        publishEditorState(null, bumpSync = true, showPreferences = false)
    }

    fun closeTextEditor() {
        val cur = activeEditorTabId ?: return
        closeEditorTab(cur)
    }

    fun setEditorPreferencesOpen(open: Boolean) {
        val s = activeEditorTabId?.let { editorSessions[it] } ?: return
        publishEditorState(s, showPreferences = open)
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

    fun openVideoPlayer(entry: FileEntry, playlistOverride: List<FileEntry>? = null) {
        dismissDialog()
        val useRoot = _uiState.value.isRootEnabled
        val playlist = playlistOverride ?: visibleEntries(_uiState.value.activePaneState)
            .filter { !it.isDirectory && !it.isArchiveEntry && FileSystemEngine.isVideoFile(it.name) }
        val idx = playlist.indexOfFirst { it.path == entry.path }.coerceAtLeast(0)
        runBusy(entry.name) {
            val res = withContext(Dispatchers.IO) {
                val directFile = File(entry.path)
                if (directFile.exists() && directFile.canRead()) {
                    Result.success(directFile to false)
                } else {
                    FileSystemEngine.stageToCache(entry.path, useRoot, "fm_video").map { it to true }
                }
            }
            res.onSuccess { (file, isTemp) ->
                cleanupStagedVideo()
                if (isTemp) stagedVideoPath = file.absolutePath
                _uiState.update {
                    it.copy(
                        videoViewer = VideoViewerState(
                            title = entry.name,
                            sourcePath = entry.path,
                            playFilePath = file.absolutePath,
                            sizeBytes = if (entry.size > 0L) entry.size else file.length(),
                            isTempStaged = isTemp,
                            playlist = if (playlist.isNotEmpty()) playlist else listOf(entry),
                            currentIndex = idx,
                        ),
                    )
                }
            }.onFailure {
                showToast(ksuApp.getString(R.string.fm_op_failed, it.message ?: "video"))
            }
        }
    }

    fun switchVideoPlaylistIndex(newIndex: Int) {
        val cur = _uiState.value.videoViewer ?: return
        val next = cur.playlist.getOrNull(newIndex) ?: return
        openVideoPlayer(next, playlistOverride = cur.playlist)
    }

    fun closeVideoPlayer() {
        _uiState.update { it.copy(videoViewer = null) }
        cleanupStagedVideo()
    }

    private fun cleanupStagedVideo() {
        val path = stagedVideoPath ?: return
        stagedVideoPath = null
        viewModelScope.launch(Dispatchers.IO) {
            runCatching { File(path).delete() }
        }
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

    fun shareEntries(context: Context, entries: List<FileEntry>) {
        if (entries.size == 1) return openSystemOrShare(context, entries.single(), share = true)
        if (entries.isEmpty() || entries.any { it.isDirectory || it.isArchiveEntry }) return
        dismissDialog()
        val root = _uiState.value.isRootEnabled
        runBusy(ksuApp.getString(R.string.fm_share)) {
            runCatching {
                val uris = withContext(Dispatchers.IO) {
                    entries.mapTo(ArrayList<Uri>()) { entry ->
                        val file = FileSystemEngine.stageToCache(entry.path, root, "fm_share").getOrThrow()
                        FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
                    }
                }
                val send = Intent(Intent.ACTION_SEND_MULTIPLE).apply {
                    type = "*/*"
                    putParcelableArrayListExtra(Intent.EXTRA_STREAM, uris)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                context.startActivity(Intent.createChooser(send, null).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            }.onFailure { showToast(ksuApp.getString(R.string.fm_op_failed, it.message ?: "share")) }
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

    fun openInstalledApps(forceRefresh: Boolean = false) {
        _uiState.update { it.copy(showInstalledApps = true, installedAppsLoading = true, showDrawer = false) }
        viewModelScope.launch {
            val apps = withContext(Dispatchers.IO) {
                ApkInspector.listInstalledApps(ksuApp, includeSystem = true, forceRefresh = forceRefresh)
            }
            _uiState.update {
                it.copy(installedApps = apps, installedAppsLoading = false)
            }
        }
    }

    fun closeInstalledApps() {
        _uiState.update { it.copy(showInstalledApps = false) }
    }

    fun openInstalledAppDetail(app: InstalledAppEntry) {
        _uiState.update { it.copy(activeDialog = FileManagerDialog.InstalledAppDetail(app)) }
    }

    fun jumpFromAppDetail(path: String) {
        dismissDialog()
        _uiState.update { it.copy(showInstalledApps = false) }
        loadPane(_uiState.value.activePane, path, pushHistory = true)
    }

    fun openTextEditorBlank() {
        closeDrawer()
        val dir = _uiState.value.activePaneState.currentPath
        val targetPath = FileSystemEngine.joinPath(dir, "untitled_${editorTabSeq + 1}.txt")
        val session = createEditorSession(
            title = targetPath.substringAfterLast('/'),
            sourcePath = targetPath,
            isRoot = _uiState.value.isRootEnabled,
            rawText = "",
            totalBytes = 0L,
            encoding = "UTF-8",
            readOnly = false,
        )
        session.isSmoothMode = false
        publishEditorState(session, bumpSync = true, pendingCursorOffset = 0, showPreferences = false)
    }

    fun openAppExtractor(includeSystem: Boolean = false) {
        _uiState.update {
            it.copy(activeDialog = FileManagerDialog.AppExtractor(isLoading = true, includeSystem = includeSystem))
        }
        viewModelScope.launch {
            val apps = withContext(Dispatchers.IO) {
                ApkInspector.listInstalledApps(ksuApp, includeSystem, forceRefresh = false)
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

    fun extractInstalledApp(app: InstalledAppEntry) {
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
                _uiState.update { st -> st.copy(highlightedPaths = st.highlightedPaths + destPath) }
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

    private fun loadTerminalPreferences(): TerminalPreferences = TerminalPreferences(
        fontSizeSp = prefs.getFloat(KEY_TERM_FONT_SIZE, 12f).coerceIn(8f, 24f),
        boldFont = prefs.getBoolean(KEY_TERM_BOLD, false),
        keepBlackTheme = prefs.getBoolean(KEY_TERM_KEEP_BLACK, true),
        doubleConfirmExit = prefs.getBoolean(KEY_TERM_DOUBLE_CONFIRM, true),
    )

    fun updateTerminalPreferences(transform: (TerminalPreferences) -> TerminalPreferences) {
        val next = transform(_uiState.value.terminalPrefs).let {
            it.copy(fontSizeSp = it.fontSizeSp.coerceIn(8f, 24f))
        }
        prefs.edit()
            .putFloat(KEY_TERM_FONT_SIZE, next.fontSizeSp)
            .putBoolean(KEY_TERM_BOLD, next.boldFont)
            .putBoolean(KEY_TERM_KEEP_BLACK, next.keepBlackTheme)
            .putBoolean(KEY_TERM_DOUBLE_CONFIRM, next.doubleConfirmExit)
            .apply()
        _uiState.update { it.copy(terminalPrefs = next) }
    }

    private fun loadEditorPreferences(): TextEditorPreferences = TextEditorPreferences(
        fontChoice = runCatching {
            EditorFontChoice.valueOf(prefs.getString(KEY_ED_FONT, EditorFontChoice.MONOSPACE.name) ?: EditorFontChoice.MONOSPACE.name)
        }.getOrDefault(EditorFontChoice.MONOSPACE),
        fontSizeSp = prefs.getFloat(KEY_ED_FONT_SIZE, 13.5f).coerceIn(6f, 32f),
        lineSpacingMultiplier = prefs.getFloat(KEY_ED_LINE_SPACING, 1.25f).coerceIn(1.0f, 2.0f),
        wordWrap = prefs.getBoolean(KEY_ED_WORD_WRAP, true),
        wrapWithoutSplittingWords = prefs.getBoolean(KEY_ED_WRAP_WORD, true),
        showLineNumbers = prefs.getBoolean(KEY_ED_LINE_NUMBERS, true),
        fixedLineNumbers = prefs.getBoolean(KEY_ED_FIXED_LINE_NUMBERS, false),
        showSoftWrapArrows = prefs.getBoolean(KEY_ED_WRAP_ARROWS, true),
        showBlankSymbols = prefs.getBoolean(KEY_ED_BLANK_SYMBOLS, false),
        hideSingleSpace = prefs.getBoolean(KEY_ED_HIDE_SINGLE_SPACE, true),
        showAsciiControlChars = prefs.getBoolean(KEY_ED_ASCII_CTRL, false),
        showUnicodeControlChars = prefs.getBoolean(KEY_ED_UNICODE_CTRL, true),
        autoIndent = prefs.getBoolean(KEY_ED_AUTO_INDENT, true),
        useTabsForIndent = prefs.getBoolean(KEY_ED_USE_TABS, false),
        tabSize = prefs.getInt(KEY_ED_TAB_SIZE, 4).coerceIn(2, 8),
        showIndentGuides = prefs.getBoolean(KEY_ED_INDENT_GUIDES, true),
        syntaxHighlight = prefs.getBoolean(KEY_ED_SYNTAX_HL, true),
        codeCompletion = prefs.getBoolean(KEY_ED_CODE_COMPLETION, true),
        applyCompletionOnEnter = prefs.getBoolean(KEY_ED_COMPLETION_ENTER, true),
        showFunctionBar = prefs.getBoolean(KEY_ED_FUNCTION_BAR, true),
        functionBarSymbols = prefs.getString(KEY_ED_FUNCTION_BAR_SYMBOLS, TextEditorPreferences.DEFAULT_FUNCTION_BAR_SYMBOLS)
            ?.ifBlank { TextEditorPreferences.DEFAULT_FUNCTION_BAR_SYMBOLS }
            ?: TextEditorPreferences.DEFAULT_FUNCTION_BAR_SYMBOLS,
        pinchToZoom = prefs.getBoolean(KEY_ED_PINCH_ZOOM, true),
        autoPageSizeChars = prefs.getInt(KEY_ED_PAGE_SIZE, 100_000).coerceIn(20_000, 10_000_000),
        smoothModeThresholdChars = prefs.getInt(KEY_ED_SMOOTH_THRESHOLD, 40_000).coerceIn(10_000, 2_000_000),
        checkFileModified = prefs.getBoolean(KEY_ED_CHECK_MODIFIED, true),
        doubleConfirmExit = prefs.getBoolean(KEY_ED_DOUBLE_EXIT, false),
    )

    fun updateEditorPreferences(transform: (TextEditorPreferences) -> TextEditorPreferences) {
        val next = transform(_uiState.value.editorPrefs).let {
            it.copy(
                fontSizeSp = it.fontSizeSp.coerceIn(6f, 32f),
                lineSpacingMultiplier = it.lineSpacingMultiplier.coerceIn(1.0f, 2.0f),
                tabSize = it.tabSize.coerceIn(2, 8),
                autoPageSizeChars = it.autoPageSizeChars.coerceIn(20_000, 10_000_000),
                smoothModeThresholdChars = it.smoothModeThresholdChars.coerceIn(10_000, 2_000_000),
            )
        }
        prefs.edit()
            .putString(KEY_ED_FONT, next.fontChoice.name)
            .putFloat(KEY_ED_FONT_SIZE, next.fontSizeSp)
            .putFloat(KEY_ED_LINE_SPACING, next.lineSpacingMultiplier)
            .putBoolean(KEY_ED_WORD_WRAP, next.wordWrap)
            .putBoolean(KEY_ED_WRAP_WORD, next.wrapWithoutSplittingWords)
            .putBoolean(KEY_ED_LINE_NUMBERS, next.showLineNumbers)
            .putBoolean(KEY_ED_FIXED_LINE_NUMBERS, next.fixedLineNumbers)
            .putBoolean(KEY_ED_WRAP_ARROWS, next.showSoftWrapArrows)
            .putBoolean(KEY_ED_BLANK_SYMBOLS, next.showBlankSymbols)
            .putBoolean(KEY_ED_HIDE_SINGLE_SPACE, next.hideSingleSpace)
            .putBoolean(KEY_ED_ASCII_CTRL, next.showAsciiControlChars)
            .putBoolean(KEY_ED_UNICODE_CTRL, next.showUnicodeControlChars)
            .putBoolean(KEY_ED_AUTO_INDENT, next.autoIndent)
            .putBoolean(KEY_ED_USE_TABS, next.useTabsForIndent)
            .putInt(KEY_ED_TAB_SIZE, next.tabSize)
            .putBoolean(KEY_ED_INDENT_GUIDES, next.showIndentGuides)
            .putBoolean(KEY_ED_SYNTAX_HL, next.syntaxHighlight)
            .putBoolean(KEY_ED_CODE_COMPLETION, next.codeCompletion)
            .putBoolean(KEY_ED_COMPLETION_ENTER, next.applyCompletionOnEnter)
            .putBoolean(KEY_ED_FUNCTION_BAR, next.showFunctionBar)
            .putString(KEY_ED_FUNCTION_BAR_SYMBOLS, next.functionBarSymbols)
            .putBoolean(KEY_ED_PINCH_ZOOM, next.pinchToZoom)
            .putInt(KEY_ED_PAGE_SIZE, next.autoPageSizeChars)
            .putInt(KEY_ED_SMOOTH_THRESHOLD, next.smoothModeThresholdChars)
            .putBoolean(KEY_ED_CHECK_MODIFIED, next.checkFileModified)
            .putBoolean(KEY_ED_DOUBLE_EXIT, next.doubleConfirmExit)
            .apply()
        _uiState.update { it.copy(editorPrefs = next) }
    }

    fun setTerminalPreferencesOpen(open: Boolean) {
        _uiState.update { state ->
            val cur = state.scriptRunner ?: return@update state
            state.copy(scriptRunner = cur.copy(showPreferences = open))
        }
    }

    fun openScriptActionDialog(entry: FileEntry) {
        _uiState.update {
            it.copy(
                activeDialog = FileManagerDialog.ScriptAction(
                    entry = entry,
                    envMode = loadScriptEnvMode(),
                    executeAsRoot = loadScriptExecRoot(),
                    rcMode = RcRunMode.AUTO,
                    showPreferences = false,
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

    fun openTerminalSimulator(
        initialDir: String = _uiState.value.activePaneState.currentPath,
        asRoot: Boolean = _uiState.value.isRootEnabled,
    ) {
        closeDrawer()
        dismissDialog()
        startTerminalSessionInternal(
            isInteractive = true,
            title = if (asRoot) "Root Shell" else "Terminal",
            scriptPath = "",
            workingDir = initialDir,
            envMode = loadScriptEnvMode(),
            asRoot = asRoot,
            rcMode = RcRunMode.AUTO,
        )
    }

    fun switchTerminalRoot() {
        val runner = _uiState.value.scriptRunner ?: return
        if (!runner.isInteractiveShell) return
        viewModelScope.launch {
            val enable = !runner.asRoot
            if (enable && !withContext(Dispatchers.IO) { runCatching { rootAvailable() }.getOrDefault(false) }) {
                showToast(ksuApp.getString(R.string.terminal_root_unavailable))
                return@launch
            }
            if (_uiState.value.scriptRunner?.startedAtMs != runner.startedAtMs) return@launch
            val dir = if (enable || File(runner.workingDir).canRead()) runner.workingDir else ksuApp.filesDir.absolutePath
            openTerminalSimulator(dir, enable)
        }
    }

    fun executeScript(
        entry: FileEntry,
        envMode: ScriptEnvMode,
        asRoot: Boolean,
        rcMode: RcRunMode,
    ) {
        dismissDialog()
        startTerminalSessionInternal(
            isInteractive = false,
            title = entry.name,
            scriptPath = entry.path,
            workingDir = FileSystemEngine.parentOf(entry.path),
            envMode = envMode,
            asRoot = asRoot,
            rcMode = rcMode,
        )
    }

    private fun publishTerminalSnapshot() {
        val snap = terminalEmulator.snapshot(
            defaultFg = terminalDefaultFg,
            defaultBg = terminalDefaultBg,
            cursorBg = terminalCursorBg,
            cursorFg = terminalCursorFg,
        )
        _uiState.update { state ->
            val cur = state.scriptRunner ?: return@update state
            state.copy(
                scriptRunner = cur.copy(
                    terminalRows = snap.rows,
                    scrollbackCount = snap.scrollbackCount,
                    snapshotVersion = snap.version,
                ),
            )
        }
    }

    private fun indexOfBytes(haystack: ByteArray, needle: ByteArray): Int {
        if (needle.isEmpty() || haystack.size < needle.size) return -1
        val maxStart = haystack.size - needle.size
        var i = 0
        while (i <= maxStart) {
            if (haystack[i] == needle[0]) {
                var matched = true
                var j = 1
                while (j < needle.size) {
                    if (haystack[i + j] != needle[j]) {
                        matched = false
                        break
                    }
                    j++
                }
                if (matched) return i
            }
            i++
        }
        return -1
    }

    private fun startTerminalSessionInternal(
        isInteractive: Boolean,
        title: String,
        scriptPath: String,
        workingDir: String,
        envMode: ScriptEnvMode,
        asRoot: Boolean,
        rcMode: RcRunMode,
    ) {
        stopScriptProcessInternal(markStopped = false)
        terminalEmulator.resize(lastTerminalCols, lastTerminalRows)
        terminalEmulator.reset()
        snapshotDirty.set(false)

        scriptAsRoot = asRoot
        scriptTempFiles = emptyList()
        val now = System.currentTimeMillis()
        val initialSnap = terminalEmulator.snapshot(
            defaultFg = terminalDefaultFg,
            defaultBg = terminalDefaultBg,
            cursorBg = terminalCursorBg,
            cursorFg = terminalCursorFg,
        )

        _uiState.update {
            it.copy(
                scriptRunner = ScriptRunnerState(
                    title = title,
                    scriptPath = scriptPath,
                    workingDir = workingDir,
                    envMode = envMode,
                    asRoot = asRoot,
                    rcMode = rcMode,
                    resolvedModeLabel = if (isInteractive) {
                        if (asRoot) "ROOT" else "TERM"
                    } else if (FileSystemEngine.isRcFile(title) && rcMode == RcRunMode.INIT_RC) {
                        "INIT.RC"
                    } else {
                        "SH"
                    },
                    isInteractiveShell = isInteractive,
                    isPty = false,
                    terminalRows = initialSnap.rows,
                    scrollbackCount = initialSnap.scrollbackCount,
                    snapshotVersion = initialSnap.version,
                    lines = emptyList(),
                    partialLine = "",
                    isRunning = true,
                    exitCode = null,
                    wasStopped = false,
                    showPreferences = false,
                    startedAtMs = now,
                    finishedAtMs = null,
                ),
            )
        }

        snapshotTickerJob?.cancel()
        snapshotTickerJob = viewModelScope.launch {
            while (isActive) {
                if (snapshotDirty.getAndSet(false)) {
                    publishTerminalSnapshot()
                }
                delay(33L)
            }
        }

        scriptJob = viewModelScope.launch {
            val cols = lastTerminalCols
            val rows = lastTerminalRows
            // Closing a tab during a blocking launch must not leave an unowned shell.
            var pending: ScriptExecutionEngine.TerminalSessionHandle? = null
            val launchResult = try {
                withContext(Dispatchers.IO) {
                    val result = if (isInteractive) {
                        ScriptExecutionEngine.launchInteractiveShell(
                            workingDir = workingDir,
                            asRoot = asRoot,
                            envMode = envMode,
                            rows = rows,
                            cols = cols,
                        )
                    } else {
                        ScriptExecutionEngine.launchScript(
                            scriptPath = scriptPath,
                            workingDir = workingDir,
                            envMode = envMode,
                            asRoot = asRoot,
                            rcMode = rcMode,
                            rows = rows,
                            cols = cols,
                        )
                    }
                    pending = result.getOrNull()
                    result
                }
            } catch (cancelled: kotlinx.coroutines.CancellationException) {
                pending?.let { abandoned ->
                    withContext(kotlinx.coroutines.NonCancellable + Dispatchers.IO) {
                        abandoned.kill()
                        abandoned.close()
                        abandoned.waitFor()
                        ScriptExecutionEngine.cleanupTempFiles(abandoned.tempFilesToClean, asRoot)
                    }
                }
                throw cancelled
            }

            if (launchResult.isFailure) {
                val msg = launchResult.exceptionOrNull()?.message ?: "Failed to launch terminal session"
                terminalEmulator.appendText("\u001B[91m$msg\u001B[0m\r\n", convertLfToCrlf = true)
                publishTerminalSnapshot()
                snapshotTickerJob?.cancel()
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

            val handle = launchResult.getOrThrow()
            activeSession = handle
            scriptTempFiles = handle.tempFilesToClean
            runCatching { handle.resize(lastTerminalRows, lastTerminalCols) }

            _uiState.update { state ->
                val cur = state.scriptRunner ?: return@update state
                state.copy(
                    scriptRunner = cur.copy(
                        isPty = handle.isPty,
                        resolvedModeLabel = handle.resolvedModeLabel,
                    ),
                )
            }

            val exitCode = withContext(Dispatchers.IO) {
                // Descendants may inherit the slave PTY after the foreground process exits.
                val exit = async(Dispatchers.IO) { runCatching { handle.waitFor() }.getOrDefault(Int.MIN_VALUE) }
                val buf = ByteArray(4096)
                var waitingReady = handle.awaitReadyMarker
                val bootBuf = ByteArrayOutputStream()
                val bootStartMs = System.currentTimeMillis()
                val readyMarkerBytes = ScriptExecutionEngine.READY_MARKER_BYTES
                try {
                    while (isActive && activeSession === handle) {
                        val read = handle.readOutput(buf) { exit.isCompleted }
                        if (read < 0 || activeSession !== handle) break
                        if (read > 0) {
                            if (waitingReady) {
                                bootBuf.write(buf, 0, read)
                                val arr = bootBuf.toByteArray()
                                val idx = indexOfBytes(arr, readyMarkerBytes)
                                if (idx >= 0) {
                                    waitingReady = false
                                    val tailStart = idx + readyMarkerBytes.size
                                    if (tailStart < arr.size) {
                                        terminalEmulator.processBytes(
                                            arr.copyOfRange(tailStart, arr.size),
                                            arr.size - tailStart,
                                            convertLfToCrlf = !handle.isPty,
                                        )
                                    }
                                    bootBuf.reset()
                                    snapshotDirty.set(true)
                                } else if (System.currentTimeMillis() - bootStartMs > 1200L || arr.size > 8192) {
                                    waitingReady = false
                                    terminalEmulator.processBytes(
                                        arr,
                                        arr.size,
                                        convertLfToCrlf = !handle.isPty,
                                    )
                                    bootBuf.reset()
                                    snapshotDirty.set(true)
                                }
                            } else {
                                terminalEmulator.processBytes(buf, read, convertLfToCrlf = !handle.isPty)
                                snapshotDirty.set(true)
                            }
                        }
                    }
                    if (activeSession === handle && waitingReady && bootBuf.size() > 0) {
                        val arr = bootBuf.toByteArray()
                        terminalEmulator.processBytes(arr, arr.size, convertLfToCrlf = !handle.isPty)
                        snapshotDirty.set(true)
                    }
                } catch (_: Throwable) {
                    // Stream closed on exit/kill.
                }
                val code = exit.await()
                handle.close()
                code
            }

            if (activeSession !== handle) return@launch
            TerminalService.unpin(pinToken)
            activeSession = null
            scriptTempFiles = emptyList()
            viewModelScope.launch(Dispatchers.IO) {
                ScriptExecutionEngine.cleanupTempFiles(handle.tempFilesToClean, asRoot)
            }
            snapshotTickerJob?.cancel()
            val curState = _uiState.value.scriptRunner
            if (curState != null && !curState.wasStopped) {
                terminalEmulator.finishProcess(terminalCompletion(exitCode))
            }
            publishTerminalSnapshot()

            _uiState.update { state ->
                val cur = state.scriptRunner ?: return@update state
                if (cur.wasStopped) return@update state
                state.copy(
                    scriptRunner = cur.copy(
                        isRunning = false,
                        pinned = false,
                        exitCode = exitCode,
                        finishedAtMs = System.currentTimeMillis(),
                    ),
                )
            }
        }
    }

    fun resizeTerminal(cols: Int, rows: Int) {
        val c = cols.coerceIn(20, 240)
        val r = rows.coerceIn(8, 120)
        if (c == lastTerminalCols && r == lastTerminalRows) return
        lastTerminalCols = c
        lastTerminalRows = r
        val changed = terminalEmulator.resize(c, r)
        if (changed && _uiState.value.scriptRunner != null) {
            publishTerminalSnapshot()
        }
        ptyResizeJob?.cancel()
        ptyResizeJob = viewModelScope.launch(Dispatchers.IO) {
            delay(60L)
            activeSession?.let { handle ->
                runCatching { handle.resize(lastTerminalRows, lastTerminalCols) }
            }
        }
    }

    fun sendCursorKey(key: Char, modifier: Int) {
        sendTerminalText(terminalEmulator.cursorKey(key, modifier))
    }

    fun pasteTerminal(text: String) {
        sendTerminalText(terminalEmulator.paste(text))
    }

    fun sendTerminalBytes(bytes: ByteArray) {
        val handle = activeSession ?: return
        if (bytes.isEmpty()) return
        terminalWriteQueue.trySend(handle to bytes.copyOf())
    }

    fun sendTerminalText(text: String) {
        if (text.isEmpty()) return
        val handle = activeSession ?: return
        val normalized = if (handle.isPty) text else text.replace('\r', '\n')
        sendTerminalBytes(normalized.toByteArray(Charsets.UTF_8))
    }

    fun sendScriptInput(input: String, appendNewline: Boolean = true) {
        val payload = if (appendNewline) "$input\r" else input
        sendTerminalText(payload)
    }

    fun getTerminalPlainText(): String = terminalEmulator.plainText()

    fun toggleBackground() {
        val runner = _uiState.value.scriptRunner ?: return
        if (!runner.isRunning || activeSession == null) return
        if (runner.pinned) {
            TerminalService.unpin(pinToken)
        } else if (!TerminalService.pin(pinToken, ::stopRunningScript)) {
            showToast(ksuApp.getString(R.string.terminal_background_failed))
            return
        }
        _uiState.update { it.copy(scriptRunner = it.scriptRunner?.copy(pinned = !runner.pinned)) }
    }

    fun stopRunningScript() {
        stopScriptProcessInternal(markStopped = true)
    }

    private fun stopScriptProcessInternal(markStopped: Boolean) {
        TerminalService.unpin(pinToken)
        val handle = activeSession
        val asRoot = scriptAsRoot
        val temps = scriptTempFiles
        activeSession = null
        scriptTempFiles = emptyList()
        ptyResizeJob?.cancel()
        ptyResizeJob = null
        snapshotTickerJob?.cancel()
        snapshotTickerJob = null
        scriptJob?.cancel()
        scriptJob = null

        if (markStopped) {
            val stoppedMsg = ksuApp.getString(R.string.fm_script_stopped)
            terminalEmulator.appendText("\r\n\u001B[93m[$stoppedMsg]\u001B[0m\r\n", convertLfToCrlf = true)
            publishTerminalSnapshot()
            _uiState.update { state ->
                val cur = state.scriptRunner ?: return@update state
                state.copy(
                    scriptRunner = cur.copy(
                        isRunning = false,
                        wasStopped = true,
                        pinned = false,
                        finishedAtMs = System.currentTimeMillis(),
                    ),
                )
            }
        }

        if (handle != null || temps.isNotEmpty()) {
            viewModelScope.launch(Dispatchers.IO) {
                handle?.kill()
                handle?.close()
                ScriptExecutionEngine.cleanupTempFiles(temps, asRoot)
            }
        }
    }

    fun rerunScript() {
        val cur = _uiState.value.scriptRunner ?: return
        if (cur.isInteractiveShell) {
            openTerminalSimulator(cur.workingDir, cur.asRoot)
        } else {
            executeScript(
                entry = FileEntry(name = cur.title, path = cur.scriptPath, isDirectory = false),
                envMode = cur.envMode,
                asRoot = cur.asRoot,
                rcMode = cur.rcMode,
            )
        }
    }

    fun clearScriptOutput() {
        terminalEmulator.reset()
        publishTerminalSnapshot()
    }

    fun saveScriptOutput() {
        val cur = _uiState.value.scriptRunner ?: return
        val text = terminalEmulator.plainText()
        val logName = if (cur.isInteractiveShell) {
            "terminal_${System.currentTimeMillis()}.log"
        } else {
            "${cur.title.substringBeforeLast('.')}.log"
        }
        val destPath = FileSystemEngine.joinPath(cur.workingDir, logName)
        viewModelScope.launch {
            val res = withContext(Dispatchers.IO) {
                FileSystemEngine.writeFileBytes(destPath, text.toByteArray(Charsets.UTF_8), cur.asRoot)
            }
            res.onSuccess {
                _uiState.update { st -> st.copy(highlightedPaths = st.highlightedPaths + destPath) }
                showToast(ksuApp.getString(R.string.fm_script_log_saved, destPath))
                if (terminalDir == null) refreshPane(_uiState.value.activePane)
            }.onFailure {
                showToast(ksuApp.getString(R.string.fm_op_failed, it.message ?: "log"))
            }
        }
    }

    fun closeScriptRunner() {
        stopScriptProcessInternal(markStopped = false)
        _uiState.update { it.copy(scriptRunner = null) }
        if (terminalDir == null) refreshPane(_uiState.value.activePane)
    }

    override fun onCleared() {
        TerminalService.unpin(pinToken)
        val handle = activeSession
        val asRoot = scriptAsRoot
        val temps = scriptTempFiles
        val videoTemp = stagedVideoPath
        activeSession = null
        scriptTempFiles = emptyList()
        stagedVideoPath = null
        ptyResizeJob?.cancel()
        snapshotTickerJob?.cancel()
        scriptJob?.cancel()
        terminalWriteQueue.close()
        if (handle != null || temps.isNotEmpty() || videoTemp != null) {
            Thread {
                handle?.kill()
                handle?.close()
                ScriptExecutionEngine.cleanupTempFiles(temps, asRoot)
                videoTemp?.let { runCatching { File(it).delete() } }
            }.start()
        }
        super.onCleared()
    }

    companion object {
        private const val MAX_EDITABLE_FILE_BYTES = 32L * 1024L * 1024L
        private const val PREFS_NAME = "wagurisu_fm_prefs"
        private const val KEY_BOOKMARKS = "custom_bookmarks"
        private const val KEY_SCRIPT_ENV_MODE = "script_env_mode"
        private const val KEY_SCRIPT_EXEC_ROOT = "script_exec_root"
        private const val KEY_TERM_FONT_SIZE = "term_font_size_sp"
        private const val KEY_TERM_BOLD = "term_bold_font"
        private const val KEY_TERM_KEEP_BLACK = "term_keep_black"
        private const val KEY_TERM_DOUBLE_CONFIRM = "term_double_confirm"

        private const val KEY_ED_FONT = "ed_font_choice"
        private const val KEY_ED_FONT_SIZE = "ed_font_size_sp"
        private const val KEY_ED_LINE_SPACING = "ed_line_spacing"
        private const val KEY_ED_WORD_WRAP = "ed_word_wrap"
        private const val KEY_ED_WRAP_WORD = "ed_wrap_word"
        private const val KEY_ED_LINE_NUMBERS = "ed_line_numbers"
        private const val KEY_ED_FIXED_LINE_NUMBERS = "ed_fixed_line_numbers"
        private const val KEY_ED_WRAP_ARROWS = "ed_wrap_arrows"
        private const val KEY_ED_BLANK_SYMBOLS = "ed_blank_symbols"
        private const val KEY_ED_HIDE_SINGLE_SPACE = "ed_hide_single_space"
        private const val KEY_ED_ASCII_CTRL = "ed_ascii_ctrl"
        private const val KEY_ED_UNICODE_CTRL = "ed_unicode_ctrl"
        private const val KEY_ED_AUTO_INDENT = "ed_auto_indent"
        private const val KEY_ED_USE_TABS = "ed_use_tabs"
        private const val KEY_ED_TAB_SIZE = "ed_tab_size"
        private const val KEY_ED_INDENT_GUIDES = "ed_indent_guides"
        private const val KEY_ED_SYNTAX_HL = "ed_syntax_hl"
        private const val KEY_ED_CODE_COMPLETION = "ed_code_completion"
        private const val KEY_ED_COMPLETION_ENTER = "ed_completion_enter"
        private const val KEY_ED_FUNCTION_BAR = "ed_function_bar"
        private const val KEY_ED_FUNCTION_BAR_SYMBOLS = "ed_function_bar_symbols"
        private const val KEY_ED_PINCH_ZOOM = "ed_pinch_zoom"
        private const val KEY_ED_PAGE_SIZE = "ed_page_size_chars"
        private const val KEY_ED_SMOOTH_THRESHOLD = "ed_smooth_threshold_chars"
        private const val KEY_ED_CHECK_MODIFIED = "ed_check_modified"
        private const val KEY_ED_DOUBLE_EXIT = "ed_double_exit"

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
