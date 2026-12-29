package com.sukisu.nova.ui.screen.filemanager

import android.content.ClipboardManager
import android.content.Context
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.transformable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.window.Dialog
import androidx.compose.material3.Surface
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.captionBar
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Android
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DriveFileMove
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Extension
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.InstallMobile
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Tag
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.sukisu.nova.R
import com.sukisu.nova.ui.component.rememberControlledTextFieldState
import com.sukisu.nova.ui.viewmodel.FileManagerViewModel
import java.io.File
import java.util.Locale

@Composable
internal fun FileManagerDiffOverlay(
    diff: DiffViewerState,
    theme: FileManagerTheme,
    topPadding: Dp,
    onClose: () -> Unit,
) {
    val bottomInsets = WindowInsets.ime.union(WindowInsets.navigationBars).union(WindowInsets.captionBar)
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF0E1116))
            .padding(top = topPadding)
            .windowInsetsPadding(bottomInsets),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color(0xFF161B22))
                .padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                contentDescription = null,
                tint = Color(0xFFE6EDF3),
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(onClick = onClose)
                    .padding(6.dp),
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "${diff.leftTitle} ↔ ${diff.rightTitle}",
                    color = Color(0xFFE6EDF3),
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = stringResource(R.string.fm_diff_stats, diff.addedCount, diff.removedCount),
                    color = Color(0xFF79C0FF),
                    fontSize = 11.sp,
                    fontFamily = FontFamily.Monospace,
                )
            }
        }

        if (diff.addedCount == 0 && diff.removedCount == 0) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(stringResource(R.string.fm_diff_identical), color = Color(0xFF3FB950), fontFamily = FontFamily.Monospace)
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(vertical = 6.dp),
            ) {
                items(diff.lines) { line ->
                    val bg = when (line.kind) {
                        DiffLineKind.ADDED -> Color(0xFF2EA043).copy(alpha = 0.22f)
                        DiffLineKind.REMOVED -> Color(0xFFF85149).copy(alpha = 0.22f)
                        DiffLineKind.EQUAL -> Color.Transparent
                    }
                    val prefix = when (line.kind) {
                        DiffLineKind.ADDED -> "+"
                        DiffLineKind.REMOVED -> "-"
                        DiffLineKind.EQUAL -> " "
                    }
                    val fg = when (line.kind) {
                        DiffLineKind.ADDED -> Color(0xFF7EE787)
                        DiffLineKind.REMOVED -> Color(0xFFFFA198)
                        DiffLineKind.EQUAL -> Color(0xFFD0D7DE)
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(bg)
                            .padding(horizontal = 8.dp, vertical = 1.dp),
                    ) {
                        Text(
                            text = line.leftLineNum?.toString().orEmpty().padStart(4),
                            color = Color(0xFF6E7681),
                            fontSize = 10.5.sp,
                            fontFamily = FontFamily.Monospace,
                            modifier = Modifier.width(34.dp),
                        )
                        Text(
                            text = line.rightLineNum?.toString().orEmpty().padStart(4),
                            color = Color(0xFF6E7681),
                            fontSize = 10.5.sp,
                            fontFamily = FontFamily.Monospace,
                            modifier = Modifier.width(34.dp),
                        )
                        Text(
                            text = "$prefix ${line.text}",
                            color = fg,
                            fontSize = 11.5.sp,
                            fontFamily = FontFamily.Monospace,
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun FileManagerImageOverlay(
    image: ImageViewerState,
    topPadding: Dp,
    onClose: () -> Unit,
) {
    var scale by remember { mutableFloatStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }
    val transformState = rememberTransformableState { zoomChange, panChange, _ ->
        scale = (scale * zoomChange).coerceIn(1f, 6f)
        offset = if (scale > 1f) offset + panChange else Offset.Zero
    }
    val bottomInsets = WindowInsets.navigationBars.union(WindowInsets.captionBar)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .padding(top = topPadding)
            .windowInsetsPadding(bottomInsets),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color(0xFF111111))
                .padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(onClick = onClose)
                    .padding(6.dp),
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(image.title, color = Color.White, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    FileSystemEngine.formatFileSize(image.sizeBytes),
                    color = Color.LightGray,
                    fontSize = 11.sp,
                    fontFamily = FontFamily.Monospace,
                )
            }
        }
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .transformable(state = transformState),
            contentAlignment = Alignment.Center,
        ) {
            AsyncImage(
                model = File(image.displayFilePath),
                contentDescription = image.title,
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        scaleX = scale
                        scaleY = scale
                        translationX = offset.x
                        translationY = offset.y
                    },
            )
        }
    }
}

