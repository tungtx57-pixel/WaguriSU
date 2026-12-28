package com.sukisu.nova.ui.screen.filemanager

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.Android
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Article
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.DriveFileMove
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Extension
import androidx.compose.material.icons.rounded.FilterList
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SdStorage
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Sort
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.Swipe
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.ViewCarousel
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.foundation.Canvas
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.sukisu.nova.R
import com.sukisu.nova.ui.component.rememberControlledTextFieldState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

@Composable
internal fun MtBrowser(
    state: FileManagerUiState,
    theme: FileManagerTheme,
    visibleEntriesFor: (PaneState) -> List<FileEntry>,
    onSelectPane: (PaneSide) -> Unit,
    onOpenDrawer: () -> Unit,
    onCloseDrawer: () -> Unit,
    onToggleRoot: (Boolean) -> Unit,
    onToggleDualPane: () -> Unit,
    onSwapPanes: () -> Unit,
    onSyncOpposite: () -> Unit,
    onRemount: (Boolean) -> Unit,
    onRefresh: () -> Unit,
    onJumpPathDialog: (String) -> Unit,
    onJumpToPath: (String) -> Unit,
    onOpenBookmarks: () -> Unit,
    onAddBookmark: () -> Unit,
    onSetAsHome: () -> Unit,
    onGoHome: () -> Unit,
    onOpenSearch: () -> Unit,
    onOpenInstalledApps: () -> Unit,
    onOpenTextEditorBlank: () -> Unit,
    onOpenTerminalSimulator: () -> Unit,
    onToggleInlineFilter: () -> Unit,
    onNavigateBack: (PaneSide) -> Unit,
    onNavigateHistory: (PaneSide, Int) -> Unit,
    onNavigateUp: (PaneSide) -> Unit,
    onExitArchive: (PaneSide) -> Unit,
    onExtractArchiveAll: (ArchiveSession, String) -> Unit,
    onFlashArchiveModule: (ArchiveSession) -> Unit,
    onFilterChange: (PaneSide, String) -> Unit,
    onEntryClick: (PaneSide, FileEntry) -> Unit,
    onEntryLongClick: (PaneSide, FileEntry) -> Unit,
    onToggleSelect: (PaneSide, String) -> Unit,
    onSelectAll: () -> Unit,
    onInvertSelection: () -> Unit,
    onClearSelection: () -> Unit,
    onCopyToOther: () -> Unit,
    onMoveToOther: () -> Unit,
    onDeleteSelected: () -> Unit,
    onRenameOrBatch: () -> Unit,
    onPermissionsSelected: () -> Unit,
    onCompressSelected: () -> Unit,
    onCompareSelected: () -> Unit,
    onPropertiesSelected: () -> Unit,
    onNewItemDialog: (NewItemKind) -> Unit,
    onSortDialog: () -> Unit,
    onToggleHidden: () -> Unit,
    onExit: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val active = state.activePaneState
    val activeVisible = remember(active.entries, active.showHidden, active.filterQuery) { visibleEntriesFor(active) }
    val activeFolders = remember(activeVisible) { activeVisible.count { it.isDirectory } }
    val activeFiles = activeVisible.size - activeFolders

    Box(modifier = modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            MtTopAppBar(
                state = state,
                activeFolders = activeFolders,
                activeFiles = activeFiles,
                theme = theme,
                onOpenDrawer = onOpenDrawer,
                onJumpPathDialog = { onJumpPathDialog(active.currentPath) },
                onRefresh = onRefresh,
                onOpenSearch = onOpenSearch,
                onSelectAll = onSelectAll,
                onToggleInlineFilter = onToggleInlineFilter,
                onSortDialog = onSortDialog,
                onOpenTerminalSimulator = onOpenTerminalSimulator,
                onToggleHidden = onToggleHidden,
                onToggleRoot = onToggleRoot,
                onAddBookmark = onAddBookmark,
                onSetAsHome = onSetAsHome,
                onToggleDualPane = onToggleDualPane,
                onSwapPanes = onSwapPanes,
                onSyncOpposite = onSyncOpposite,
                onRemount = onRemount,
                onExit = onExit,
            )

            // Optional inline filter bar (toggled from overflow menu)
            AnimatedVisibility(
                visible = state.inlineFilterVisible,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut(),
            ) {
                val filterState = rememberControlledTextFieldState(active.filterQuery) { q ->
                    onFilterChange(active.side, q)
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(theme.cardHighColor)
                        .padding(horizontal = 12.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(Icons.Rounded.FilterList, null, tint = theme.accentColor, modifier = Modifier.size(18.dp))
                    BasicTextField(
                        state = filterState,
                        lineLimits = TextFieldLineLimits.SingleLine,
                        textStyle = TextStyle(color = theme.onSurface, fontSize = 13.sp, fontFamily = FontFamily.Monospace),
                        cursorBrush = SolidColor(theme.accentColor),
                        modifier = Modifier.weight(1f),
                        decorator = { inner ->
                            Box(contentAlignment = Alignment.CenterStart) {
                                if (active.filterQuery.isEmpty()) {
                                    Text(stringResource(R.string.fm_filter_hint), color = theme.onSurfaceVariant, fontSize = 12.5.sp)
                                }
                                inner()
                            }
                        },
                    )
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = null,
                        tint = theme.onSurfaceVariant,
                        modifier = Modifier
                            .size(20.dp)
                            .clickable {
                                filterState.clearText()
                                onToggleInlineFilter()
                            },
                    )
                }
            }

            if (state.isBusy) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(theme.accentColor.copy(alpha = 0.14f))
                        .padding(horizontal = 12.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(13.dp), strokeWidth = 2.dp, color = theme.accentColor)
                    Text(
                        text = state.busyLabel.ifBlank { stringResource(R.string.fm_calculating) },
                        color = theme.onSurface,
                        fontSize = 11.5.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            HorizontalDivider(thickness = 0.5.dp, color = theme.borderColor)

            var split by rememberSaveable { mutableFloatStateOf(0.5f) }
            var width by remember { mutableIntStateOf(0) }
            val positions = remember { mutableMapOf<PaneSide, ScrollHistory>() }
            Row(
                Modifier.weight(1f).fillMaxWidth().background(theme.surfaceColor)
                    .onSizeChanged { width = it.width },
            ) {
                val panes = if (state.isDualPane) listOf(state.leftPane, state.rightPane) else listOf(active)
                for (pane in panes) {
                    val side = pane.side
                    if (state.isDualPane && side == PaneSide.RIGHT) {
                        Box(
                            Modifier.fillMaxHeight().width(12.dp)
                                .draggable(
                                    orientation = Orientation.Horizontal,
                                    state = rememberDraggableState { dx ->
                                        if (width > 0) split = (split + dx / width).coerceIn(0.32f, 0.68f)
                                    },
                                )
                                .clickable { split = 0.5f },
                            contentAlignment = Alignment.Center,
                        ) {
                            Box(Modifier.fillMaxHeight().width(1.dp).background(theme.borderColor))
                            Box(Modifier.size(4.dp, 36.dp).background(theme.onSurfaceVariant, CircleShape))
                        }
                    }
                    key(pane.initialSide) {
                        val entries = if (side == active.side) activeVisible else
                            remember(pane.entries, pane.showHidden, pane.filterQuery) { visibleEntriesFor(pane) }
                        BrowserColumn(
                            pane = pane,
                            entries = entries,
                            history = positions.getOrPut(pane.initialSide) { ScrollHistory() },
                            highlightedPaths = state.highlightedPaths,
                            isActive = side == active.side,
                            isDual = state.isDualPane,
                            theme = theme,
                            onFocus = { if (side != active.side) onSelectPane(side) },
                            onPath = { path ->
                                onSelectPane(side)
                                if (path == pane.currentPath) onJumpPathDialog(path) else onJumpToPath(path)
                            },
                            onNavigateUp = { onSelectPane(side); onNavigateUp(side) },
                            onExitArchive = { onSelectPane(side); onExitArchive(side) },
                            onExtractArchiveAll = { archive ->
                                val other = if (side == PaneSide.LEFT) state.rightPane else state.leftPane
                                onSelectPane(side)
                                onExtractArchiveAll(archive, other.currentPath)
                            },
                            onFlashArchiveModule = { onSelectPane(side); onFlashArchiveModule(it) },
                            onEntryClick = { onEntryClick(side, it) },
                            onEntryLongClick = { onEntryLongClick(side, it) },
                            onToggleSelect = { onToggleSelect(side, it) },
                            modifier = Modifier.weight(if (side == PaneSide.LEFT) split else 1f - split).fillMaxHeight(),
                        )
                    }
                }
            }

            HorizontalDivider(thickness = 0.5.dp, color = theme.borderColor)

            // Bottom bar: MT 5-icon bar (<, >, +, ⇄, ↑) or contextual selection action bar
            if (active.selectedPaths.isNotEmpty()) {
                MtSelectionActionBar(
                    selectedCount = active.selectedPaths.size,
                    theme = theme,
                    onCopyToOther = onCopyToOther,
                    onMoveToOther = onMoveToOther,
                    onDeleteSelected = onDeleteSelected,
                    onRenameOrBatch = onRenameOrBatch,
                    onSelectAll = onSelectAll,
                    onInvertSelection = onInvertSelection,
                    onPermissionsSelected = onPermissionsSelected,
                    onCompressSelected = onCompressSelected,
                    onCompareSelected = onCompareSelected,
                    onPropertiesSelected = onPropertiesSelected,
                    onClearSelection = onClearSelection,
                )
            } else {
                MtBottomNavBar(
                    pane = active,
                    canUp = active.currentPath != "/" || active.archive != null,
                    isDualPane = state.isDualPane,
                    theme = theme,
                    onBack = { onNavigateBack(active.side) },
                    onHistory = { onNavigateHistory(active.side, it) },
                    onNewItemDialog = onNewItemDialog,
                    onSwapPanes = onSwapPanes,
                    onToggleDualPane = onToggleDualPane,
                    onUp = { onNavigateUp(active.side) },
                    onGoHome = onGoHome,
                )
            }
        }

        // Animated Left Navigation Drawer scrim + slide-in panel
        AnimatedVisibility(
            visible = state.showDrawer,
            enter = fadeIn(),
            exit = fadeOut(),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.45f))
                    .clickable(interactionSource = null, indication = null, onClick = onCloseDrawer),
            )
        }
        AnimatedVisibility(
            visible = state.showDrawer,
            enter = slideInHorizontally { -it },
            exit = slideOutHorizontally { -it },
        ) {
            MtLeftDrawerPanel(
                state = state,
                theme = theme,
                onToggleRoot = onToggleRoot,
                onJumpToPath = { path ->
                    onCloseDrawer()
                    onJumpToPath(path)
                },
                onOpenInstalledApps = onOpenInstalledApps,
                onOpenTextEditorBlank = onOpenTextEditorBlank,
                onOpenTerminalSimulator = onOpenTerminalSimulator,
                onOpenSearch = {
                    onCloseDrawer()
                    onOpenSearch()
                },
                onOpenBookmarks = {
                    onCloseDrawer()
                    onOpenBookmarks()
                },
            )
        }
    }
}

