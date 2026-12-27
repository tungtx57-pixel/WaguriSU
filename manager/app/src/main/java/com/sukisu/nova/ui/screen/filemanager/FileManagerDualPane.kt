package com.sukisu.nova.ui.screen.filemanager

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.material.icons.Icons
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
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Sort
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Swipe
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.ViewCarousel
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sukisu.nova.R
import com.sukisu.nova.ui.component.rememberControlledTextFieldState

@Composable
internal fun FileManagerDualPaneContent(
    state: FileManagerUiState,
    theme: FileManagerTheme,
    visibleEntriesFor: (PaneState) -> List<FileEntry>,
    onSelectPane: (PaneSide) -> Unit,
    onToggleRoot: (Boolean) -> Unit,
    onToggleDualPane: () -> Unit,
    onSwapPanes: () -> Unit,
    onSyncOpposite: () -> Unit,
    onRemount: (Boolean) -> Unit,
    onOpenBookmarks: () -> Unit,
    onOpenSearch: () -> Unit,
    onOpenAppExtractor: () -> Unit,
    onOpenTerminalHere: () -> Unit,
    onNavigateUp: (PaneSide) -> Unit,
    onExitArchive: (PaneSide) -> Unit,
    onExtractArchiveAll: (ArchiveSession) -> Unit,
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
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        // Quick MT-style toolbar strip
        FileManagerControlBar(
            state = state,
            theme = theme,
            onToggleRoot = onToggleRoot,
            onToggleDualPane = onToggleDualPane,
            onSwapPanes = onSwapPanes,
            onSyncOpposite = onSyncOpposite,
            onRemount = onRemount,
            onOpenBookmarks = onOpenBookmarks,
            onOpenSearch = onOpenSearch,
            onOpenAppExtractor = onOpenAppExtractor,
            onOpenTerminalHere = onOpenTerminalHere,
        )

        // Busy indicator strip
        if (state.isBusy) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(theme.accentColor.copy(alpha = 0.14f))
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                CircularProgressIndicator(
                    modifier = Modifier.size(14.dp),
                    strokeWidth = 2.dp,
                    color = theme.accentColor,
                )
                Text(
                    text = state.busyLabel.ifBlank { stringResource(R.string.fm_calculating) },
                    color = theme.onSurface,
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        // Main Pane(s) Area
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .clip(RoundedCornerShape(theme.cornerRadius))
                .background(theme.cardColor)
                .border(0.75.dp, theme.borderColor, RoundedCornerShape(theme.cornerRadius)),
        ) {
            if (state.isDualPane) {
                Row(modifier = Modifier.fillMaxSize()) {
                    FilePaneView(
                        pane = state.leftPane,
                        entries = visibleEntriesFor(state.leftPane),
                        isActive = state.activePane == PaneSide.LEFT,
                        isDual = true,
                        theme = theme,
                        onFocus = { onSelectPane(PaneSide.LEFT) },
                        onNavigateUp = { onNavigateUp(PaneSide.LEFT) },
                        onExitArchive = { onExitArchive(PaneSide.LEFT) },
                        onExtractArchiveAll = onExtractArchiveAll,
                        onFlashArchiveModule = onFlashArchiveModule,
                        onFilterChange = { onFilterChange(PaneSide.LEFT, it) },
                        onEntryClick = { onEntryClick(PaneSide.LEFT, it) },
                        onEntryLongClick = { onEntryLongClick(PaneSide.LEFT, it) },
                        onToggleSelect = { onToggleSelect(PaneSide.LEFT, it) },
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                    )
                    Box(
                        modifier = Modifier
                            .width(1.dp)
                            .fillMaxHeight()
                            .background(theme.borderColor),
                    )
                    FilePaneView(
                        pane = state.rightPane,
                        entries = visibleEntriesFor(state.rightPane),
                        isActive = state.activePane == PaneSide.RIGHT,
                        isDual = true,
                        theme = theme,
                        onFocus = { onSelectPane(PaneSide.RIGHT) },
                        onNavigateUp = { onNavigateUp(PaneSide.RIGHT) },
                        onExitArchive = { onExitArchive(PaneSide.RIGHT) },
                        onExtractArchiveAll = onExtractArchiveAll,
                        onFlashArchiveModule = onFlashArchiveModule,
                        onFilterChange = { onFilterChange(PaneSide.RIGHT, it) },
                        onEntryClick = { onEntryClick(PaneSide.RIGHT, it) },
                        onEntryLongClick = { onEntryLongClick(PaneSide.RIGHT, it) },
                        onToggleSelect = { onToggleSelect(PaneSide.RIGHT, it) },
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                    )
                }
            } else {
                val active = state.activePaneState
                FilePaneView(
                    pane = active,
                    entries = visibleEntriesFor(active),
                    isActive = true,
                    isDual = false,
                    theme = theme,
                    onFocus = { },
                    onNavigateUp = { onNavigateUp(active.side) },
                    onExitArchive = { onExitArchive(active.side) },
                    onExtractArchiveAll = onExtractArchiveAll,
                    onFlashArchiveModule = onFlashArchiveModule,
                    onFilterChange = { onFilterChange(active.side, it) },
                    onEntryClick = { onEntryClick(active.side, it) },
                    onEntryLongClick = { onEntryLongClick(active.side, it) },
                    onToggleSelect = { onToggleSelect(active.side, it) },
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }

        // Bottom MT-style context action bar
        FileManagerBottomActionBar(
            state = state,
            theme = theme,
            onNewItemDialog = onNewItemDialog,
            onSelectAll = onSelectAll,
            onInvertSelection = onInvertSelection,
            onClearSelection = onClearSelection,
            onCopyToOther = onCopyToOther,
            onMoveToOther = onMoveToOther,
            onDeleteSelected = onDeleteSelected,
            onRenameOrBatch = onRenameOrBatch,
            onPermissionsSelected = onPermissionsSelected,
            onCompressSelected = onCompressSelected,
            onCompareSelected = onCompareSelected,
            onPropertiesSelected = onPropertiesSelected,
            onSortDialog = onSortDialog,
            onToggleHidden = onToggleHidden,
            onOpenTerminalHere = onOpenTerminalHere,
        )
    }
}

@Composable
private fun FileManagerControlBar(
    state: FileManagerUiState,
    theme: FileManagerTheme,
    onToggleRoot: (Boolean) -> Unit,
    onToggleDualPane: () -> Unit,
    onSwapPanes: () -> Unit,
    onSyncOpposite: () -> Unit,
    onRemount: (Boolean) -> Unit,
    onOpenBookmarks: () -> Unit,
    onOpenSearch: () -> Unit,
    onOpenAppExtractor: () -> Unit,
    onOpenTerminalHere: () -> Unit,
) {
    val activeHidden = !state.activePaneState.showHidden
    val modeColor = if (state.isRootEnabled) theme.rootColor else theme.accentColor
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // Root toggle chip
        ToolChip(
            icon = Icons.Rounded.AdminPanelSettings,
            label = stringResource(if (state.isRootEnabled) R.string.fm_root_mode else R.string.fm_user_mode),
            bg = modeColor.copy(alpha = 0.16f),
            border = modeColor.copy(alpha = 0.45f),
            tint = modeColor,
            onClick = { onToggleRoot(!state.isRootEnabled) },
        )
        ToolChip(
            icon = Icons.Rounded.ViewCarousel,
            label = stringResource(if (state.isDualPane) R.string.fm_dual_pane else R.string.fm_single_pane),
            bg = theme.cardColor,
            border = theme.borderColor,
            tint = theme.onSurface,
            onClick = onToggleDualPane,
        )
        if (state.isDualPane) {
            ToolChip(
                icon = Icons.Rounded.Swipe,
                label = stringResource(R.string.fm_swap_panes),
                bg = theme.cardColor,
                border = theme.borderColor,
                tint = theme.onSurface,
                onClick = onSwapPanes,
            )
            ToolChip(
                icon = Icons.Rounded.OpenInNew,
                label = stringResource(R.string.fm_sync_pane),
                bg = theme.cardColor,
                border = theme.borderColor,
                tint = theme.onSurface,
                onClick = onSyncOpposite,
            )
        }
        ToolChip(
            icon = Icons.Rounded.Star,
            label = stringResource(R.string.fm_bookmarks),
            bg = theme.cardColor,
            border = theme.borderColor,
            tint = theme.onSurface,
            onClick = onOpenBookmarks,
        )
        ToolChip(
            icon = Icons.Rounded.Search,
            label = stringResource(R.string.fm_search_title),
            bg = theme.cardColor,
            border = theme.borderColor,
            tint = theme.onSurface,
            onClick = onOpenSearch,
        )
        ToolChip(
            icon = Icons.Rounded.Apps,
            label = stringResource(R.string.fm_extract_apps),
            bg = theme.cardColor,
            border = theme.borderColor,
            tint = theme.onSurface,
            onClick = onOpenAppExtractor,
        )
        if (state.isRootEnabled) {
            ToolChip(
                icon = Icons.Rounded.LockOpen,
                label = stringResource(R.string.fm_remount_rw),
                bg = theme.cardColor,
                border = theme.borderColor,
                tint = theme.rootColor,
                onClick = { onRemount(true) },
            )
            ToolChip(
                icon = Icons.Rounded.Lock,
                label = stringResource(R.string.fm_remount_ro),
                bg = theme.cardColor,
                border = theme.borderColor,
                tint = theme.onSurfaceVariant,
                onClick = { onRemount(false) },
            )
        }
        ToolChip(
            icon = Icons.Rounded.Terminal,
            label = stringResource(R.string.fm_open_in_terminal),
            bg = theme.cardColor,
            border = theme.borderColor,
            tint = theme.accentColor,
            onClick = onOpenTerminalHere,
        )
        if (activeHidden) {
            // marker only
        }
    }
}