@Composable
internal fun FileManagerDialogsHost(
    state: FileManagerUiState,
    theme: FileManagerTheme,
    onDismiss: () -> Unit,
    onCopyPath: (String) -> Unit,
    onOpenText: (FileEntry) -> Unit,
    onOpenHex: (FileEntry) -> Unit,
    onOpenArchive: (FileEntry) -> Unit,
    onOpenImage: (FileEntry) -> Unit,
    onOpenVideo: (FileEntry) -> Unit,
    onOpenSystem: (FileEntry) -> Unit,
    onShare: (List<FileEntry>) -> Unit,
    onExtractHere: (FileEntry) -> Unit,
    onFlashModule: (FileEntry) -> Unit,
    onRunInTerminal: (FileEntry) -> Unit,
    onOpenScriptAction: (FileEntry) -> Unit,
    onUpdateScriptPrefs: (ScriptEnvMode?, Boolean?, RcRunMode?, Boolean) -> Unit,
    onExecuteScript: (FileEntry, ScriptEnvMode, Boolean, RcRunMode) -> Unit,
    onOpenCopyConfirm: (List<FileEntry>) -> Unit,
    onOpenMoveConfirm: (List<FileEntry>) -> Unit,
    onConfirmCopyMove: (List<FileEntry>, Boolean) -> Unit,
    onOpenAs: (FileEntry) -> Unit,
    onOpenRename: (List<FileEntry>) -> Unit,
    onConfirmRename: (FileEntry, String) -> Unit,
    onConfirmBatchRename: (List<FileEntry>, String, String, String, String, Boolean) -> Unit,
    onConfirmNewItem: (NewItemKind, String, String) -> Unit,
    onOpenDelete: (List<FileEntry>) -> Unit,
    onConfirmDelete: (List<FileEntry>) -> Unit,
    onOpenPermissions: (List<FileEntry>, Boolean) -> Unit,
    onApplyPermissions: (List<FileEntry>, String, String, String, String, Boolean) -> Unit,
    onOpenProperties: (FileEntry) -> Unit,
    onCalculateHashes: (FileEntry) -> Unit,
    onOpenCompress: (List<FileEntry>) -> Unit,
    onConfirmCompress: (List<FileEntry>, String, CompressFormat) -> Unit,
    onSetSort: (SortMode, Boolean) -> Unit,
    onSearch: (String, String, Boolean) -> Unit,
    onJumpPath: (String) -> Unit,
    onJumpFromAppDetail: (String) -> Unit,
    onAddBookmark: () -> Unit,
    onRemoveBookmark: (String) -> Unit,
    onToggleAppSystem: (Boolean) -> Unit,
    onExtractApp: (InstalledAppEntry) -> Unit,
    onInstallApk: (String) -> Unit,
    onInspectApk: (FileEntry) -> Unit,
    onInspectArchiveBrowse: (String) -> Unit,
) {
    val context = LocalContext.current
    val checkColors = CheckboxDefaults.colors(
        checkedColor = theme.accentColor,
        uncheckedColor = theme.onSurfaceVariant,
        checkmarkColor = if (theme.isDark) Color(0xFF0C0C0E) else Color.White,
    )
    val accentBtnColors = ButtonDefaults.textButtonColors(
        contentColor = theme.accentColor,
        disabledContentColor = theme.accentColor.copy(alpha = 0.4f),
    )

    when (val dlg = state.activeDialog) {
        null -> Unit

        is FileManagerDialog.ScriptAction -> FmScriptActionDialog(
            dlg = dlg,
            theme = theme,
            onDismiss = onDismiss,
            onUpdatePrefs = onUpdateScriptPrefs,
            onEdit = onOpenText,
            onExecute = onExecuteScript,
        )

        is FileManagerDialog.InstalledAppDetail -> FmInstalledAppDetailDialog(
            app = dlg.app,
            theme = theme,
            onDismiss = onDismiss,
            onJumpToPath = onJumpFromAppDetail,
            onExtractApk = onExtractApp,
        )

        is FileManagerDialog.JumpToPath -> {
            var pathInput by remember(dlg.initialPath) { mutableStateOf(dlg.initialPath) }
            FmAlertDialog(
                theme = theme,
                onDismissRequest = onDismiss,
                title = { Text(stringResource(R.string.fm_jump_path_title)) },
                text = { FmTextInput(pathInput, "/", theme, focusAndSelect = true) { pathInput = it } },
                confirmButton = {
                    Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                        FmDialogTextButton(stringResource(R.string.cancel), theme.onSurfaceVariant, onClick = onDismiss)
                        FmDialogTextButton(stringResource(android.R.string.ok), theme.accentColor, enabled = pathInput.isNotBlank()) {
                            onJumpPath(pathInput.trim())
                        }
                    }
                },
                dismissButton = {
                    FmDialogTextButton(stringResource(R.string.fm_paste), theme.accentColor) {
                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                        val clip = cm?.primaryClip?.getItemAt(0)?.coerceToText(context)?.toString().orEmpty()
                        if (clip.isNotBlank()) pathInput = clip.trim()
                    }
                },
            )
        }

        is FileManagerDialog.CopyMoveConfirm -> {
            val titleRes = if (dlg.isMove) R.string.fm_confirm_move_title else R.string.fm_confirm_copy_title
            val msgRes = if (dlg.isMove) R.string.fm_confirm_move_msg else R.string.fm_confirm_copy_msg
            FmAlertDialog(
                theme = theme,
                onDismissRequest = onDismiss,
                title = { Text(stringResource(titleRes)) },
                text = {
                    Text(
                        text = stringResource(msgRes, dlg.entries.size, dlg.destDir.trimEnd('/') + "/"),
                        color = theme.onSurface,
                        fontSize = 16.sp,
                    )
                },
                confirmButton = {
                    FmDialogTextButton(stringResource(android.R.string.ok), theme.accentColor) {
                        onConfirmCopyMove(dlg.entries, dlg.isMove)
                    }
                },
                dismissButton = {
                    FmDialogTextButton(stringResource(R.string.cancel), theme.onSurfaceVariant, onClick = onDismiss)
                },
            )
        }

        is FileManagerDialog.ItemMenu -> {
            val entries = dlg.entries
            val e = entries.first()
            val multiple = entries.size > 1
            val inArchive = state.activePaneState.archive != null
            var tools by remember(dlg) { mutableStateOf(false) }
            var summary by remember(dlg) { mutableStateOf(false) }
            fun directed(label: String): String = if (state.activePane == PaneSide.LEFT) label
                else "← " + label.removeSuffix("→").trimEnd()

            Dialog(onDismissRequest = onDismiss) {
                Surface(shape = RoundedCornerShape(2.dp), color = theme.surfaceColor) {
                    Column(Modifier.verticalScroll(rememberScrollState())) {
                        if (summary || tools || !multiple) {
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    if (multiple) stringResource(R.string.fm_selected_count, entries.size) else e.name,
                                    fontSize = 12.sp, color = theme.onSurface,
                                    modifier = Modifier.weight(1f).padding(horizontal = 12.dp),
                                    maxLines = 2, overflow = TextOverflow.Ellipsis,
                                )
                                Icon(Icons.Rounded.Close, stringResource(R.string.close),
                                    modifier = Modifier.size(40.dp).clickable(onClick = onDismiss).padding(10.dp),
                                    tint = theme.onSurface)
                            }
                            HorizontalDivider(thickness = 0.5.dp, color = theme.borderColor)
                        }
                        when {
                            summary -> Column(Modifier.padding(14.dp)) {
                                PropLine(stringResource(R.string.fm_prop_path), FileSystemEngine.parentOf(e.path), theme, onCopyPath)
                                if (entries.none { it.isDirectory }) {
                                    PropLine(stringResource(R.string.fm_prop_size),
                                        FileSystemEngine.formatFileSize(entries.sumOf { it.size }), theme, onCopyPath)
                                }
                                entries.forEach { file ->
                                    DialogActionRow(Icons.Rounded.Info, file.name, theme.onSurface) { onOpenProperties(file) }
                                }
                            }
                            tools -> {
                                if (entries.none { it.isSymlink }) {
                                    DialogActionRow(Icons.Rounded.Tune, stringResource(R.string.fm_permissions), theme.onSurface) {
                                        onOpenPermissions(entries, false)
                                    }
                                }
                                if (state.isRootEnabled && entries.none { it.isSymlink }) {
                                    DialogActionRow(Icons.Rounded.Tune, stringResource(R.string.fm_prop_owner), theme.onSurface) {
                                        onOpenPermissions(entries, true)
                                    }
                                }
                                DialogActionRow(Icons.Rounded.ContentCopy, stringResource(R.string.fm_copy_path), theme.onSurface) {
                                    onCopyPath(entries.joinToString("\n") { it.path })
                                    onDismiss()
                                }
                                if (!multiple && !e.isDirectory) {
                                    when {
                                        ArchiveEngine.isSupportedArchive(e.name) ->
                                            DialogActionRow(Icons.Rounded.Restore, stringResource(R.string.fm_extract_here), theme.onSurface) { onExtractHere(e) }
                                        FileSystemEngine.isScriptFile(e.name) || e.permissions.contains('x') ->
                                            DialogActionRow(Icons.Rounded.PlayArrow, stringResource(R.string.fm_script_execute), theme.onSurface) { onOpenScriptAction(e) }
                                        else -> DialogActionRow(Icons.Rounded.Terminal, stringResource(R.string.fm_open_in_terminal), theme.onSurface) { onRunInTerminal(e) }
                                    }
                                }
                            }
                            inArchive -> {
                                DialogActionRow(Icons.Rounded.ContentCopy, directed(stringResource(R.string.fm_copy_to_other)), theme.onSurface) {
                                    onOpenCopyConfirm(entries)
                                }
                                DialogActionRow(Icons.Rounded.DeleteOutline, stringResource(R.string.fm_delete), theme.errorColor) {
                                    onOpenDelete(entries)
                                }
                            }
                            else -> {
                                GridActionPair(
                                    Icons.Rounded.ContentCopy, directed(stringResource(R.string.fm_copy_to_other)), theme.onSurface, { onOpenCopyConfirm(entries) },
                                    Icons.Rounded.DriveFileMove, directed(stringResource(R.string.fm_move_to_other)), theme.onSurface,
                                    if (state.oppositePaneState.archive == null) ({ onOpenMoveConfirm(entries) }) else null,
                                )
                                GridActionPair(
                                    Icons.Rounded.DeleteOutline, stringResource(R.string.fm_delete), theme.onSurface, { onOpenDelete(entries) },
                                    Icons.Rounded.Edit, stringResource(R.string.fm_rename), theme.onSurface, { onOpenRename(entries) },
                                )
                                GridActionPair(
                                    Icons.Rounded.Tune, stringResource(R.string.fm_drawer_tools), theme.onSurface, { tools = true },
                                    Icons.Rounded.Backup, stringResource(R.string.fm_compress), theme.onSurface, { onOpenCompress(entries) },
                                )
                                GridActionPair(
                                    Icons.Rounded.Info, stringResource(R.string.fm_properties), theme.onSurface,
                                    { if (multiple) summary = true else onOpenProperties(e) },
                                    Icons.Rounded.Share, stringResource(R.string.fm_share), theme.onSurface,
                                    if (entries.any { it.isDirectory }) null else ({ onShare(entries) }),
                                )
                                GridActionPair(
                                    Icons.Rounded.OpenInNew, stringResource(R.string.fm_open_as), theme.onSurface,
                                    if (multiple || e.isDirectory) null else ({ onOpenAs(e) }),
                                    Icons.Rounded.Star, stringResource(R.string.fm_add_bookmark), theme.onSurface, { onAddBookmark(); onDismiss() },
                                )
                            }
                        }
                    }
                }
            }
        }

        is FileManagerDialog.OpenAs -> {
            val e = dlg.entry
            var tab by remember { mutableIntStateOf(0) } // 0 = Built-in, 1 = System
            FmAlertDialog(
                theme = theme,
                onDismissRequest = onDismiss,
                title = { Text(stringResource(R.string.fm_open_as)) },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(modifier = Modifier.fillMaxWidth()) {
                            listOf(
                                0 to R.string.fm_open_with_builtin,
                                1 to R.string.fm_open_with_system,
                            ).forEach { (idx, labelRes) ->
                                val active = tab == idx
                                Column(
                                    modifier = Modifier.weight(1f).clickable { tab = idx },
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                ) {
                                    Text(
                                        text = stringResource(labelRes),
                                        color = if (active) theme.accentColor else theme.onSurfaceVariant,
                                        fontSize = 13.sp,
                                        fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                                        modifier = Modifier.padding(vertical = 6.dp),
                                    )
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(2.dp)
                                            .background(if (active) theme.accentColor else Color.Transparent),
                                    )
                                }
                            }
                        }
                        if (tab == 0) {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    OpenWithTile(Icons.Rounded.Code, stringResource(R.string.fm_open_text), Color(0xFF42A5F5), theme, Modifier.weight(1f)) { onOpenText(e) }
                                    OpenWithTile(Icons.Rounded.Tag, stringResource(R.string.fm_open_hex), Color(0xFFAB47BC), theme, Modifier.weight(1f)) { onOpenHex(e) }
                                    OpenWithTile(Icons.Rounded.PlayArrow, stringResource(R.string.fm_script_execute), Color(0xFF3FB950), theme, Modifier.weight(1f)) { onOpenScriptAction(e) }
                                }
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    OpenWithTile(Icons.Rounded.Image, stringResource(R.string.fm_open_image), Color(0xFFEC407A), theme, Modifier.weight(1f)) { onOpenImage(e) }
                                    OpenWithTile(Icons.Rounded.PlayCircle, stringResource(R.string.fm_open_video), Color(0xFF7E57C2), theme, Modifier.weight(1f)) { onOpenVideo(e) }
                                    OpenWithTile(Icons.Rounded.Extension, stringResource(R.string.fm_open_archive), Color(0xFFFF9800), theme, Modifier.weight(1f)) { onOpenArchive(e) }
                                }
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    OpenWithTile(Icons.Rounded.Android, stringResource(R.string.fm_apk_info), Color(0xFF66BB6A), theme, Modifier.weight(1f)) { onInspectApk(e) }
                                    if (dlg.isKsuModuleZip) {
                                        OpenWithTile(Icons.Rounded.Extension, stringResource(R.string.fm_flash_module), theme.rootColor, theme, Modifier.weight(1f)) { onFlashModule(e) }
                                    } else {
                                        Spacer(Modifier.weight(1f))
                                    }
                                    Spacer(Modifier.weight(1f))
                                }
                            }
                        } else {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                OpenWithTile(Icons.Rounded.OpenInNew, stringResource(R.string.fm_open_system), theme.accentColor, theme, Modifier.weight(1f)) { onOpenSystem(e) }
                                OpenWithTile(Icons.Rounded.Share, stringResource(R.string.fm_share), Color(0xFF26C6DA), theme, Modifier.weight(1f)) { onShare(listOf(e)) }
                                OpenWithTile(Icons.Rounded.ContentCopy, stringResource(R.string.fm_copy_path), Color(0xFF90A4AE), theme, Modifier.weight(1f)) { onCopyPath(e.path); onDismiss() }
                            }
                        }
                    }
                },
                confirmButton = {
                    FmDialogTextButton(stringResource(R.string.cancel), theme.accentColor, onClick = onDismiss)
                },
            )
        }

        is FileManagerDialog.Rename -> {
            var name by remember(dlg.entry.path) { mutableStateOf(dlg.entry.name) }
            FmAlertDialog(
                theme = theme,
                onDismissRequest = onDismiss,
                title = { Text(stringResource(R.string.fm_rename)) },
                text = { FmTextInput(name, stringResource(R.string.fm_item_name_hint), theme) { name = it } },
                confirmButton = {
                    Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                        FmDialogTextButton(stringResource(R.string.cancel), theme.onSurfaceVariant, onClick = onDismiss)
                        FmDialogTextButton(stringResource(android.R.string.ok), theme.accentColor, enabled = name.isNotBlank()) {
                            onConfirmRename(dlg.entry, name)
                        }
                    }
                },
                dismissButton = {
                    FmDialogTextButton(stringResource(R.string.fm_paste), theme.accentColor) {
                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                        val clip = cm?.primaryClip?.getItemAt(0)?.coerceToText(context)?.toString().orEmpty()
                        if (clip.isNotBlank()) name = clip.trim()
                    }
                },
            )
        }

        is FileManagerDialog.BatchRename -> {
            var prefix by remember { mutableStateOf("") }
            var suffix by remember { mutableStateOf("") }
            var find by remember { mutableStateOf("") }
            var replace by remember { mutableStateOf("") }
            var addNumber by remember { mutableStateOf(true) }
            FmAlertDialog(
                theme = theme,
                onDismissRequest = onDismiss,
                title = { Text(stringResource(R.string.fm_batch_rename)) },
                text = {
                    Column(
                        modifier = Modifier.verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        FmTextInput(prefix, stringResource(R.string.fm_batch_prefix), theme) { prefix = it }
                        FmTextInput(suffix, stringResource(R.string.fm_batch_suffix), theme) { suffix = it }
                        FmTextInput(find, stringResource(R.string.fm_batch_find), theme) { find = it }
                        FmTextInput(replace, stringResource(R.string.fm_batch_replace), theme) { replace = it }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(checked = addNumber, onCheckedChange = { addNumber = it }, colors = checkColors)
                            Text(stringResource(R.string.fm_batch_number), fontSize = 13.sp, color = theme.onSurface)
                        }
                        Text(stringResource(R.string.fm_batch_preview), fontWeight = FontWeight.SemiBold, fontSize = 12.sp, color = theme.onSurface)
                        dlg.entries.take(5).forEachIndexed { i, e ->
                            val next = FileManagerViewModel.computeBatchRename(e.name, i + 1, prefix, suffix, find, replace, addNumber)
                            Text("${e.name} → $next", fontSize = 11.sp, fontFamily = FontFamily.Monospace, color = theme.accentColor)
                        }
                    }
                },
                confirmButton = {
                    FmDialogTextButton(stringResource(android.R.string.ok), theme.accentColor) {
                        onConfirmBatchRename(dlg.entries, prefix, suffix, find, replace, addNumber)
                    }
                },
                dismissButton = {
                    FmDialogTextButton(stringResource(R.string.cancel), theme.accentColor, onClick = onDismiss)
                },
            )
        }

        is FileManagerDialog.NewItem -> {
            var name by remember(dlg.kind) { mutableStateOf("") }
            var target by remember(dlg.kind) { mutableStateOf("") }
            val titleRes = when (dlg.kind) {
                NewItemKind.FOLDER -> R.string.fm_new_folder
                NewItemKind.FILE -> R.string.fm_new_file
                NewItemKind.SYMLINK -> R.string.fm_new_symlink
            }
            FmAlertDialog(
                theme = theme,
                onDismissRequest = onDismiss,
                title = { Text(stringResource(titleRes)) },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        FmTextInput(name, stringResource(R.string.fm_item_name_hint), theme) { name = it }
                        if (dlg.kind == NewItemKind.SYMLINK) {
                            FmTextInput(target, stringResource(R.string.fm_symlink_target_hint), theme) { target = it }
                        }
                    }
                },
                confirmButton = {
                    FmDialogTextButton(
                        label = stringResource(android.R.string.ok),
                        color = theme.accentColor,
                        enabled = name.isNotBlank() && (dlg.kind != NewItemKind.SYMLINK || target.isNotBlank()),
                    ) {
                        onConfirmNewItem(dlg.kind, name, target)
                    }
                },
                dismissButton = {
                    FmDialogTextButton(stringResource(R.string.cancel), theme.accentColor, onClick = onDismiss)
                },
            )
        }

        is FileManagerDialog.DeleteConfirm -> {
            val totalBytes = remember(dlg.entries) { dlg.entries.sumOf { if (it.isDirectory) 0L else it.size } }
            FmAlertDialog(
                theme = theme,
                onDismissRequest = onDismiss,
                title = { Text(stringResource(R.string.fm_confirm_delete_title)) },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(stringResource(R.string.fm_confirm_delete_msg, dlg.entries.size), color = theme.onSurface)
                        if (totalBytes > 0L) {
                            Text(
                                text = stringResource(R.string.fm_delete_total_size, FileSystemEngine.formatFileSize(totalBytes)),
                                fontSize = 12.sp,
                                fontFamily = FontFamily.Monospace,
                                color = theme.onSurfaceVariant,
                            )
                        }
                        Text(
                            text = stringResource(R.string.fm_delete_warning_irreversible),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            color = theme.errorColor,
                        )
                    }
                },
                confirmButton = {
                    FmDialogTextButton(stringResource(R.string.fm_delete), theme.errorColor) {
                        onConfirmDelete(dlg.entries)
                    }
                },
                dismissButton = {
                    FmDialogTextButton(stringResource(R.string.cancel), theme.accentColor, onClick = onDismiss)
                },
            )
        }

        is FileManagerDialog.Permissions -> {
            PermissionEditor(dlg.entries, theme, state.isRootEnabled, dlg.selinuxContext, dlg.ownership, onDismiss, onApplyPermissions)
        }

        is FileManagerDialog.Properties -> {
            val info = dlg.info
            val e = info.entry
            var more by remember(e.path) { mutableStateOf(false) }
            var editingOwner by remember(e.path) { mutableStateOf<Boolean?>(null) }
            val editable = !e.isArchiveEntry && !e.isSymlink
            val hashing = info.md5 != null || info.isCalculatingHashes
            var verifyHash by remember { mutableStateOf("") }
            val normalizedVerify = verifyHash.trim().lowercase(Locale.ROOT)
            val matchedAlgo = when {
                normalizedVerify.isEmpty() -> null
                normalizedVerify == info.md5 -> "MD5"
                normalizedVerify == info.sha1 -> "SHA-1"
                normalizedVerify == info.sha256 -> "SHA-256"
                normalizedVerify == info.crc32 -> "CRC32"
                else -> ""
            }
            FmAlertDialog(
                theme = theme,
                onDismissRequest = onDismiss,
                title = { Text(stringResource(R.string.fm_properties), fontSize = 21.sp) },
                text = {
                    Column(
                        modifier = Modifier.verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        PropertyRow(stringResource(R.string.fm_sort_name), e.name, theme, onCopyPath)
                        PropertyRow(stringResource(R.string.fm_parent), FileSystemEngine.parentOf(e.path).trimEnd('/') + "/", theme, onCopyPath)
                        val type = when {
                            e.isSymlink -> R.string.fm_type_link
                            e.isDirectory -> R.string.fm_type_folder
                            else -> R.string.fm_type_file
                        }
                        PropertyRow(stringResource(R.string.fm_prop_type), stringResource(type), theme, onCopyPath)
                        val size = if (e.isDirectory) info.folderSummary ?: "—" else "${FileSystemEngine.formatShortSize(e.size)} (${e.size})"
                        PropertyRow(stringResource(R.string.fm_prop_size), size, theme, onCopyPath)
                        PropertyRow(stringResource(R.string.fm_prop_modified), FileSystemEngine.formatTimestamp(e.lastModified), theme, onCopyPath)
                        if (!e.isArchiveEntry) {
                            val mode = e.octalMode.removePrefix("0").padStart(3, '0')
                            PropertyRow(stringResource(R.string.fm_prop_perms), "${e.permissions}($mode)", theme, onCopyPath,
                                if (editable) ({ editingOwner = false }) else null)
                            PropertyRow(stringResource(R.string.fm_perm_owner), e.ownerName.ifBlank { e.uid.toString() }, theme, onCopyPath,
                                if (editable && state.isRootEnabled) ({ editingOwner = true }) else null)
                            PropertyRow(stringResource(R.string.fm_perm_group), e.groupName.ifBlank { e.gid.toString() }, theme, onCopyPath)
                        }
                        if (more) {
                            PropLine(stringResource(R.string.fm_prop_path), e.path, theme, onCopyPath)
                            if (!e.isArchiveEntry) PropLine("UID / GID", "${e.uid} / ${e.gid}", theme, onCopyPath)
                            e.symlinkTarget?.let { PropLine(stringResource(R.string.fm_prop_symlink), it, theme, onCopyPath) }
                            if (info.selinuxContext.isNotEmpty()) {
                                PropLine(stringResource(R.string.fm_prop_selinux), info.selinuxContext, theme, onCopyPath)
                            }
                        }
                        if (hashing) {
                            if (info.isCalculatingHashes) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = theme.accentColor)
                                    Text(stringResource(R.string.fm_calculating), fontSize = 12.sp, color = theme.onSurfaceVariant)
                                }
                            } else {
                                PropLine("MD5", info.md5.orEmpty(), theme, onCopyPath)
                                PropLine("SHA-1", info.sha1.orEmpty(), theme, onCopyPath)
                                PropLine("SHA-256", info.sha256.orEmpty(), theme, onCopyPath)
                                PropLine("CRC32", info.crc32.orEmpty(), theme, onCopyPath)
                                FmTextInput(verifyHash, stringResource(R.string.fm_verify_hash_hint), theme) { verifyHash = it }
                                if (matchedAlgo != null) {
                                    Text(
                                        text = if (matchedAlgo.isNotEmpty()) {
                                            stringResource(R.string.fm_hash_match, matchedAlgo)
                                        } else {
                                            stringResource(R.string.fm_hash_mismatch)
                                        },
                                        color = if (matchedAlgo.isNotEmpty()) theme.rootColor else theme.errorColor,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 12.sp,
                                    )
                                }
                            }
                        }
                    }
                },
                confirmButton = {
                    Row {
                        if (!e.isDirectory && !e.isArchiveEntry) {
                            FmDialogTextButton(stringResource(R.string.fm_checksum), theme.accentColor, !info.isCalculatingHashes) {
                                onCalculateHashes(e)
                            }
                        }
                        FmDialogTextButton(stringResource(R.string.close), theme.accentColor, onClick = onDismiss)
                    }
                },
                dismissButton = {
                    FmDialogTextButton(stringResource(R.string.fm_more), theme.accentColor) { more = !more }
                },
            )
            editingOwner?.let { ownership ->
                PermissionEditor(listOf(e), theme, state.isRootEnabled, info.selinuxContext, ownership,
                    { editingOwner = null }, onApplyPermissions)
            }
        }

        is FileManagerDialog.Compress -> {
            var name by remember(dlg.defaultName) { mutableStateOf(dlg.defaultName) }
            var format by remember { mutableStateOf(CompressFormat.ZIP) }
            FmAlertDialog(
                theme = theme,
                onDismissRequest = onDismiss,
                title = { Text(stringResource(R.string.fm_compress)) },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        FmTextInput(name, stringResource(R.string.fm_compress_name_hint), theme) { name = it }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            CompressFormat.entries.forEach { fmt ->
                                SpecialBitChip(fmt.label, format == fmt, theme) { format = fmt }
                            }
                        }
                    }
                },
                confirmButton = {
                    FmDialogTextButton(stringResource(android.R.string.ok), theme.accentColor, enabled = name.isNotBlank()) {
                        onConfirmCompress(dlg.entries, name, format)
                    }
                },
                dismissButton = {
                    FmDialogTextButton(stringResource(R.string.cancel), theme.accentColor, onClick = onDismiss)
                },
            )
        }

        is FileManagerDialog.SortOptions -> {
            val active = state.activePaneState
            FmAlertDialog(
                theme = theme,
                onDismissRequest = onDismiss,
                title = { Text(stringResource(R.string.fm_sort)) },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        val modes = listOf(
                            SortMode.NAME to R.string.fm_sort_name,
                            SortMode.SIZE to R.string.fm_sort_size,
                            SortMode.DATE to R.string.fm_sort_date,
                            SortMode.TYPE to R.string.fm_sort_type,
                        )
                        modes.forEach { (mode, labelRes) ->
                            val selected = active.sortMode == mode
                            DialogActionRow(
                                icon = if (selected) Icons.Rounded.Check else Icons.Rounded.Folder,
                                label = stringResource(labelRes),
                                tint = if (selected) theme.accentColor else theme.onSurface,
                            ) {
                                onSetSort(mode, active.sortAscending)
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 6.dp)) {
                            SpecialBitChip(stringResource(R.string.fm_sort_asc), active.sortAscending, theme) {
                                onSetSort(active.sortMode, true)
                            }
                            SpecialBitChip(stringResource(R.string.fm_sort_desc), !active.sortAscending, theme) {
                                onSetSort(active.sortMode, false)
                            }
                        }
                    }
                },
                confirmButton = {
                    FmDialogTextButton(stringResource(R.string.close), theme.accentColor, onClick = onDismiss)
                },
            )
        }

        is FileManagerDialog.Search -> {
            var nameQuery by remember { mutableStateOf("") }
            var contentQuery by remember { mutableStateOf("") }
            var useRegex by remember { mutableStateOf(false) }
            FmAlertDialog(
                theme = theme,
                onDismissRequest = onDismiss,
                title = { Text(stringResource(R.string.fm_search_title)) },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        FmTextInput(nameQuery, stringResource(R.string.fm_search_name_hint), theme) { nameQuery = it }
                        FmTextInput(contentQuery, stringResource(R.string.fm_search_content_hint), theme) { contentQuery = it }
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            SpecialBitChip(stringResource(R.string.fm_search_regex), useRegex, theme) { useRegex = !useRegex }
                            TextButton(
                                enabled = !dlg.isRunning && (nameQuery.isNotBlank() || contentQuery.isNotBlank()),
                                onClick = { onSearch(nameQuery, contentQuery, useRegex) },
                                colors = accentBtnColors,
                            ) {
                                Text(stringResource(R.string.fm_search_title))
                            }
                        }
                        when {
                            dlg.isRunning -> Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = theme.accentColor)
                                Text(stringResource(R.string.fm_search_running), fontSize = 12.sp, color = theme.onSurfaceVariant)
                            }
                            dlg.hasSearched && dlg.results.isEmpty() -> Text(stringResource(R.string.fm_search_no_results), fontSize = 12.sp, color = theme.onSurfaceVariant)
                            dlg.results.isNotEmpty() -> {
                                Text(stringResource(R.string.fm_search_results_count, dlg.results.size), fontSize = 11.5.sp, color = theme.accentColor)
                                LazyColumn(modifier = Modifier.heightIn(max = 260.dp)) {
                                    items(dlg.results, key = { it.path }) { r ->
                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clickable { onJumpPath(if (r.isDirectory) r.path else r.parentDir) }
                                                .padding(vertical = 6.dp),
                                        ) {
                                            Text(r.name, fontWeight = FontWeight.Medium, fontSize = 12.5.sp, color = theme.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            Text(r.path, fontFamily = FontFamily.Monospace, fontSize = 10.sp, color = theme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            r.matchSnippet?.let {
                                                Text(it, fontFamily = FontFamily.Monospace, fontSize = 10.sp, color = theme.accentColor, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                },
                confirmButton = {
                    FmDialogTextButton(stringResource(R.string.close), theme.accentColor, onClick = onDismiss)
                },
            )
        }

        is FileManagerDialog.Bookmarks -> {
            FmAlertDialog(
                theme = theme,
                onDismissRequest = onDismiss,
                title = { Text(stringResource(R.string.fm_bookmarks)) },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        TextButton(onClick = onAddBookmark, colors = accentBtnColors) {
                            Icon(Icons.Rounded.Star, contentDescription = null, modifier = Modifier.size(16.dp))
                            Text("  ${stringResource(R.string.fm_add_bookmark)}")
                        }
                        LazyColumn(modifier = Modifier.heightIn(max = 320.dp)) {
                            items(state.bookmarks, key = { "${it.isCustom}:${it.path}" }) { bm ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { onJumpPath(bm.path) }
                                        .padding(vertical = 7.dp, horizontal = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Icon(
                                        imageVector = if (bm.isCustom) Icons.Rounded.Star else Icons.Rounded.Folder,
                                        contentDescription = null,
                                        tint = if (bm.isCustom) Color(0xFFE3B341) else theme.accentColor,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(bm.label, fontSize = 13.sp, fontWeight = FontWeight.Medium, color = theme.onSurface)
                                        Text(bm.path, fontSize = 10.5.sp, fontFamily = FontFamily.Monospace, color = theme.onSurfaceVariant)
                                    }
                                    if (bm.isCustom) {
                                        Icon(
                                            imageVector = Icons.Rounded.Close,
                                            contentDescription = null,
                                            tint = theme.onSurfaceVariant,
                                            modifier = Modifier
                                                .size(18.dp)
                                                .clickable { onRemoveBookmark(bm.path) },
                                        )
                                    }
                                }
                            }
                        }
                    }
                },
                confirmButton = {
                    FmDialogTextButton(stringResource(R.string.close), theme.accentColor, onClick = onDismiss)
                },
            )
        }

        is FileManagerDialog.AppExtractor -> {
            var query by remember { mutableStateOf("") }
            val filtered = remember(dlg.apps, query) {
                val q = query.trim()
                if (q.isEmpty()) dlg.apps
                else dlg.apps.filter { it.appName.contains(q, true) || it.packageName.contains(q, true) }
            }
            FmAlertDialog(
                theme = theme,
                onDismissRequest = onDismiss,
                title = { Text(stringResource(R.string.fm_extract_apps)) },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        FmTextInput(query, stringResource(R.string.fm_extract_apps_hint), theme) { query = it }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(checked = dlg.includeSystem, onCheckedChange = onToggleAppSystem, colors = checkColors)
                            Text(stringResource(R.string.fm_show_system_apps), fontSize = 12.5.sp, color = theme.onSurface)
                        }
                        if (dlg.isLoading) {
                            Box(modifier = Modifier.fillMaxWidth().padding(20.dp), contentAlignment = Alignment.Center) {
                                CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.dp, color = theme.accentColor)
                            }
                        } else {
                            LazyColumn(modifier = Modifier.heightIn(max = 300.dp)) {
                                items(filtered, key = { it.packageName }) { app ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        Icon(Icons.Rounded.Android, null, tint = Color(0xFF3FB950), modifier = Modifier.size(20.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(app.appName, fontSize = 12.5.sp, fontWeight = FontWeight.Medium, color = theme.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            Text(
                                                "${app.packageName} · ${FileSystemEngine.formatFileSize(app.apkSize)}",
                                                fontSize = 10.sp,
                                                fontFamily = FontFamily.Monospace,
                                                color = theme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                        TextButton(onClick = { onExtractApp(app) }, colors = accentBtnColors) {
                                            Text(stringResource(R.string.fm_extract_app_btn), fontSize = 11.5.sp)
                                        }
                                    }
                                }
                            }
                        }
                    }
                },
                confirmButton = {
                    FmDialogTextButton(stringResource(R.string.close), theme.accentColor, onClick = onDismiss)
                },
            )
        }

        is FileManagerDialog.ApkInspector -> {
            val info = dlg.info
            FmAlertDialog(
                theme = theme,
                onDismissRequest = onDismiss,
                title = { Text(info?.appName ?: stringResource(R.string.fm_apk_info)) },
                text = {
                    when {
                        dlg.isLoading -> Box(Modifier.fillMaxWidth().padding(20.dp), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator(modifier = Modifier.size(24.dp), strokeWidth = 2.dp, color = theme.accentColor)
                        }
                        dlg.error != null || info == null -> Text(dlg.error ?: "Failed to parse APK", color = theme.errorColor)
                        else -> Column(
                            modifier = Modifier.verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            PropLine(stringResource(R.string.fm_apk_package), info.packageName, theme, onCopyPath)
                            PropLine(stringResource(R.string.fm_apk_version), "${info.versionName} (${info.versionCode})", theme, onCopyPath)
                            PropLine(stringResource(R.string.fm_apk_sdk), "${info.minSdk} / ${info.targetSdk}", theme, onCopyPath)
                            PropLine(stringResource(R.string.fm_prop_size), FileSystemEngine.formatFileSize(info.fileSize), theme, onCopyPath)
                            PropLine(stringResource(R.string.fm_apk_abis), info.abis.joinToString(", ").ifBlank { "universal" }, theme, onCopyPath)
                            PropLine(stringResource(R.string.fm_apk_dex_count), info.dexCount.toString(), theme, onCopyPath)
                            PropLine(
                                stringResource(R.string.fm_apk_components),
                                "A:${info.activityCount} S:${info.serviceCount} R:${info.receiverCount} P:${info.providerCount}",
                                theme,
                                onCopyPath,
                            )
                            PropLine(stringResource(R.string.fm_apk_signature), info.certSubject, theme, onCopyPath)
                            PropLine("SHA-256", info.certSha256, theme, onCopyPath)
                            PropLine("SHA-1", info.certSha1, theme, onCopyPath)
                            PropLine("MD5", info.certMd5, theme, onCopyPath)
                            if (info.permissions.isNotEmpty()) {
                                Text(
                                    stringResource(R.string.fm_apk_permissions, info.permissions.size),
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 11.5.sp,
                                    color = theme.onSurface,
                                    modifier = Modifier.padding(top = 4.dp),
                                )
                                Text(
                                    info.permissions.take(20).joinToString("\n"),
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 9.5.sp,
                                    color = theme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                },
                confirmButton = {
                    if (info != null) {
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            FmDialogTextButton(stringResource(R.string.fm_apk_browse), theme.accentColor) {
                                onInspectArchiveBrowse(info.filePath)
                            }
                            TextButton(
                                enabled = !dlg.isInstalling,
                                onClick = { onInstallApk(info.stagedPath) },
                                colors = accentBtnColors,
                            ) {
                                if (dlg.isInstalling) {
                                    CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp, color = theme.accentColor)
                                } else {
                                    Icon(Icons.Rounded.InstallMobile, null, modifier = Modifier.size(16.dp))
                                    Text(" ${stringResource(R.string.fm_apk_install)}")
                                }
                            }
                        }
                    } else {
                        FmDialogTextButton(stringResource(R.string.close), theme.accentColor, onClick = onDismiss)
                    }
                },
                dismissButton = {
                    if (info != null) {
                        FmDialogTextButton(stringResource(R.string.close), theme.accentColor, onClick = onDismiss)
                    }
                },
            )
        }
    }
}

@Composable
internal fun ProvideFmMaterialTheme(
    theme: FileManagerTheme,
    content: @Composable () -> Unit,
) {
    val onPrimary = if (theme.isDark) Color(0xFF0C0C0E) else Color.White
    val scheme = if (theme.isDark) {
        darkColorScheme(
            primary = theme.accentColor,
            onPrimary = onPrimary,
            secondary = theme.accentColor,
            onSecondary = onPrimary,
            surface = theme.surfaceColor,
            onSurface = theme.onSurface,
            surfaceVariant = theme.cardHighColor,
            onSurfaceVariant = theme.onSurfaceVariant,
            surfaceContainer = theme.dialogColor,
            surfaceContainerLow = theme.cardColor,
            surfaceContainerHigh = theme.dialogColor,
            surfaceContainerHighest = theme.cardHighColor,
            outline = theme.borderColor,
            outlineVariant = theme.borderColor,
            error = theme.errorColor,
        )
    } else {
        lightColorScheme(
            primary = theme.accentColor,
            onPrimary = onPrimary,
            secondary = theme.accentColor,
            onSecondary = onPrimary,
            surface = theme.surfaceColor,
            onSurface = theme.onSurface,
            surfaceVariant = theme.cardHighColor,
            onSurfaceVariant = theme.onSurfaceVariant,
            surfaceContainer = theme.dialogColor,
            surfaceContainerLow = theme.cardColor,
            surfaceContainerHigh = theme.dialogColor,
            surfaceContainerHighest = theme.cardHighColor,
            outline = theme.borderColor,
            outlineVariant = theme.borderColor,
            error = theme.errorColor,
        )
    }
    MaterialTheme(colorScheme = scheme, content = content)
}

@Composable
internal fun FmAlertDialog(
    theme: FileManagerTheme,
    onDismissRequest: () -> Unit,
    title: @Composable (() -> Unit)? = null,
    text: @Composable (() -> Unit)? = null,
    confirmButton: @Composable () -> Unit,
    dismissButton: @Composable (() -> Unit)? = null,
) {
    AlertDialog(
        shape = RoundedCornerShape(2.dp),
        onDismissRequest = onDismissRequest,
        title = title,
        text = text,
        confirmButton = confirmButton,
        dismissButton = dismissButton,
        containerColor = theme.dialogColor,
        titleContentColor = theme.onSurface,
        textContentColor = theme.onSurface,
        iconContentColor = theme.accentColor,
        tonalElevation = 0.dp,
    )
}

@Composable
internal fun FmDialogTextButton(
    label: String,
    color: Color,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    TextButton(
        onClick = onClick,
        enabled = enabled,
        colors = ButtonDefaults.textButtonColors(
            contentColor = color,
            disabledContentColor = color.copy(alpha = 0.4f),
        ),
    ) {
        Text(label.uppercase(), fontSize = 14.sp)
    }
}

@Composable
private fun DialogActionRow(
    icon: ImageVector,
    label: String,
    tint: Color,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(19.dp))
        Text(label, color = tint, fontSize = 13.5.sp, fontWeight = FontWeight.Medium)
    }
}