@Composable
private fun MtTopAppBar(
    state: FileManagerUiState,
    activeFolders: Int,
    activeFiles: Int,
    theme: FileManagerTheme,
    onOpenDrawer: () -> Unit,
    onJumpPathDialog: () -> Unit,
    onRefresh: () -> Unit,
    onOpenSearch: () -> Unit,
    onSelectAll: () -> Unit,
    onToggleInlineFilter: () -> Unit,
    onSortDialog: () -> Unit,
    onOpenTerminalSimulator: () -> Unit,
    onToggleHidden: () -> Unit,
    onToggleRoot: (Boolean) -> Unit,
    onAddBookmark: () -> Unit,
    onSetAsHome: () -> Unit,
    onToggleDualPane: () -> Unit,
    onSwapPanes: () -> Unit,
    onSyncOpposite: () -> Unit,
    onRemount: (Boolean) -> Unit,
    onExit: () -> Unit,
) {
    var menuOpen by remember { mutableStateOf(false) }
    val active = state.activePaneState
    val displayPath = if (active.archive != null) {
        val base = active.archive.archivePath.substringAfterLast('/')
        if (active.archive.innerDir.isEmpty()) "[$base]" else "[$base]/${active.archive.innerDir}"
    } else {
        active.currentPath
    }
    val diskLabel = state.activeDiskInfo?.let { info ->
        "  " + stringResource(
            R.string.fm_disk_usage,
            FileSystemEngine.formatShortSize(info.usedBytes),
            FileSystemEngine.formatShortSize(info.totalBytes),
        )
    }.orEmpty()

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(theme.cardColor)
            .padding(horizontal = 4.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(42.dp)
                .clip(CircleShape)
                .clickable(onClick = onOpenDrawer),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Filled.Menu, contentDescription = null, tint = theme.onSurface, modifier = Modifier.size(22.dp))
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .clip(RoundedCornerShape(8.dp))
                .clickable(onClick = onJumpPathDialog)
                .padding(horizontal = 6.dp, vertical = 3.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                Text(
                    text = displayPath,
                    color = theme.onSurface,
                    fontSize = 14.5.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.StartEllipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (state.isRootEnabled) {
                    Text(
                        text = "#",
                        color = theme.rootColor,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace,
                        modifier = Modifier
                            .clip(RoundedCornerShape(4.dp))
                            .background(theme.rootColor.copy(alpha = 0.16f))
                            .padding(horizontal = 4.dp, vertical = 0.5.dp),
                    )
                }
            }
            Text(
                text = stringResource(R.string.fm_pane_counts, activeFolders, activeFiles) + diskLabel,
                color = theme.onSurfaceVariant,
                fontSize = 10.sp,
                fontFamily = FontFamily.Monospace,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }

        Box(Modifier.size(42.dp).clickable(onClick = onOpenSearch), contentAlignment = Alignment.Center) {
            Icon(Icons.Rounded.Search, stringResource(R.string.fm_search_title), tint = theme.onSurface)
        }
        Box {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(CircleShape)
                    .clickable { menuOpen = true },
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Filled.MoreVert, contentDescription = null, tint = theme.onSurface, modifier = Modifier.size(22.dp))
            }
            DropdownMenu(
                expanded = menuOpen,
                onDismissRequest = { menuOpen = false },
                containerColor = theme.dialogColor,
            ) {
                MtMenuItem(Icons.Rounded.Refresh, stringResource(R.string.refresh), theme.onSurface) {
                    menuOpen = false; onRefresh()
                }
                MtMenuItem(Icons.Rounded.Check, stringResource(R.string.fm_select_all), theme.onSurface) {
                    menuOpen = false; onSelectAll()
                }
                MtMenuItem(Icons.Rounded.FilterList, stringResource(R.string.fm_menu_filter), theme.onSurface) {
                    menuOpen = false; onToggleInlineFilter()
                }
                MtMenuItem(Icons.Rounded.Sort, stringResource(R.string.fm_sort), theme.onSurface) {
                    menuOpen = false; onSortDialog()
                }
                MtMenuItem(Icons.Rounded.Terminal, stringResource(R.string.fm_open_in_terminal), theme.accentColor) {
                    menuOpen = false; onOpenTerminalSimulator()
                }
                MtMenuItem(
                    icon = if (active.showHidden) Icons.Rounded.Visibility else Icons.Rounded.VisibilityOff,
                    label = stringResource(R.string.fm_menu_hidden_files),
                    tint = if (active.showHidden) theme.accentColor else theme.onSurface,
                ) {
                    menuOpen = false; onToggleHidden()
                }
                MtMenuItem(
                    icon = Icons.Rounded.AdminPanelSettings,
                    label = stringResource(if (state.isRootEnabled) R.string.fm_root_mode else R.string.fm_user_mode),
                    tint = if (state.isRootEnabled) theme.rootColor else theme.onSurface,
                ) {
                    menuOpen = false; onToggleRoot(!state.isRootEnabled)
                }
                HorizontalDivider(thickness = 0.5.dp, color = theme.borderColor)
                MtMenuItem(Icons.Rounded.Star, stringResource(R.string.fm_add_bookmark), theme.onSurface) {
                    menuOpen = false; onAddBookmark()
                }
                MtMenuItem(Icons.Rounded.Home, stringResource(R.string.fm_menu_set_home), theme.onSurface) {
                    menuOpen = false; onSetAsHome()
                }
                MtMenuItem(
                    icon = Icons.Rounded.ViewCarousel,
                    label = stringResource(if (state.isDualPane) R.string.fm_single_pane else R.string.fm_dual_pane),
                    tint = theme.onSurface,
                ) {
                    menuOpen = false; onToggleDualPane()
                }
                if (state.isDualPane) {
                    MtMenuItem(Icons.Rounded.Swipe, stringResource(R.string.fm_swap_panes), theme.onSurface) {
                        menuOpen = false; onSwapPanes()
                    }
                    MtMenuItem(Icons.Rounded.ContentCopy, stringResource(R.string.fm_sync_pane), theme.onSurface) {
                        menuOpen = false; onSyncOpposite()
                    }
                }
                if (state.isRootEnabled) {
                    HorizontalDivider(thickness = 0.5.dp, color = theme.borderColor)
                    MtMenuItem(Icons.Rounded.LockOpen, stringResource(R.string.fm_remount_rw), theme.rootColor) {
                        menuOpen = false; onRemount(true)
                    }
                    MtMenuItem(Icons.Rounded.Lock, stringResource(R.string.fm_remount_ro), theme.onSurfaceVariant) {
                        menuOpen = false; onRemount(false)
                    }
                }
                HorizontalDivider(thickness = 0.5.dp, color = theme.borderColor)
                MtMenuItem(Icons.Rounded.Close, stringResource(R.string.fm_menu_exit), theme.errorColor) {
                    menuOpen = false; onExit()
                }
            }
        }
    }
}