@Composable
private fun ToolChip(
    icon: ImageVector,
    label: String,
    bg: Color,
    border: Color,
    tint: Color,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(10.dp)
    Row(
        modifier = Modifier
            .heightIn(min = 32.dp)
            .clip(shape)
            .background(bg)
            .border(0.6.dp, border, shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 9.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Icon(icon, contentDescription = label, tint = tint, modifier = Modifier.size(15.dp))
        Text(
            text = label,
            color = tint,
            fontSize = 11.5.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            softWrap = false,
        )
    }
}

@Composable
private fun FilePaneView(
    pane: PaneState,
    entries: List<FileEntry>,
    isActive: Boolean,
    isDual: Boolean,
    theme: FileManagerTheme,
    onFocus: () -> Unit,
    onNavigateUp: () -> Unit,
    onExitArchive: () -> Unit,
    onExtractArchiveAll: (ArchiveSession) -> Unit,
    onFlashArchiveModule: (ArchiveSession) -> Unit,
    onFilterChange: (String) -> Unit,
    onEntryClick: (FileEntry) -> Unit,
    onEntryLongClick: (FileEntry) -> Unit,
    onToggleSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    var showFilter by remember(pane.side) { mutableStateOf(false) }
    val archive = pane.archive
    val activeIndicatorColor = if (isActive) theme.accentColor else Color.Transparent

    Column(
        modifier = modifier
            .clickable(interactionSource = null, indication = null, onClick = onFocus),
    ) {
        // Active pane top accent strip
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(2.5.dp)
                .background(activeIndicatorColor),
        )

        // Pane path header
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(if (isActive) theme.cardHighColor.copy(alpha = 0.72f) else Color.Transparent)
                .clickable(onClick = onFocus)
                .padding(horizontal = 8.dp, vertical = 5.dp),
            verticalArrangement = Arrangement.spacedBy(1.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                val displayPath = if (archive != null) {
                    val base = archive.archivePath.substringAfterLast('/')
                    if (archive.innerDir.isEmpty()) "[$base]" else "[$base]/${archive.innerDir}"
                } else {
                    pane.currentPath
                }
                Text(
                    text = displayPath,
                    color = if (isActive) theme.onSurface else theme.onSurfaceVariant,
                    fontSize = if (isDual) 10.5.sp else 12.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = if (isActive) FontWeight.SemiBold else FontWeight.Normal,
                    maxLines = 1,
                    overflow = TextOverflow.StartEllipsis,
                    modifier = Modifier.weight(1f),
                )
                Icon(
                    imageVector = if (showFilter) Icons.Rounded.Close else Icons.Rounded.Search,
                    contentDescription = stringResource(R.string.fm_filter_hint),
                    tint = theme.onSurfaceVariant,
                    modifier = Modifier
                        .size(16.dp)
                        .clickable {
                            if (showFilter) {
                                onFilterChange("")
                                showFilter = false
                            } else {
                                onFocus()
                                showFilter = true
                            }
                        },
                )
            }
            val folderCount = remember(entries) { entries.count { it.isDirectory } }
            val fileCount = entries.size - folderCount
            Text(
                text = if (isDual) {
                    "D:$folderCount · F:$fileCount"
                } else {
                    stringResource(R.string.fm_pane_counts, folderCount, fileCount)
                },
                color = theme.onSurfaceVariant.copy(alpha = 0.8f),
                fontSize = if (isDual) 8.5.sp else 10.sp,
                fontFamily = FontFamily.Monospace,
                maxLines = 1,
            )
        }

        // Inline filter box
        if (showFilter) {
            val filterState = rememberControlledTextFieldState(pane.filterQuery, onFilterChange)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(theme.cardHighColor)
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                BasicTextField(
                    state = filterState,
                    lineLimits = TextFieldLineLimits.SingleLine,
                    textStyle = TextStyle(color = theme.onSurface, fontSize = 11.5.sp, fontFamily = FontFamily.Monospace),
                    cursorBrush = SolidColor(theme.accentColor),
                    modifier = Modifier.weight(1f),
                    decorator = { inner ->
                        Box(contentAlignment = Alignment.CenterStart) {
                            if (pane.filterQuery.isEmpty()) {
                                Text(
                                    text = stringResource(R.string.fm_filter_hint),
                                    color = theme.onSurfaceVariant,
                                    fontSize = 11.sp,
                                )
                            }
                            inner()
                        }
                    },
                )
                if (pane.filterQuery.isNotEmpty()) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = null,
                        tint = theme.onSurfaceVariant,
                        modifier = Modifier
                            .size(14.dp)
                            .clickable {
                                filterState.clearText()
                                onFilterChange("")
                            },
                    )
                }
            }
        }

        // Archive mode banner
        if (archive != null) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(theme.accentColor.copy(alpha = 0.14f))
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 6.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.fm_archive_mode),
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    color = theme.accentColor,
                )
                MiniActionPill(stringResource(R.string.fm_extract_to_other), theme.accentColor) {
                    onExtractArchiveAll(archive)
                }
                if (archive.isKsuModule) {
                    MiniActionPill(stringResource(R.string.fm_flash_module), theme.rootColor) {
                        onFlashArchiveModule(archive)
                    }
                }
                MiniActionPill(stringResource(R.string.fm_exit_archive), theme.onSurfaceVariant) {
                    onExitArchive()
                }
            }
        }

        // Divider under header
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(0.5.dp)
                .background(theme.borderColor),
        )

        // Selection badge inside pane
        if (pane.selectedPaths.isNotEmpty()) {
            Text(
                text = stringResource(R.string.fm_selected_count, pane.selectedPaths.size),
                color = theme.accentColor,
                fontSize = 10.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier
                    .fillMaxWidth()
                    .background(theme.accentColor.copy(alpha = 0.08f))
                    .padding(horizontal = 8.dp, vertical = 3.dp),
            )
        }

        when {
            pane.isLoading -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(22.dp),
                        strokeWidth = 2.dp,
                        color = theme.accentColor,
                    )
                }
            }

            pane.error != null -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(12.dp),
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
            }

            else -> {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(vertical = 2.dp),
                ) {
                    if (pane.currentPath != "/" || archive != null) {
                        item(key = "__parent__") {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        onFocus()
                                        onNavigateUp()
                                    }
                                    .padding(horizontal = 8.dp, vertical = if (isDual) 7.dp else 9.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.FolderOpen,
                                    contentDescription = stringResource(R.string.fm_parent_dir),
                                    tint = Color(0xFFE3B341),
                                    modifier = Modifier.size(if (isDual) 18.dp else 22.dp),
                                )
                                Text(
                                    text = "..",
                                    color = theme.onSurface,
                                    fontSize = if (isDual) 12.sp else 13.5.sp,
                                    fontWeight = FontWeight.Medium,
                                    fontFamily = FontFamily.Monospace,
                                )
                            }
                        }
                    }

                    if (entries.isEmpty()) {
                        item(key = "__empty__") {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 28.dp, horizontal = 8.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = stringResource(R.string.fm_empty_dir),
                                    color = theme.onSurfaceVariant,
                                    fontSize = 11.5.sp,
                                )
                            }
                        }
                    } else {
                        items(items = entries, key = { it.path }) { entry ->
                            FileEntryRow(
                                entry = entry,
                                selected = entry.path in pane.selectedPaths,
                                isDual = isDual,
                                theme = theme,
                                onClick = { onEntryClick(entry) },
                                onLongClick = { onEntryLongClick(entry) },
                                onIconClick = { onToggleSelect(entry.path) },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MiniActionPill(
    label: String,
    tint: Color,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(tint.copy(alpha = 0.16f))
            .clickable(onClick = onClick)
            .padding(horizontal = 6.dp, vertical = 2.dp),
    ) {
        Text(
            text = label,
            fontSize = 9.5.sp,
            fontWeight = FontWeight.SemiBold,
            color = tint,
            maxLines = 1,
            softWrap = false,
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun FileEntryRow(
    entry: FileEntry,
    selected: Boolean,
    isDual: Boolean,
    theme: FileManagerTheme,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onIconClick: () -> Unit,
) {
    val category = remember(entry.name, entry.isDirectory, entry.isSymlink) {
        FileSystemEngine.classifyFile(entry)
    }
    val (icon, tint) = when (category) {
        FileCategory.DIRECTORY -> Icons.Rounded.Folder to Color(0xFFE3B341)
        FileCategory.SYMLINK -> Icons.Rounded.Link to Color(0xFF39C5CF)
        FileCategory.APK -> Icons.Rounded.Android to Color(0xFF3FB950)
        FileCategory.ARCHIVE -> Icons.Rounded.Extension to Color(0xFFBC8CFF)
        FileCategory.IMAGE -> Icons.Rounded.Image to Color(0xFF58A6FF)
        FileCategory.SCRIPT -> Icons.Rounded.Terminal to Color(0xFF4C9AFF)
        FileCategory.CODE -> Icons.Rounded.Code to Color(0xFFFFA657)
        FileCategory.TEXT -> Icons.Rounded.Article to theme.accentColor
        FileCategory.AUDIO_VIDEO -> Icons.Rounded.PlayArrow to Color(0xFFFF7B72)
        FileCategory.BINARY -> Icons.Rounded.Description to theme.onSurfaceVariant
    }

    val rowBg = if (selected) theme.accentColor.copy(alpha = 0.18f) else Color.Transparent

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(rowBg)
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick,
            )
            .padding(horizontal = if (isDual) 6.dp else 12.dp, vertical = if (isDual) 6.dp else 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(if (isDual) 6.dp else 10.dp),
    ) {
        Box(
            modifier = Modifier
                .size(if (isDual) 24.dp else 30.dp)
                .clip(if (selected) CircleShape else RoundedCornerShape(7.dp))
                .background(if (selected) theme.accentColor else tint.copy(alpha = 0.14f))
                .clickable(onClick = onIconClick),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = if (selected) Icons.Rounded.Check else icon,
                contentDescription = null,
                tint = if (selected) Color.White else tint,
                modifier = Modifier.size(if (isDual) 15.dp else 18.dp),
            )
        }

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = if (entry.isSymlink && entry.symlinkTarget != null) {
                    "${entry.name} → ${entry.symlinkTarget}"
                } else {
                    entry.name
                },
                color = theme.onSurface,
                fontSize = if (isDual) 11.5.sp else 13.5.sp,
                fontWeight = if (entry.isDirectory) FontWeight.Medium else FontWeight.Normal,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            val meta = buildString {
                if (!entry.isDirectory) {
                    append(FileSystemEngine.formatFileSize(entry.size))
                } else {
                    append(entry.octalMode)
                }
                if (!isDual) {
                    append(" · ")
                    append(entry.permissions)
                    if (entry.lastModified > 0L) {
                        append(" · ")
                        append(FileSystemEngine.formatTimestamp(entry.lastModified))
                    }
                } else if (!entry.isDirectory) {
                    append(" · ")
                    append(entry.octalMode)
                }
            }
            Text(
                text = meta,
                color = theme.onSurfaceVariant,
                fontSize = if (isDual) 9.sp else 10.5.sp,
                fontFamily = FontFamily.Monospace,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun FileManagerBottomActionBar(
    state: FileManagerUiState,
    theme: FileManagerTheme,
    onNewItemDialog: (NewItemKind) -> Unit,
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
    onSortDialog: () -> Unit,
    onToggleHidden: () -> Unit,
    onOpenTerminalHere: () -> Unit,
) {
    val active = state.activePaneState
    val hasSelection = active.selectedPaths.isNotEmpty()
    val inArchive = active.archive != null
    var showNewMenu by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(theme.cardColor)
            .border(0.75.dp, theme.borderColor, RoundedCornerShape(14.dp))
            .padding(horizontal = 6.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        if (showNewMenu) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                ToolChip(Icons.Rounded.Folder, stringResource(R.string.fm_new_folder), theme.cardHighColor, theme.borderColor, theme.onSurface) {
                    showNewMenu = false
                    onNewItemDialog(NewItemKind.FOLDER)
                }
                ToolChip(Icons.Rounded.Description, stringResource(R.string.fm_new_file), theme.cardHighColor, theme.borderColor, theme.onSurface) {
                    showNewMenu = false
                    onNewItemDialog(NewItemKind.FILE)
                }
                ToolChip(Icons.Rounded.Link, stringResource(R.string.fm_new_symlink), theme.cardHighColor, theme.borderColor, theme.onSurface) {
                    showNewMenu = false
                    onNewItemDialog(NewItemKind.SYMLINK)
                }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (hasSelection) {
                BottomActionButton(
                    icon = if (inArchive) Icons.Rounded.Restore else Icons.Rounded.ContentCopy,
                    label = stringResource(if (inArchive) R.string.fm_extract_to_other else R.string.fm_copy_to_other),
                    tint = theme.accentColor,
                    onClick = onCopyToOther,
                )
                if (!inArchive) {
                    BottomActionButton(Icons.Rounded.DriveFileMove, stringResource(R.string.fm_move_to_other), theme.onSurface, onMoveToOther)
                }
                BottomActionButton(Icons.Rounded.DeleteOutline, stringResource(R.string.fm_delete), theme.errorColor, onDeleteSelected)
                if (!inArchive) {
                    BottomActionButton(
                        Icons.Rounded.Edit,
                        stringResource(if (active.selectedPaths.size > 1) R.string.fm_batch_rename else R.string.fm_rename),
                        theme.onSurface,
                        onRenameOrBatch,
                    )
                    BottomActionButton(Icons.Rounded.Tune, stringResource(R.string.fm_permissions), theme.onSurface, onPermissionsSelected)
                    BottomActionButton(Icons.Rounded.Backup, stringResource(R.string.fm_compress), theme.onSurface, onCompressSelected)
                    BottomActionButton(Icons.Rounded.Code, stringResource(R.string.fm_compare), theme.onSurface, onCompareSelected)
                    if (active.selectedPaths.size == 1) {
                        BottomActionButton(Icons.Rounded.Info, stringResource(R.string.fm_properties), theme.onSurface, onPropertiesSelected)
                    }
                }
                BottomActionButton(Icons.Rounded.Close, stringResource(R.string.fm_clear_selection), theme.onSurfaceVariant, onClearSelection)
            } else {
                if (!inArchive) {
                    BottomActionButton(Icons.Rounded.Add, stringResource(R.string.fm_new_item), theme.accentColor) {
                        showNewMenu = !showNewMenu
                    }
                }
                BottomActionButton(Icons.Rounded.Check, stringResource(R.string.fm_select_all), theme.onSurface, onSelectAll)
                BottomActionButton(Icons.Rounded.MoreVert, stringResource(R.string.fm_invert_selection), theme.onSurface, onInvertSelection)
                BottomActionButton(Icons.Rounded.Sort, stringResource(R.string.fm_sort), theme.onSurface, onSortDialog)
                BottomActionButton(
                    icon = if (active.showHidden) Icons.Rounded.Visibility else Icons.Rounded.VisibilityOff,
                    label = stringResource(R.string.fm_show_hidden),
                    tint = if (active.showHidden) theme.accentColor else theme.onSurfaceVariant,
                    onClick = onToggleHidden,
                )
                BottomActionButton(Icons.Rounded.Terminal, stringResource(R.string.fm_open_in_terminal), theme.rootColor, onOpenTerminalHere)
            }
        }
    }
}

@Composable
private fun BottomActionButton(
    icon: ImageVector,
    label: String,
    tint: Color,
    onClick: () -> Unit,
) {
    Column(
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 5.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Icon(icon, contentDescription = label, tint = tint, modifier = Modifier.size(18.dp))
        Text(
            text = label,
            color = tint,
            fontSize = 10.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            softWrap = false,
        )
    }
}