@Composable
private fun FmTextInput(
    value: String,
    placeholder: String,
    theme: FileManagerTheme,
    focusAndSelect: Boolean = false,
    onValueChange: (String) -> Unit,
) {
    val state = rememberControlledTextFieldState(value, onValueChange)
    val focus = remember { FocusRequester() }
    if (focusAndSelect) {
        LaunchedEffect(state) {
            focus.requestFocus()
            state.edit { selection = TextRange(0, length) }
        }
    }
    Column(Modifier.fillMaxWidth()) {
        BasicTextField(
            state = state,
            lineLimits = TextFieldLineLimits.SingleLine,
            textStyle = androidx.compose.ui.text.TextStyle(
                color = theme.onSurface,
                fontSize = 17.sp,
            ),
            cursorBrush = SolidColor(theme.accentColor),
            modifier = Modifier.fillMaxWidth().focusRequester(focus).padding(vertical = 6.dp),
            decorator = { inner ->
                if (value.isEmpty()) {
                    Text(placeholder, color = theme.onSurfaceVariant, fontSize = 12.sp)
                }
                inner()
            },
        )
        HorizontalDivider(thickness = 1.dp, color = theme.accentColor)
    }
}

@Composable
private fun PropLine(
    label: String,
    value: String,
    theme: FileManagerTheme,
    onCopy: (String) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCopy(value) }
            .padding(vertical = 2.dp),
    ) {
        Text(label, fontSize = 10.5.sp, fontWeight = FontWeight.SemiBold, color = theme.accentColor)
        Text(value, fontSize = 11.5.sp, fontFamily = FontFamily.Monospace, color = theme.onSurface)
    }
}