@Composable
private fun MtMenuItem(
    icon: ImageVector,
    label: String,
    tint: Color,
    onClick: () -> Unit,
) {
    DropdownMenuItem(
        text = { Text(label, color = tint, fontSize = 13.5.sp) },
        leadingIcon = { Icon(icon, null, tint = tint, modifier = Modifier.size(19.dp)) },
        onClick = onClick,
    )
}

@Composable
private fun MtLeftDrawerPanel(
    state: FileManagerUiState,
    theme: FileManagerTheme,
    onToggleRoot: (Boolean) -> Unit,
    onJumpToPath: (String) -> Unit,
    onOpenInstalledApps: () -> Unit,
    onOpenTextEditorBlank: () -> Unit,
    onOpenTerminalSimulator: () -> Unit,
    onOpenSearch: () -> Unit,
    onOpenBookmarks: () -> Unit,
) {
    var localExpanded by remember { mutableStateOf(true) }
    var toolsExpanded by remember { mutableStateOf(true) }

    Column(
        modifier = Modifier
            .fillMaxHeight()
            .width(284.dp)
            .background(theme.dialogColor)
            .verticalScroll(rememberScrollState()),
    ) {
        // Branded Drawer Header
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(theme.accentColor.copy(alpha = if (theme.isDark) 0.18f else 0.12f))
                .padding(horizontal = 16.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = "WaguriSU",
                color = theme.onSurface,
                fontSize = 19.sp,
                fontWeight = FontWeight.Bold,
            )
            val modeColor = if (state.isRootEnabled) theme.rootColor else theme.accentColor
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(modeColor.copy(alpha = 0.18f))
                    .border(0.6.dp, modeColor.copy(alpha = 0.45f), RoundedCornerShape(8.dp))
                    .clickable { onToggleRoot(!state.isRootEnabled) }
                    .padding(horizontal = 9.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                Icon(Icons.Rounded.AdminPanelSettings, null, tint = modeColor, modifier = Modifier.size(14.dp))
                Text(
                    text = stringResource(if (state.isRootEnabled) R.string.fm_root_mode else R.string.fm_user_mode),
                    color = modeColor,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }

        // Collapsible Local section
        DrawerSectionHeader(
            title = stringResource(R.string.fm_drawer_local),
            expanded = localExpanded,
            theme = theme,
            onToggle = { localExpanded = !localExpanded },
        )
        AnimatedVisibility(visible = localExpanded) {
            Column {
                DrawerStorageItem(
                    icon = Icons.Rounded.Storage,
                    title = stringResource(R.string.fm_drawer_root_dir),
                    space = state.rootStorage,
                    theme = theme,
                    onClick = { onJumpToPath("/") },
                )
                DrawerStorageItem(
                    icon = Icons.Rounded.SdStorage,
                    title = stringResource(R.string.fm_drawer_storage_dir),
                    space = state.internalStorage,
                    theme = theme,
                    onClick = { onJumpToPath("/sdcard") },
                )
            }
        }

        HorizontalDivider(thickness = 0.5.dp, color = theme.borderColor, modifier = Modifier.padding(vertical = 4.dp))

        // Collapsible Tools section
        DrawerSectionHeader(
            title = stringResource(R.string.fm_drawer_tools),
            expanded = toolsExpanded,
            theme = theme,
            onToggle = { toolsExpanded = !toolsExpanded },
        )
        AnimatedVisibility(visible = toolsExpanded) {
            Column {
                DrawerNavRow(Icons.Rounded.Apps, stringResource(R.string.fm_extract_apps), Color(0xFF3FB950), theme, onOpenInstalledApps)
                DrawerNavRow(Icons.Rounded.Article, stringResource(R.string.fm_drawer_text_editor), theme.accentColor, theme, onOpenTextEditorBlank)
                DrawerNavRow(Icons.Rounded.Terminal, stringResource(R.string.fm_drawer_terminal), Color(0xFF2CE6FF), theme, onOpenTerminalSimulator)
                DrawerNavRow(Icons.Rounded.Search, stringResource(R.string.fm_search_title), theme.onSurfaceVariant, theme, onOpenSearch)
                DrawerNavRow(Icons.Rounded.Star, stringResource(R.string.fm_bookmarks), Color(0xFFE3B341), theme, onOpenBookmarks)
            }
        }

        HorizontalDivider(thickness = 0.5.dp, color = theme.borderColor, modifier = Modifier.padding(vertical = 4.dp))

        // Quick Bookmarks
        state.bookmarks.sortedByDescending { it.isCustom }.forEach { bm ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onJumpToPath(bm.path) }
                    .padding(horizontal = 16.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Icon(
                    imageVector = if (bm.isCustom) Icons.Rounded.Star else Icons.Rounded.Folder,
                    contentDescription = null,
                    tint = if (bm.isCustom) Color(0xFFE3B341) else Color(0xFFF5A623),
                    modifier = Modifier.size(19.dp),
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(bm.label, color = theme.onSurface, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(bm.path, color = theme.onSurfaceVariant, fontSize = 10.sp, fontFamily = FontFamily.Monospace, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
        Spacer(Modifier.height(16.dp))
    }
}

@Composable
private fun DrawerSectionHeader(
    title: String,
    expanded: Boolean,
    theme: FileManagerTheme,
    onToggle: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onToggle)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            color = theme.accentColor,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.weight(1f),
        )
        Icon(
            imageVector = if (expanded) Icons.Rounded.KeyboardArrowUp else Icons.Rounded.KeyboardArrowDown,
            contentDescription = null,
            tint = theme.onSurfaceVariant,
            modifier = Modifier.size(18.dp),
        )
    }
}

@Composable
private fun DrawerStorageItem(
    icon: ImageVector,
    title: String,
    space: StorageSpaceInfo?,
    theme: FileManagerTheme,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(icon, null, tint = Color(0xFF2196F3), modifier = Modifier.size(22.dp))
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(title, color = theme.onSurface, fontSize = 13.5.sp, fontWeight = FontWeight.Medium)
            if (space != null && space.totalBytes > 0L) {
                LinearProgressIndicator(
                    progress = { space.usedFraction },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(3.5.dp)
                        .clip(RoundedCornerShape(2.dp)),
                    color = Color(0xFF2196F3),
                    trackColor = theme.borderColor.copy(alpha = 0.6f),
                )
                Text(
                    text = stringResource(
                        R.string.fm_drawer_storage_stat,
                        FileSystemEngine.formatShortSize(space.usedBytes),
                        FileSystemEngine.formatShortSize(space.availableBytes),
                    ),
                    color = theme.onSurfaceVariant,
                    fontSize = 10.5.sp,
                    fontFamily = FontFamily.Monospace,
                )
            }
        }
    }
}

