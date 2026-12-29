package com.sukisu.nova.ui.screen.filemanager

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.ui.graphics.Color
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.sukisu.nova.R
import com.sukisu.nova.ui.theme.isInDarkTheme
import com.sukisu.nova.ui.navigation3.LocalNavigator
import com.sukisu.nova.ui.navigation3.Route
import com.sukisu.nova.ui.screen.flash.FlashIt
import com.sukisu.nova.ui.viewmodel.FileManagerViewModel
import java.io.File

@Composable
fun FileManagerScreen() {
    val navigator = LocalNavigator.current
    val context = LocalContext.current
    val viewModel = viewModel<FileManagerViewModel>()
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(state.toastMessage) {
        val msg = state.toastMessage ?: return@LaunchedEffect
        Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
        viewModel.consumeToast()
    }

    val copyText: (String) -> Unit = { value ->
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        cm?.setPrimaryClip(ClipData.newPlainText("WaguriSU FileManager", value))
        Toast.makeText(context, R.string.fm_copied_path, Toast.LENGTH_SHORT).show()
    }

    val handleBack: () -> Unit = {
        when {
            state.textEditor?.showPreferences == true -> viewModel.setEditorPreferencesOpen(false)
            state.textEditor != null -> viewModel.minimizeTextEditor()
            state.hexViewer != null -> viewModel.closeHexViewer()
            state.diffViewer != null -> viewModel.closeDiffViewer()
            state.videoViewer != null -> viewModel.closeVideoPlayer()
            state.imageViewer != null -> viewModel.closeImageViewer()
            state.activeDialog != null -> viewModel.dismissDialog()
            state.showInstalledApps -> viewModel.closeInstalledApps()
            state.showDrawer -> viewModel.closeDrawer()
            state.inlineFilterVisible -> viewModel.toggleInlineFilter()
            state.activePaneState.selectedPaths.isNotEmpty() -> viewModel.clearSelection(state.activePane)
            viewModel.navigateBack(state.activePane) -> Unit
            else -> navigator.pop()
        }
    }

    BackHandler(
        enabled = state.textEditor != null ||
            state.hexViewer != null ||
            state.diffViewer != null ||
            state.videoViewer != null ||
            state.imageViewer != null ||
            state.activeDialog != null ||
            state.showInstalledApps ||
            state.showDrawer ||
            state.inlineFilterVisible ||
            state.activePaneState.selectedPaths.isNotEmpty() ||
            state.activePaneState.archive != null ||
            state.activePaneState.backStack.isNotEmpty(),
    ) {
        handleBack()
    }

    val dark = isInDarkTheme()
    val theme = FileManagerTheme(
        isDark = dark,
        accentColor = if (dark) Color(0xFF448AFF) else Color(0xFF1565C0),
        rootColor = if (dark) Color(0xFFFFAB40) else Color(0xFFA04B00),
        surfaceColor = if (dark) Color(0xFF303030) else Color.White,
        dialogColor = if (dark) Color(0xFF424242) else Color.White,
        cardColor = if (dark) Color(0xFF151515) else Color(0xFFF7F7F7),
        cardHighColor = if (dark) Color(0xFF383838) else Color(0xFFEEEEEE),
        borderColor = if (dark) Color(0xFF222222) else Color(0xFFBBBBBB),
        onSurface = if (dark) Color(0xFFDDDDDD) else Color(0xFF222222),
        onSurfaceVariant = if (dark) Color(0xFFA9A9A9) else Color(0xFF686868),
        errorColor = if (dark) Color(0xFFFF665C) else Color(0xFFC62828),
    )
    val topPadding = WindowInsets.safeDrawing.asPaddingValues().calculateTopPadding()
    val contentModifier = Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)
    Box(Modifier.fillMaxSize().background(theme.surfaceColor)) {
        Box(Modifier.fillMaxWidth().height(topPadding).background(theme.cardColor))

        ProvideFmMaterialTheme(theme) {
            when {
                state.scriptRunner != null -> MtTerminal(state, viewModel, topPadding, onClose = viewModel::closeScriptRunner)

                state.textEditor != null -> FileManagerTextEditorOverlay(
                    editor = state.textEditor!!,
                    openTabs = state.openEditorTabs,
                    prefs = state.editorPrefs,
                    theme = theme,
                    topPadding = topPadding,
                    onPageTextChange = viewModel::updateEditorPageText,
                    onReplaceSmoothRange = viewModel::replaceEditorRangeInSmoothMode,
                    onUndo = viewModel::editorUndo,
                    onRedo = viewModel::editorRedo,
                    onSave = viewModel::saveEditor,
                    onSaveAs = viewModel::saveEditorAs,
                    onReload = viewModel::reloadEditorFile,
                    onDismissExternalModified = viewModel::dismissEditorExternalModified,
                    onEncodingChange = viewModel::setEditorEncoding,
                    onLineEndingChange = viewModel::setEditorLineEnding,
                    onSyntaxModeChange = viewModel::setEditorSyntaxMode,
                    onToggleReadOnly = viewModel::toggleEditorReadOnly,
                    onToggleSmoothMode = viewModel::toggleEditorSmoothMode,
                    onSwitchPage = viewModel::switchEditorPage,
                    onJumpToLine = viewModel::jumpToEditorLine,
                    onRecordCursorJump = viewModel::recordEditorCursorPosition,
                    onPrevPosition = viewModel::editorPrevPosition,
                    onNextPosition = viewModel::editorNextPosition,
                    onSearchAllPages = viewModel::searchEditorAllPages,
                    onReplaceSingleMatch = viewModel::replaceEditorMatch,
                    onReplaceAllMatches = viewModel::replaceAllEditorMatches,
                    onComputeStats = viewModel::computeEditorStats,
                    onOpenNewBlank = viewModel::openTextEditorBlank,
                    onSwitchTab = viewModel::switchEditorTab,
                    onCloseTab = viewModel::closeEditorTab,
                    onCloseAllTabs = viewModel::closeAllEditorTabs,
                    onMinimize = viewModel::minimizeTextEditor,
                    onSetPreferencesOpen = viewModel::setEditorPreferencesOpen,
                    onUpdatePrefs = viewModel::updateEditorPreferences,
                    onCopyAll = copyText,
                    onShareFile = {
                        val ed = state.textEditor ?: return@FileManagerTextEditorOverlay
                        viewModel.shareEntries(context, listOf(FileEntry(ed.title, ed.sourcePath, isDirectory = false)))
                    },
                    onOpenExternal = {
                        val ed = state.textEditor ?: return@FileManagerTextEditorOverlay
                        viewModel.openSystemOrShare(context, FileEntry(ed.title, ed.sourcePath, isDirectory = false), share = false)
                    },
                    onShowToast = viewModel::showToast,
                    onClose = viewModel::closeTextEditor,
                )

                state.hexViewer != null -> FileManagerHexViewerOverlay(
                    hex = state.hexViewer!!,
                    theme = theme,
                    topPadding = topPadding,
                    onLoadPage = { viewModel.loadHexPage(it) },
                    onSearch = viewModel::searchHex,
                    onPatchByte = viewModel::patchHexByte,
                    onClose = viewModel::closeHexViewer,
                )

                state.diffViewer != null -> FileManagerDiffOverlay(
                    diff = state.diffViewer!!,
                    theme = theme,
                    topPadding = topPadding,
                    onClose = viewModel::closeDiffViewer,
                )

                state.videoViewer != null -> FileManagerVideoOverlay(
                    video = state.videoViewer!!,
                    theme = theme,
                    topPadding = topPadding,
                    onSwitchPlaylistIndex = viewModel::switchVideoPlaylistIndex,
                    onOpenExternal = { path ->
                        viewModel.openSystemOrShare(
                            context,
                            FileEntry(name = path.substringAfterLast('/'), path = path, isDirectory = false),
                            share = false,
                        )
                    },
                    onClose = viewModel::closeVideoPlayer,
                )

                state.imageViewer != null -> FileManagerImageOverlay(
                    image = state.imageViewer!!,
                    topPadding = topPadding,
                    onClose = viewModel::closeImageViewer,
                )

                state.showInstalledApps -> FileManagerInstalledAppsOverlay(
                    apps = state.installedApps,
                    isLoading = state.installedAppsLoading,
                    theme = theme,
                    topPadding = topPadding,
                    onRefresh = { viewModel.openInstalledApps(forceRefresh = true) },
                    onSelectApp = viewModel::openInstalledAppDetail,
                    onClose = viewModel::closeInstalledApps,
                )

                else -> MtBrowser(
                    state = state,
                    theme = theme,
                    visibleEntriesFor = viewModel::visibleEntries,
                    onSelectPane = viewModel::setActivePane,
                    onOpenDrawer = viewModel::openDrawer,
                    onCloseDrawer = viewModel::closeDrawer,
                    onToggleRoot = viewModel::setRootEnabled,
                    onToggleDualPane = viewModel::toggleDualPane,
                    onSwapPanes = viewModel::swapPanes,
                    onSyncOpposite = viewModel::syncActiveToOpposite,
                    onRemount = viewModel::remount,
                    onRefresh = viewModel::refreshBoth,
                    onJumpPathDialog = { path ->
                        viewModel.openDialog(FileManagerDialog.JumpToPath(path))
                    },
                    onJumpToPath = viewModel::jumpToPath,
                    onOpenBookmarks = { viewModel.openDialog(FileManagerDialog.Bookmarks) },
                    onAddBookmark = viewModel::addCurrentBookmark,
                    onSetAsHome = { viewModel.setHomeDirectory() },
                    onGoHome = viewModel::goHome,
                    onOpenSearch = { viewModel.openDialog(FileManagerDialog.Search()) },
                    onOpenInstalledApps = { viewModel.openInstalledApps(forceRefresh = false) },
                    onOpenTextEditorBlank = viewModel::resumeOrOpenTextEditor,
                    onOpenTerminalSimulator = {
                        val target = state.activePaneState.let { p ->
                            p.archive?.let { FileSystemEngine.parentOf(it.archivePath) } ?: p.currentPath
                        }
                        viewModel.closeDrawer()
                        navigator.push(Route.Terminal(target, state.isRootEnabled))
                    },
                    onToggleInlineFilter = viewModel::toggleInlineFilter,
                    onNavigateBack = { viewModel.navigateBack(it) },
                    onNavigateHistory = { side, offset -> viewModel.navigateHistory(side, offset) },
                    onNavigateUp = { viewModel.navigateUp(it) },
                    onExitArchive = viewModel::exitArchive,
                    onExtractArchiveAll = { archive, destination ->
                        viewModel.extractArchiveEntries(archive, null, destination)
                    },
                    onFlashArchiveModule = { archive ->
                        navigator.push(Route.Flash(FlashIt.FlashModules(listOf(Uri.fromFile(File(archive.stagedFilePath))))))
                    },
                    onFilterChange = viewModel::setFilter,
                    onEntryClick = { side, entry ->
                        viewModel.onEntryClick(side, entry) { uri ->
                            navigator.push(Route.Flash(FlashIt.FlashModules(listOf(uri))))
                        }
                    },
                    onEntryLongClick = viewModel::onEntryLongClick,
                    onToggleSelect = viewModel::toggleSelect,
                    onSelectAll = { viewModel.selectAll(state.activePane) },
                    onInvertSelection = { viewModel.invertSelection(state.activePane) },
                    onClearSelection = { viewModel.clearSelection(state.activePane) },
                    onCompareSelected = viewModel::compareSelectedFiles,
                    onNewItemDialog = { kind -> viewModel.openDialog(FileManagerDialog.NewItem(kind)) },
                    onSortDialog = { viewModel.openDialog(FileManagerDialog.SortOptions) },
                    onToggleHidden = viewModel::toggleShowHidden,
                    onExit = { navigator.pop() },
                    modifier = contentModifier,
                )
            }

            FileManagerDialogsHost(
                state = state,
                theme = theme,
                onDismiss = viewModel::dismissDialog,
                onCopyPath = copyText,
                onOpenText = { viewModel.openTextEditor(it) },
                onOpenHex = { viewModel.openHexViewer(it) },
                onOpenArchive = { viewModel.openArchiveInPane(state.activePane, it) },
                onOpenImage = viewModel::openImageViewer,
                onOpenVideo = viewModel::openVideoPlayer,
                onOpenSystem = { viewModel.openSystemOrShare(context, it, share = false) },
                onShare = { viewModel.shareEntries(context, it) },
                onExtractHere = viewModel::extractHere,
                onFlashModule = { entry ->
                    viewModel.stageAndFlashModule(entry) { uri ->
                        navigator.push(Route.Flash(FlashIt.FlashModules(listOf(uri))))
                    }
                },
                onRunInTerminal = { entry ->
                    viewModel.dismissDialog()
                    navigator.push(Route.Terminal(FileSystemEngine.parentOf(entry.path), state.isRootEnabled))
                },
                onOpenScriptAction = viewModel::openScriptActionDialog,
                onUpdateScriptPrefs = viewModel::updateScriptDialogPrefs,
                onExecuteScript = viewModel::executeScript,
                onOpenCopyConfirm = { entries -> viewModel.openCopyMoveConfirm(entries, isMove = false) },
                onOpenMoveConfirm = { entries -> viewModel.openCopyMoveConfirm(entries, isMove = true) },
                onConfirmCopyMove = { entries, isMove ->
                    if (isMove) viewModel.moveToOpposite(entries) else viewModel.copyToOpposite(entries)
                },
                onOpenAs = { entry -> viewModel.openDialog(FileManagerDialog.OpenAs(entry)) },
                onOpenRename = { entries ->
                    viewModel.openDialog(if (entries.size == 1) FileManagerDialog.Rename(entries.single())
                        else FileManagerDialog.BatchRename(entries))
                },
                onConfirmRename = viewModel::renameEntry,
                onConfirmBatchRename = viewModel::batchRename,
                onConfirmNewItem = viewModel::createNewItem,
                onOpenDelete = { viewModel.openDialog(FileManagerDialog.DeleteConfirm(it)) },
                onConfirmDelete = viewModel::deleteEntries,
                onOpenPermissions = viewModel::openPermissionsDialog,
                onApplyPermissions = viewModel::applyPermissions,
                onOpenProperties = viewModel::openProperties,
                onCalculateHashes = viewModel::calculateHashes,
                onOpenCompress = { list ->
                    val defaultName = if (list.size == 1) list.first().name.substringBeforeLast('.') else "archive"
                    viewModel.openDialog(FileManagerDialog.Compress(list, defaultName.ifBlank { "archive" }))
                },
                onConfirmCompress = viewModel::compressEntries,
                onSetSort = viewModel::setSort,
                onSearch = viewModel::runSearch,
                onJumpPath = viewModel::jumpToPath,
                onJumpFromAppDetail = viewModel::jumpFromAppDetail,
                onAddBookmark = viewModel::addCurrentBookmark,
                onRemoveBookmark = viewModel::removeCustomBookmark,
                onToggleAppSystem = { viewModel.openAppExtractor(it) },
                onExtractApp = viewModel::extractInstalledApp,
                onInstallApk = { staged -> viewModel.installApk(context, staged) },
                onInspectApk = viewModel::openApkInspector,
                onInspectArchiveBrowse = { filePath ->
                    val entry = FileEntry(name = filePath.substringAfterLast('/'), path = filePath, isDirectory = false)
                    viewModel.openArchiveInPane(state.activePane, entry)
                },
            )
        }
    }
}