@Composable
private fun PermissionEditor(
    entries: List<FileEntry>,
    theme: FileManagerTheme,
    root: Boolean,
    context: String,
    ownership: Boolean,
    dismiss: () -> Unit,
    apply: (List<FileEntry>, String, String, String, String, Boolean) -> Unit,
) {
    val first = entries.first()
    var mode by remember(entries) { mutableStateOf((parseMode(first.octalMode) ?: 0).toString(8).padStart(3, '0')) }
    val colors = CheckboxDefaults.colors(
        checkedColor = theme.accentColor,
        uncheckedColor = theme.onSurfaceVariant,
        checkmarkColor = theme.dialogColor,
    )
    val parsed = parseMode(mode)
    val bits = parsed ?: 0
    var recursive by remember(entries) { mutableStateOf(false) }
    val uid = first.uid.toString().takeIf { entries.all { it.uid == first.uid } }.orEmpty()
    val gid = first.gid.toString().takeIf { entries.all { it.gid == first.gid } }.orEmpty()
    var owner by remember(entries) { mutableStateOf(uid) }
    var group by remember(entries) { mutableStateOf(gid) }
    var label by remember(entries) { mutableStateOf<String?>(null) }
    val newOwner = owner.takeIf { it != uid || recursive }.orEmpty()
    val newGroup = group.takeIf { it != gid || recursive }.orEmpty()
    val newLabel = label?.trim()?.takeIf { it != context }.orEmpty()
    val valid = if (!ownership) parsed != null else root &&
        (newOwner.isNotEmpty() || newGroup.isNotEmpty() || newLabel.isNotEmpty()) &&
        listOf(owner, group).all { it.isEmpty() || (it.toIntOrNull() ?: -1) >= 0 } && !newLabel.startsWith("-")

    FmAlertDialog(
        theme = theme,
        onDismissRequest = dismiss,
        title = { Text(stringResource(if (ownership) R.string.fm_prop_owner else R.string.fm_permissions), fontSize = 21.sp) },
        text = {
            Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState())) {
                if (entries.size > 1) {
                    Text(stringResource(R.string.fm_selected_count, entries.size), color = theme.onSurfaceVariant)
                }
                if (ownership) {
                    Text(stringResource(R.string.fm_perm_owner))
                    FmTextInput(owner, "UID", theme) { owner = it }
                    Text(stringResource(R.string.fm_perm_group), modifier = Modifier.padding(top = 10.dp))
                    FmTextInput(group, "GID", theme) { group = it }
                    Text(stringResource(R.string.fm_perm_selinux), modifier = Modifier.padding(top = 10.dp))
                    FmTextInput(label ?: context, "SELinux", theme) { label = it }
                } else {
                    fun toggle(mask: Int) {
                        mode = (bits xor mask).toString(8).padStart(3, '0')
                    }
                    Row(Modifier.fillMaxWidth()) {
                        Spacer(Modifier.weight(1.35f))
                        listOf(R.string.fm_perm_read, R.string.fm_perm_write, R.string.fm_perm_exec).forEach {
                            Text(stringResource(it), modifier = Modifier.weight(1f), textAlign = TextAlign.Center, fontSize = 15.sp)
                        }
                    }
                    listOf(R.string.fm_perm_owner, R.string.fm_perm_group, R.string.fm_perm_others).forEachIndexed { row, title ->
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Text(stringResource(title), modifier = Modifier.weight(1.35f), fontSize = 15.sp)
                            repeat(3) { col ->
                                val mask = 0x100 shr (row * 3 + col)
                                Box(Modifier.weight(1f).height(36.dp), contentAlignment = Alignment.Center) {
                                    Checkbox(checked = bits and mask != 0, colors = colors, onCheckedChange = { toggle(mask) })
                                }
                            }
                        }
                    }
                    Text("---- " + stringResource(R.string.fm_perm_special) + " ----",
                        modifier = Modifier.fillMaxWidth().padding(vertical = 5.dp), textAlign = TextAlign.Center)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        listOf("Set UID", "Set GID", "Sticky").forEachIndexed { index, name ->
                            val mask = 0x800 shr index
                            Row(Modifier.height(38.dp).clickable { toggle(mask) }, verticalAlignment = Alignment.CenterVertically) {
                                Checkbox(checked = bits and mask != 0, colors = colors, onCheckedChange = null)
                                Text(name, fontSize = 13.sp, modifier = Modifier.padding(start = 4.dp))
                            }
                        }
                    }
                    Row(Modifier.fillMaxWidth().padding(top = 6.dp), horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically) {
                        Text((if (parsed == null) "---------" else permissionText(bits)) + " (", fontSize = 17.sp)
                        BasicTextField(
                            value = mode, onValueChange = { if (it.length <= 4 && it.all { c -> c in '0'..'7' }) mode = it },
                            singleLine = true, modifier = Modifier.width(50.dp),
                            cursorBrush = SolidColor(theme.accentColor),
                            textStyle = androidx.compose.ui.text.TextStyle(
                                color = if (valid) theme.onSurface else theme.errorColor, fontSize = 17.sp,
                                textAlign = TextAlign.Center, textDecoration = androidx.compose.ui.text.style.TextDecoration.Underline,
                            ),
                        )
                        Text(")", fontSize = 17.sp)
                    }
                }
                if (root && entries.any { it.isDirectory }) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = recursive, onCheckedChange = { recursive = it })
                        Text(stringResource(R.string.fm_perm_recursive), fontSize = 13.sp)
                    }
                }
            }
        },
        confirmButton = {
            FmDialogTextButton(stringResource(android.R.string.ok), theme.accentColor, enabled = valid) {
                if (ownership) apply(entries, "", newOwner, newGroup, newLabel, recursive)
                else apply(entries, mode.padStart(4, '0'), "", "", "", recursive)
            }
        },
        dismissButton = { FmDialogTextButton(stringResource(R.string.cancel), theme.accentColor, onClick = dismiss) },
    )
}