@Composable
private fun DrawerNavRow(
    icon: ImageVector,
    label: String,
    tint: Color,
    theme: FileManagerTheme,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Icon(icon, null, tint = tint, modifier = Modifier.size(21.dp))
        Text(label, color = theme.onSurface, fontSize = 13.5.sp, fontWeight = FontWeight.Medium)
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun MtBottomNavBar(
    pane: PaneState,
    canUp: Boolean,
    isDualPane: Boolean,
    theme: FileManagerTheme,
    onBack: () -> Unit,
    onHistory: (Int) -> Unit,
    onNewItemDialog: (NewItemKind) -> Unit,
    onSwapPanes: () -> Unit,
    onToggleDualPane: () -> Unit,
    onUp: () -> Unit,
    onGoHome: () -> Unit,
) {
    var addMenuOpen by remember { mutableStateOf(false) }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp)
            .background(theme.cardColor),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        for (direction in listOf(-1, 1)) {
            val back = direction < 0
            val paths = when {
                pane.archive != null -> emptyList()
                back -> pane.backStack
                else -> pane.forwardStack
            }
            val enabled = paths.isNotEmpty() || (back && pane.archive != null)
            var showHistory by remember(pane.side, pane.currentPath, paths) { mutableStateOf(false) }
            Box(
                Modifier.weight(1f).fillMaxHeight().combinedClickable(
                    enabled = enabled,
                    onClick = { if (back) onBack() else onHistory(1) },
                    onLongClick = if (paths.isEmpty()) null else ({ showHistory = true }),
                ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    if (back) Icons.AutoMirrored.Rounded.KeyboardArrowLeft else Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                    contentDescription = paths.lastOrNull(),
                    tint = if (enabled) theme.onSurface else theme.onSurfaceVariant.copy(alpha = 0.35f),
                )
                DropdownMenu(
                    expanded = showHistory,
                    onDismissRequest = { showHistory = false },
                    containerColor = theme.dialogColor,
                ) {
                    paths.asReversed().forEachIndexed { index, path ->
                        MtMenuItem(Icons.Rounded.Folder, path, theme.accentColor) {
                            showHistory = false
                            onHistory(direction * (index + 1))
                        }
                    }
                }
            }
        }
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .clickable { addMenuOpen = true },
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Rounded.Add, contentDescription = null, tint = theme.onSurface, modifier = Modifier.size(24.dp))
            DropdownMenu(
                expanded = addMenuOpen,
                onDismissRequest = { addMenuOpen = false },
                containerColor = theme.dialogColor,
            ) {
                MtMenuItem(Icons.Rounded.Folder, stringResource(R.string.fm_new_folder), Color(0xFFF5A623)) {
                    addMenuOpen = false; onNewItemDialog(NewItemKind.FOLDER)
                }
                MtMenuItem(Icons.Rounded.Description, stringResource(R.string.fm_new_file), theme.accentColor) {
                    addMenuOpen = false; onNewItemDialog(NewItemKind.FILE)
                }
                MtMenuItem(Icons.Rounded.Link, stringResource(R.string.fm_new_symlink), theme.rootColor) {
                    addMenuOpen = false; onNewItemDialog(NewItemKind.SYMLINK)
                }
            }
        }
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .combinedClickable(
                    onClick = if (isDualPane) onSwapPanes else onToggleDualPane,
                    onLongClick = onToggleDualPane,
                ),
            contentAlignment = Alignment.Center,
        ) {
            MtSwapArrowsIcon(tint = theme.onSurface)
        }
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .combinedClickable(
                    enabled = canUp,
                    onClick = onUp,
                    onLongClick = onGoHome,
                ),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Rounded.KeyboardArrowUp,
                contentDescription = null,
                tint = if (canUp) theme.onSurface else theme.onSurfaceVariant.copy(alpha = 0.35f),
                modifier = Modifier.size(24.dp),
            )
        }
    }
}

