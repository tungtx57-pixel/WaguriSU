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
import androidx.compose.ui.unit.Dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.sukisu.nova.R
import com.sukisu.nova.ui.LocalUiMode
import com.sukisu.nova.ui.UiMode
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
            state.scriptRunner != null -> {
                if (state.scriptRunner?.isRunning == true) {
                    viewModel.stopRunningScript()
                } else {
                    viewModel.closeScriptRunner()
                }
            }
            state.textEditor != null -> viewModel.closeTextEditor()
            state.hexViewer != null -> viewModel.closeHexViewer()
            state.diffViewer != null -> viewModel.closeDiffViewer()
            state.imageViewer != null -> viewModel.closeImageViewer()
            state.activeDialog != null -> viewModel.dismissDialog()
            state.activePaneState.selectedPaths.isNotEmpty() -> viewModel.clearSelection(state.activePane)
            viewModel.navigateBack(state.activePane) -> Unit
            else -> navigator.pop()
        }
    }

    BackHandler(enabled = state.scriptRunner != null || state.textEditor != null || state.hexViewer != null || state.diffViewer != null || state.imageViewer != null || state.activeDialog != null || state.activePaneState.selectedPaths.isNotEmpty() || state.activePaneState.archive != null || state.activePaneState.backStack.isNotEmpty()) {
        handleBack()
    }

    val body: @Composable (FileManagerTheme, Dp, Modifier) -> Unit = { theme, topPadding, contentModifier ->
        ProvideFmMaterialTheme(theme) {
            when {
                state.scriptRunner != null -> FileManagerScriptRunnerOverlay(
                    runner = state.scriptRunner!!,
                    theme = theme,
                    topPadding = topPadding,
                    onSendInput = viewModel::sendScriptInput,
                    onStop = viewModel::stopRunningScript,
                    onRerun = viewModel::rerunScript,
                    onCopyOutput = { text ->
                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                        cm?.setPrimaryClip(ClipData.newPlainText("WaguriSU Script Output", text))
                        Toast.makeText(context, R.string.fm_script_copied, Toast.LENGTH_SHORT).show()
                    },
                    onSaveLog = viewModel::saveScriptOutput,
                    onClear = viewModel::clearScriptOutput,
                    onClose = viewModel::closeScriptRunner,
                )

                state.textEditor != null -> FileManagerTextEditorOverlay(
                    editor = state.textEditor!!,
                    theme = theme,
                    topPadding = topPadding,
                    onContentChange = viewModel::updateEditorContent,
                    onUndo = viewModel::editorUndo,
                    onRedo = viewModel::editorRedo,
                    onSave = viewModel::saveEditor,
                    onEncodingChange = viewModel::setEditorEncoding,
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

                state.imageViewer != null -> FileManagerImageOverlay(
                    image = state.imageViewer!!,
                    topPadding = topPadding,
                    onClose = viewModel::closeImageViewer,
                )

                else -> FileManagerDualPaneContent(
                    state = state,
                    theme = theme,
                    visibleEntriesFor = viewModel::visibleEntries,
                    onSelectPane = viewModel::setActivePane,
                    onToggleRoot = viewModel::setRootEnabled,
                    onToggleDualPane = viewModel::toggleDualPane,
                    onSwapPanes = viewModel::swapPanes,
                    onSyncOpposite = viewModel::syncActiveToOpposite,
                    onRemount = viewModel::remount,
                    onOpenBookmarks = { viewModel.openDialog(FileManagerDialog.Bookmarks) },
                    onOpenSearch = { viewModel.openDialog(FileManagerDialog.Search()) },
                    onOpenAppExtractor = { viewModel.openAppExtractor(false) },
                    onOpenTerminalHere = {
                        val target = state.activePaneState.let { p ->
                            p.archive?.let { FileSystemEngine.parentOf(it.archivePath) } ?: p.currentPath
                        }
                        navigator.push(Route.Terminal(initialDir = target))
                    },
                    onNavigateUp = { viewModel.navigateUp(it) },
                    onExitArchive = viewModel::exitArchive,
                    onExtractArchiveAll = { archive ->
                        viewModel.extractArchiveEntries(archive, null, state.oppositePaneState.currentPath)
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
                    onCopyToOther = { viewModel.copyToOpposite() },
                    onMoveToOther = { viewModel.moveToOpposite() },
                    onDeleteSelected = {
                        val sel = viewModel.selectedOrSingleEntries()
                        if (sel.isNotEmpty()) viewModel.openDialog(FileManagerDialog.DeleteConfirm(sel))
                    },
                    onRenameOrBatch = {
                        val sel = viewModel.selectedOrSingleEntries()
                        when {
                            sel.size == 1 -> viewModel.openDialog(FileManagerDialog.Rename(sel.first()))
                            sel.size > 1 -> viewModel.openDialog(FileManagerDialog.BatchRename(sel))
                        }
                    },
                    onPermissionsSelected = {
                        val sel = viewModel.selectedOrSingleEntries()
                        if (sel.isNotEmpty()) viewModel.openPermissionsDialog(sel)
                    },
                    onCompressSelected = {
                        val sel = viewModel.selectedOrSingleEntries()
                        if (sel.isNotEmpty()) {
                            val defaultName = if (sel.size == 1) sel.first().name.substringBeforeLast('.') else "archive"
                            viewModel.openDialog(FileManagerDialog.Compress(sel, defaultName.ifBlank { "archive" }))
                        }
                    },
                    onCompareSelected = viewModel::compareSelectedFiles,
                    onPropertiesSelected = {
                        viewModel.selectedOrSingleEntries().firstOrNull()?.let(viewModel::openProperties)
                    },
                    onNewItemDialog = { kind -> viewModel.openDialog(FileManagerDialog.NewItem(kind)) },
                    onSortDialog = { viewModel.openDialog(FileManagerDialog.SortOptions) },
                    onToggleHidden = viewModel::toggleShowHidden,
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
                onOpenSystem = { viewModel.openSystemOrShare(context, it, share = false) },
                onShare = { viewModel.openSystemOrShare(context, it, share = true) },
                onExtractHere = viewModel::extractHere,
                onFlashModule = { entry ->
                    viewModel.stageAndFlashModule(entry) { uri ->
                        navigator.push(Route.Flash(FlashIt.FlashModules(listOf(uri))))
                    }
                },
                onRunInTerminal = { entry ->
                    navigator.push(Route.Terminal(initialDir = FileSystemEngine.parentOf(entry.path)))
                },
                onOpenScriptAction = viewModel::openScriptActionDialog,
                onUpdateScriptPrefs = viewModel::updateScriptDialogPrefs,
                onExecuteScript = viewModel::executeScript,
                onCopyEntry = { viewModel.copyToOpposite(listOf(it)) },
                onMoveEntry = { viewModel.moveToOpposite(listOf(it)) },
                onOpenRename = { viewModel.openDialog(FileManagerDialog.Rename(it)) },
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
                onAddBookmark = viewModel::addCurrentBookmark,
                onRemoveBookmark = viewModel::removeCustomBookmark,
                onToggleAppSystem = { viewModel.openAppExtractor(it) },
                onExtractApp = viewModel::extractInstalledApp,
                onInstallApk = { staged -> viewModel.installApk(context, staged) },
                onInspectArchiveBrowse = { filePath ->
                    val entry = FileEntry(name = filePath.substringAfterLast('/'), path = filePath, isDirectory = false)
                    viewModel.openArchiveInPane(state.activePane, entry)
                },
            )
        }
    }

    when (LocalUiMode.current) {
        UiMode.KaoriosMiuix -> FileManagerKaoriosMiuix(
            state = state,
            onBack = { navigator.pop() },
            onRefresh = viewModel::refreshBoth,
            content = body,
        )
        UiMode.Miuix -> FileManagerMiuix(
            state = state,
            onBack = { navigator.pop() },
            onRefresh = viewModel::refreshBoth,
            content = body,
        )
        UiMode.Material -> FileManagerMaterial(
            state = state,
            onBack = { navigator.pop() },
            onRefresh = viewModel::refreshBoth,
            content = body,
        )
    }
}