@Composable
private fun PropertyRow(
    label: String,
    value: String,
    theme: FileManagerTheme,
    copy: (String) -> Unit,
    modify: (() -> Unit)? = null,
) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, modifier = Modifier.weight(0.34f), fontSize = 15.sp, lineHeight = 20.sp)
        Row(Modifier.weight(0.66f), verticalAlignment = Alignment.CenterVertically) {
            Text(value, modifier = Modifier.weight(1f).clickable { copy(value) }, fontSize = 15.sp, lineHeight = 20.sp)
            if (modify != null) {
                Text(stringResource(R.string.fm_modify), color = theme.onSurface, fontSize = 11.sp,
                    modifier = Modifier.background(theme.onSurface.copy(alpha = 0.13f), RoundedCornerShape(2.dp))
                        .clickable(onClick = modify).padding(horizontal = 7.dp, vertical = 4.dp))
            }
        }
    }
}

@Composable
private fun SpecialBitChip(
    label: String,
    active: Boolean,
    theme: FileManagerTheme,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(if (active) theme.accentColor.copy(alpha = 0.22f) else theme.cardHighColor)
            .border(0.6.dp, if (active) theme.accentColor else theme.borderColor, RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 6.dp),
    ) {
        Text(
            text = label,
            fontSize = 11.5.sp,
            fontWeight = FontWeight.SemiBold,
            color = if (active) theme.accentColor else theme.onSurface,
        )
    }
}