@Composable
private fun MtSwapArrowsIcon(
    tint: Color,
    modifier: Modifier = Modifier.size(22.dp),
) {
    Canvas(modifier = modifier) {
        val strokePx = 1.8.dp.toPx()
        val w = size.width
        val h = size.height
        val padX = w * 0.14f
        val topY = h * 0.34f
        val botY = h * 0.66f
        val headX = w * 0.20f
        val headY = h * 0.14f

        // Upper right-pointing arrow (→)
        drawLine(
            color = tint,
            start = Offset(padX, topY),
            end = Offset(w - padX, topY),
            strokeWidth = strokePx,
            cap = StrokeCap.Round,
        )
        val topHead = Path().apply {
            moveTo(w - padX - headX, topY - headY)
            lineTo(w - padX, topY)
            lineTo(w - padX - headX, topY + headY)
        }
        drawPath(
            path = topHead,
            color = tint,
            style = Stroke(width = strokePx, cap = StrokeCap.Round, join = StrokeJoin.Round),
        )

        // Lower left-pointing arrow (←)
        drawLine(
            color = tint,
            start = Offset(w - padX, botY),
            end = Offset(padX, botY),
            strokeWidth = strokePx,
            cap = StrokeCap.Round,
        )
        val botHead = Path().apply {
            moveTo(padX + headX, botY - headY)
            lineTo(padX, botY)
            lineTo(padX + headX, botY + headY)
        }
        drawPath(
            path = botHead,
            color = tint,
            style = Stroke(width = strokePx, cap = StrokeCap.Round, join = StrokeJoin.Round),
        )
    }
}