@Composable
private fun GridActionPair(
    leftIcon: ImageVector,
    leftLabel: String,
    leftTint: Color,
    onLeft: (() -> Unit)?,
    rightIcon: ImageVector,
    rightLabel: String,
    rightTint: Color,
    onRight: (() -> Unit)?,
) {
    Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
        @Composable
        fun Cell(icon: ImageVector, label: String, tint: Color, action: (() -> Unit)?) {
            val color = if (action == null) tint.copy(alpha = 0.38f) else tint
            Row(
                Modifier.weight(1f).fillMaxHeight().heightIn(min = 44.dp).clickable(enabled = action != null) { action?.invoke() }
                    .padding(8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(icon, null, tint = color, modifier = Modifier.size(22.dp))
                Text(label, color = color, fontSize = 15.sp, lineHeight = 18.sp)
            }
        }
        Cell(leftIcon, leftLabel, leftTint, onLeft)
        Box(Modifier.width(0.5.dp).fillMaxHeight().background(MaterialTheme.colorScheme.outline))
        Cell(rightIcon, rightLabel, rightTint, onRight)
    }
}

@Composable
private fun OpenWithTile(
    icon: ImageVector,
    label: String,
    tint: Color,
    theme: FileManagerTheme,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp, horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(tint.copy(alpha = 0.16f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(24.dp))
        }
        Text(
            text = label,
            color = theme.onSurface,
            fontSize = 10.5.sp,
            textAlign = TextAlign.Center,
            maxLines = 2,
            lineHeight = 13.sp,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