@Composable
private fun BottomIconButton(
    icon: ImageVector,
    tint: Color,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .fillMaxHeight()
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(24.dp))
    }
}

@Composable
private fun MtSelectionActionBar(
    selectedCount: Int,
    theme: FileManagerTheme,
    onCopyToOther: () -> Unit,
    onMoveToOther: () -> Unit,
    onDeleteSelected: () -> Unit,
    onRenameOrBatch: () -> Unit,
    onSelectAll: () -> Unit,
    onInvertSelection: () -> Unit,
    onPermissionsSelected: () -> Unit,
    onCompressSelected: () -> Unit,
    onCompareSelected: () -> Unit,
    onPropertiesSelected: () -> Unit,
    onClearSelection: () -> Unit,
) {
    var moreOpen by remember { mutableStateOf(false) }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(50.dp)
            .background(theme.cardHighColor)
            .padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = "$selectedCount",
            color = theme.accentColor,
            fontSize = 12.5.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 8.dp),
        )
        BottomIconButton(Icons.Rounded.ContentCopy, theme.accentColor, true, onCopyToOther, Modifier.weight(1f))
        BottomIconButton(Icons.Rounded.DriveFileMove, theme.onSurface, true, onMoveToOther, Modifier.weight(1f))
        BottomIconButton(Icons.Rounded.DeleteOutline, theme.errorColor, true, onDeleteSelected, Modifier.weight(1f))
        BottomIconButton(Icons.Rounded.Edit, theme.onSurface, true, onRenameOrBatch, Modifier.weight(1f))
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .clickable { moreOpen = true },
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Filled.MoreVert, contentDescription = null, tint = theme.onSurface, modifier = Modifier.size(21.dp))
            DropdownMenu(
                expanded = moreOpen,
                onDismissRequest = { moreOpen = false },
                containerColor = theme.dialogColor,
            ) {
                MtMenuItem(Icons.Rounded.Check, stringResource(R.string.fm_select_all), theme.onSurface) {
                    moreOpen = false; onSelectAll()
                }
                MtMenuItem(Icons.Rounded.Swipe, stringResource(R.string.fm_invert_selection), theme.onSurface) {
                    moreOpen = false; onInvertSelection()
                }
                MtMenuItem(Icons.Rounded.Tune, stringResource(R.string.fm_permissions), theme.onSurface) {
                    moreOpen = false; onPermissionsSelected()
                }
                MtMenuItem(Icons.Rounded.Backup, stringResource(R.string.fm_compress), theme.onSurface) {
                    moreOpen = false; onCompressSelected()
                }
                MtMenuItem(Icons.Rounded.Code, stringResource(R.string.fm_compare), theme.onSurface) {
                    moreOpen = false; onCompareSelected()
                }
                MtMenuItem(Icons.Rounded.Info, stringResource(R.string.fm_properties), theme.onSurface) {
                    moreOpen = false; onPropertiesSelected()
                }
            }
        }
        BottomIconButton(Icons.Rounded.Close, theme.onSurfaceVariant, true, onClearSelection, Modifier.weight(1f))
    }
}

private data class BrowserLocation(val path: String, val archive: String?, val innerDir: String?)

private class ScrollHistory : LinkedHashMap<BrowserLocation, Pair<Int, Int>>() {
    override fun removeEldestEntry(
        eldest: MutableMap.MutableEntry<BrowserLocation, Pair<Int, Int>>,
    ) = size > 32
}

@Composable
private fun DirectoryTrail(pane: PaneState, theme: FileManagerTheme, onPath: (String) -> Unit) {
    val path = pane.currentPath
    val scroll = rememberScrollState()
    LaunchedEffect(path, scroll.maxValue) { scroll.scrollTo(scroll.maxValue) }
    val parents = remember(path) {
        buildList {
            add("/")
            var prefix = ""
            for (part in path.split('/').filter { it.isNotEmpty() }) {
                prefix += "/$part"
                add(prefix)
            }
        }
    }
    Row(Modifier.fillMaxWidth().horizontalScroll(scroll), verticalAlignment = Alignment.CenterVertically) {
        parents.forEach { target ->
            if (target != "/") Text("›", color = theme.onSurfaceVariant, fontSize = 12.sp)
            Text(
                if (target == "/") "/" else target.substringAfterLast('/'),
                color = if (target == path) theme.accentColor else theme.onSurface,
                fontWeight = FontWeight.Medium,
                fontSize = 12.sp,
                maxLines = 1,
                modifier = Modifier.clickable { onPath(target) }.padding(horizontal = 8.dp, vertical = 9.dp),
            )
        }
    }
}

@Composable
private fun BrowserColumn(
    pane: PaneState,
    entries: List<FileEntry>,
    highlightedPaths: Set<String>,
    isActive: Boolean,
    isDual: Boolean,
    theme: FileManagerTheme,
    history: ScrollHistory,
    onPath: (String) -> Unit,
    onFocus: () -> Unit,
    onNavigateUp: () -> Unit,
    onExitArchive: () -> Unit,
    onExtractArchiveAll: (ArchiveSession) -> Unit,
    onFlashArchiveModule: (ArchiveSession) -> Unit,
    onEntryClick: (FileEntry) -> Unit,
    onEntryLongClick: (FileEntry) -> Unit,
    onToggleSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val archive = pane.archive
    val location = BrowserLocation(pane.currentPath, archive?.archivePath, archive?.innerDir)
    Column(modifier.clickable(interactionSource = null, indication = null, onClick = onFocus)) {
        Row(
            Modifier.fillMaxWidth()
                .background(if (isActive) theme.accentColor.copy(alpha = 0.09f) else theme.cardColor)
                .clickable(onClick = onFocus),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.weight(1f)) {
                if (archive == null) {
                    DirectoryTrail(pane, theme, onPath)
                } else {
                    Text(
                        archive.archivePath.substringAfterLast('/') + "/" + archive.innerDir,
                        color = theme.accentColor, fontSize = 12.sp, maxLines = 1,
                        overflow = TextOverflow.StartEllipsis, modifier = Modifier.padding(8.dp),
                    )
                }
            }
            if (pane.selectedPaths.isNotEmpty()) {
                Text("✓ ${pane.selectedPaths.size}", color = theme.accentColor,
                    fontSize = 11.sp, modifier = Modifier.padding(end = 6.dp))
            }
        }
        HorizontalDivider(color = if (isActive) theme.accentColor else theme.borderColor, thickness = 2.dp)
        if (archive != null) {
            Row(
                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                MiniActionPill(stringResource(R.string.fm_exit_archive), theme.onSurfaceVariant, onExitArchive)
                MiniActionPill(stringResource(R.string.fm_extract_to_other), theme.accentColor) {
                    onExtractArchiveAll(archive)
                }
                if (archive.isKsuModule) {
                    MiniActionPill(stringResource(R.string.fm_flash_module), theme.rootColor) {
                        onFlashArchiveModule(archive)
                    }
                }
            }
        }

        when {
            pane.isLoading -> Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.dp, color = theme.accentColor)
            }

            pane.error != null -> Box(
                modifier = Modifier.fillMaxSize().padding(12.dp),
                contentAlignment = Alignment.Center,
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = pane.error,
                        color = theme.errorColor,
                        fontSize = 11.5.sp,
                        fontFamily = FontFamily.Monospace,
                    )
                    MiniActionPill("..", theme.accentColor, onNavigateUp)
                }
            }

            else -> key(location, pane.filterQuery) {
                val saved = history[location].takeIf { pane.filterQuery.isEmpty() }
                val list = rememberLazyListState(saved?.first ?: 0, saved?.second ?: 0)
                DisposableEffect(list) {
                    onDispose {
                        if (pane.filterQuery.isEmpty()) {
                            history[location] = list.firstVisibleItemIndex to list.firstVisibleItemScrollOffset
                        }
                    }
                }
                LazyColumn(Modifier.fillMaxSize(), state = list) {
                    if ((pane.currentPath != "/" || archive != null) && pane.filterQuery.isBlank()) {
                        item(key = "__parent__") {
                            Row(
                                Modifier.fillMaxWidth().heightIn(min = 44.dp)
                                    .clickable(onClick = onNavigateUp).padding(horizontal = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(9.dp),
                            ) {
                                Icon(Icons.Rounded.Folder, null, Modifier.size(28.dp), tint = Color(0xFFF5A623))
                                Text("..", color = theme.onSurface, fontWeight = FontWeight.Bold)
                                Spacer(Modifier.weight(1f))
                                Icon(Icons.Rounded.KeyboardArrowUp, null, tint = theme.onSurfaceVariant)
                            }
                        }
                    }
                    if (entries.isEmpty()) {
                        item {
                            Box(Modifier.fillMaxWidth().padding(vertical = 28.dp), contentAlignment = Alignment.Center) {
                                Text(stringResource(R.string.fm_empty_dir), color = theme.onSurfaceVariant, fontSize = 12.sp)
                            }
                        }
                    }
                    items(entries, key = { it.path }) { entry ->
                        MtFileEntryRow(
                            entry = entry,
                            selected = entry.path in pane.selectedPaths,
                            highlighted = entry.path in highlightedPaths,
                            isDual = isDual,
                            theme = theme,
                            onClick = { onEntryClick(entry) },
                            onLongClick = { onEntryLongClick(entry) },
                            onToggleSelect = { onToggleSelect(entry.path) },
                        )
                        HorizontalDivider(Modifier.padding(start = 44.dp), thickness = 0.5.dp, color = theme.borderColor)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun MtFileEntryRow(
    entry: FileEntry,
    selected: Boolean,
    highlighted: Boolean,
    isDual: Boolean,
    theme: FileManagerTheme,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onToggleSelect: () -> Unit,
) {
    val category = remember(entry.name, entry.isDirectory, entry.isSymlink) {
        FileSystemEngine.classifyFile(entry)
    }
    val rowBg = if (selected) theme.accentColor.copy(alpha = 0.20f) else Color.Transparent
    val nameColor = when {
        highlighted -> Color(0xFF34C759)
        selected -> theme.accentColor
        else -> theme.onSurface
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .background(rowBg)
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .padding(horizontal = if (isDual) 6.dp else 10.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(if (isDual) 7.dp else 10.dp),
    ) {
        Box(
            modifier = Modifier
                .size(if (isDual) 32.dp else 36.dp)
                .clickable(onClick = onToggleSelect),
            contentAlignment = Alignment.Center,
        ) {
            when {
                selected -> Box(
                    modifier = Modifier
                        .size(22.dp)
                        .clip(CircleShape)
                        .background(theme.accentColor),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Rounded.Check, null, tint = Color.White, modifier = Modifier.size(14.dp))
                }

                category == FileCategory.IMAGE && !entry.isArchiveEntry && !entry.path.startsWith("/data") -> {
                    AsyncImage(
                        model = File(entry.path),
                        contentDescription = entry.name,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(RoundedCornerShape(5.dp)),
                    )
                }

                category == FileCategory.APK && !entry.isArchiveEntry -> {
                    val context = LocalContext.current
                    val apkIcon by produceState<ImageBitmap?>(initialValue = null, key1 = entry.path) {
                        value = withContext(Dispatchers.IO) {
                            ApkIconCache.getApkFileIcon(context, entry.path)
                        }
                    }
                    if (apkIcon != null) {
                        Image(
                            bitmap = apkIcon!!,
                            contentDescription = entry.name,
                            modifier = Modifier
                                .fillMaxSize()
                                .clip(RoundedCornerShape(5.dp)),
                        )
                    } else {
                        Icon(Icons.Rounded.Android, null, tint = Color(0xFF3FB950), modifier = Modifier.size(if (isDual) 29.dp else 32.dp))
                    }
                }

                else -> {
                    val (icon, tint) = when (category) {
                        FileCategory.DIRECTORY -> Icons.Rounded.Folder to Color(0xFFF5A623)
                        FileCategory.SYMLINK -> Icons.Rounded.Link to Color(0xFF2CE6FF)
                        FileCategory.APK -> Icons.Rounded.Android to Color(0xFF3FB950)
                        FileCategory.ARCHIVE -> Icons.Rounded.Extension to Color(0xFFFF9800)
                        FileCategory.IMAGE -> Icons.Rounded.Image to Color(0xFFEC407A)
                        FileCategory.SCRIPT -> Icons.Rounded.PlayArrow to Color(0xFF3FB950)
                        FileCategory.CODE -> Icons.Rounded.Code to Color(0xFF42A5F5)
                        FileCategory.TEXT -> Icons.Rounded.Description to Color(0xFF90A4AE)
                        FileCategory.AUDIO_VIDEO -> Icons.Rounded.PlayArrow to Color(0xFFAB47BC)
                        FileCategory.BINARY -> Icons.Rounded.Article to theme.onSurfaceVariant
                    }
                    Icon(icon, null, tint = tint, modifier = Modifier.size(if (isDual) 29.dp else 32.dp))
                }
            }
        }

        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.5.dp)) {
            Text(
                text = entry.name,
                color = nameColor,
                fontSize = if (isDual) 13.sp else 14.sp,
                fontWeight = if (highlighted) FontWeight.Medium else FontWeight.Normal,
                lineHeight = if (isDual) 15.sp else 17.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            val details = remember(entry) {
                listOfNotNull(
                    entry.permissions.takeIf { it.isNotBlank() && !entry.isArchiveEntry },
                    entry.lastModified.takeIf { it > 0 }?.let { FileSystemEngine.formatShortTimestamp(it) },
                ).joinToString("  ")
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    details, modifier = Modifier.weight(1f), color = theme.onSurfaceVariant,
                    fontSize = 10.sp, lineHeight = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
                if (!entry.isDirectory) {
                    Text(
                        FileSystemEngine.formatShortSize(entry.size), modifier = Modifier.padding(start = 3.dp),
                        color = theme.onSurfaceVariant, fontSize = 10.sp, lineHeight = 13.sp, maxLines = 1,
                    )
                }
            }
        }
    }
}

@Composable
private fun MiniActionPill(
    label: String,
    color: Color,
    onClick: () -> Unit,
) {
    Text(
        text = label,
        color = color,
        fontSize = 10.sp,
        fontWeight = FontWeight.SemiBold,
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(color.copy(alpha = 0.14f))
            .clickable(onClick = onClick)
            .padding(horizontal = 6.dp, vertical = 2.dp),
    )
}
