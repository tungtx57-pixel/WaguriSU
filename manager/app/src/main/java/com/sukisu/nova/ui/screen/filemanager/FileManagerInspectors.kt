package com.sukisu.nova.ui.screen.filemanager

import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.transformable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.captionBar
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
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
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Tag
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
    onOpenSystem: (FileEntry) -> Unit,
    onShare: (FileEntry) -> Unit,
    onExtractHere: (FileEntry) -> Unit,
    onFlashModule: (FileEntry) -> Unit,
    onRunInTerminal: (FileEntry) -> Unit,
    onCopyEntry: (FileEntry) -> Unit,
    onMoveEntry: (FileEntry) -> Unit,
    onOpenRename: (FileEntry) -> Unit,
    onConfirmRename: (FileEntry, String) -> Unit,
    onConfirmBatchRename: (List<FileEntry>, String, String, String, String, Boolean) -> Unit,
    onConfirmNewItem: (NewItemKind, String, String) -> Unit,
    onOpenDelete: (List<FileEntry>) -> Unit,
    onConfirmDelete: (List<FileEntry>) -> Unit,
    onOpenPermissions: (List<FileEntry>) -> Unit,
    onApplyPermissions: (List<FileEntry>, String, String, String, String, Boolean) -> Unit,
    onOpenProperties: (FileEntry) -> Unit,
    onCalculateHashes: (FileEntry) -> Unit,
    onOpenCompress: (List<FileEntry>) -> Unit,
    onConfirmCompress: (List<FileEntry>, String, CompressFormat) -> Unit,
    onSetSort: (SortMode, Boolean) -> Unit,
    onSearch: (String, String, Boolean) -> Unit,
    onJumpPath: (String) -> Unit,
    onAddBookmark: () -> Unit,
    onRemoveBookmark: (String) -> Unit,
    onToggleAppSystem: (Boolean) -> Unit,
    onExtractApp: (InstalledAppEntry) -> Unit,
    onInstallApk: (String) -> Unit,
    onInspectArchiveBrowse: (String) -> Unit,
) {
    when (val dlg = state.activeDialog) {
        null -> Unit

        is FileManagerDialog.ItemMenu -> {
            val e = dlg.entry
            val inArchive = state.activePaneState.archive != null
            AlertDialog(
                onDismissRequest = onDismiss,
                title = { Text(e.name, maxLines = 2, overflow = TextOverflow.Ellipsis) },
                text = {
                    Column(
                        modifier = Modifier.verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        if (!inArchive) {
                            DialogActionRow(Icons.Rounded.ContentCopy, stringResource(R.string.fm_copy_to_other), theme.accentColor) {
                                onDismiss(); onCopyEntry(e)
                            }
                            DialogActionRow(Icons.Rounded.DriveFileMove, stringResource(R.string.fm_move_to_other), theme.onSurface) {
                                onDismiss(); onMoveEntry(e)
                            }
                            DialogActionRow(Icons.Rounded.Edit, stringResource(R.string.fm_rename), theme.onSurface) { onOpenRename(e) }
                            DialogActionRow(Icons.Rounded.Tune, stringResource(R.string.fm_permissions), theme.onSurface) { onOpenPermissions(listOf(e)) }
                            if (!e.isDirectory) {
                                DialogActionRow(Icons.Rounded.Code, stringResource(R.string.fm_open_text), theme.onSurface) { onOpenText(e) }
                                DialogActionRow(Icons.Rounded.Tag, stringResource(R.string.fm_open_hex), theme.onSurface) { onOpenHex(e) }
                                if (ArchiveEngine.isSupportedArchive(e.name)) {
                                    DialogActionRow(Icons.Rounded.Extension, stringResource(R.string.fm_open_archive), theme.onSurface) { onOpenArchive(e) }
                                    DialogActionRow(Icons.Rounded.Restore, stringResource(R.string.fm_extract_here), theme.onSurface) { onExtractHere(e) }
                                }
                                if (e.name.endsWith(".sh", ignoreCase = true)) {
                                    DialogActionRow(Icons.Rounded.Terminal, stringResource(R.string.fm_run_script), theme.rootColor) {
                                        onDismiss(); onRunInTerminal(e)
                                    }
                                }
                                DialogActionRow(Icons.Rounded.OpenInNew, stringResource(R.string.fm_open_system), theme.onSurface) { onOpenSystem(e) }
                                DialogActionRow(Icons.Rounded.Share, stringResource(R.string.fm_share), theme.onSurface) { onShare(e) }
                            }
                            DialogActionRow(Icons.Rounded.Backup, stringResource(R.string.fm_compress), theme.onSurface) { onOpenCompress(listOf(e)) }
                            DialogActionRow(Icons.Rounded.ContentCopy, stringResource(R.string.fm_copy_path), theme.onSurface) {
                                onCopyPath(e.path); onDismiss()
                            }
                            DialogActionRow(Icons.Rounded.Info, stringResource(R.string.fm_properties), theme.onSurface) { onOpenProperties(e) }
                        }
                        DialogActionRow(Icons.Rounded.DeleteOutline, stringResource(R.string.fm_delete), theme.errorColor) {
                            onOpenDelete(listOf(e))
                        }
                    }
                },
                confirmButton = {
                    TextButton(onClick = onDismiss) { Text(stringResource(R.string.close)) }
                },
            )
        }

        is FileManagerDialog.OpenAs -> {
            val e = dlg.entry
            AlertDialog(
                onDismissRequest = onDismiss,
                title = { Text(stringResource(R.string.fm_open_as)) },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        if (dlg.isKsuModuleZip) {
                            DialogActionRow(Icons.Rounded.Extension, stringResource(R.string.fm_flash_module), theme.rootColor) {
                                onFlashModule(e)
                            }
                        }
                        DialogActionRow(Icons.Rounded.Code, stringResource(R.string.fm_open_text), theme.accentColor) { onOpenText(e) }
                        DialogActionRow(Icons.Rounded.Tag, stringResource(R.string.fm_open_hex), theme.onSurface) { onOpenHex(e) }
                        if (ArchiveEngine.isSupportedArchive(e.name)) {
                            DialogActionRow(Icons.Rounded.Extension, stringResource(R.string.fm_open_archive), theme.onSurface) { onOpenArchive(e) }
                            DialogActionRow(Icons.Rounded.Restore, stringResource(R.string.fm_extract_here), theme.onSurface) { onExtractHere(e) }
                        }
                        DialogActionRow(Icons.Rounded.Image, stringResource(R.string.fm_open_image), theme.onSurface) { onOpenImage(e) }
                        DialogActionRow(Icons.Rounded.OpenInNew, stringResource(R.string.fm_open_system), theme.onSurface) { onOpenSystem(e) }
                        DialogActionRow(Icons.Rounded.Share, stringResource(R.string.fm_share), theme.onSurface) { onShare(e) }
                        DialogActionRow(Icons.Rounded.Info, stringResource(R.string.fm_properties), theme.onSurface) { onOpenProperties(e) }
                    }
                },
                confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
            )
        }

        is FileManagerDialog.Rename -> {
            var name by remember(dlg.entry.path) { mutableStateOf(dlg.entry.name) }
            AlertDialog(
                onDismissRequest = onDismiss,
                title = { Text(stringResource(R.string.fm_rename)) },
                text = { FmTextInput(name, stringResource(R.string.fm_item_name_hint), theme) { name = it } },
                confirmButton = {
                    TextButton(enabled = name.isNotBlank(), onClick = { onConfirmRename(dlg.entry, name) }) {
                        Text(stringResource(android.R.string.ok))
                    }
                },
                dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
            )
        }

        is FileManagerDialog.BatchRename -> {
            var prefix by remember { mutableStateOf("") }
            var suffix by remember { mutableStateOf("") }
            var find by remember { mutableStateOf("") }
            var replace by remember { mutableStateOf("") }
            var addNumber by remember { mutableStateOf(true) }
            AlertDialog(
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
                            Checkbox(checked = addNumber, onCheckedChange = { addNumber = it })
                            Text(stringResource(R.string.fm_batch_number), fontSize = 13.sp)
                        }
                        Text(stringResource(R.string.fm_batch_preview), fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
                        dlg.entries.take(5).forEachIndexed { i, e ->
                            val next = FileManagerViewModel.computeBatchRename(e.name, i + 1, prefix, suffix, find, replace, addNumber)
                            Text("${e.name} → $next", fontSize = 11.sp, fontFamily = FontFamily.Monospace, color = theme.accentColor)
                        }
                    }
                },
                confirmButton = {
                    TextButton(onClick = { onConfirmBatchRename(dlg.entries, prefix, suffix, find, replace, addNumber) }) {
                        Text(stringResource(android.R.string.ok))
                    }
                },
                dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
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
            AlertDialog(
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
                    TextButton(
                        enabled = name.isNotBlank() && (dlg.kind != NewItemKind.SYMLINK || target.isNotBlank()),
                        onClick = { onConfirmNewItem(dlg.kind, name, target) },
                    ) {
                        Text(stringResource(android.R.string.ok))
                    }
                },
                dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
            )
        }

        is FileManagerDialog.DeleteConfirm -> {
            AlertDialog(
                onDismissRequest = onDismiss,
                title = { Text(stringResource(R.string.fm_confirm_delete_title)) },
                text = { Text(stringResource(R.string.fm_confirm_delete_msg, dlg.entries.size)) },
                confirmButton = {
                    TextButton(onClick = { onConfirmDelete(dlg.entries) }) {
                        Text(stringResource(R.string.fm_delete), color = theme.errorColor)
                    }
                },
                dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
            )
        }

        is FileManagerDialog.Permissions -> {
            val first = dlg.entries.firstOrNull()
            val initialMode = first?.octalMode?.toIntOrNull(8) ?: 0b110_100_100
            var bits by remember(dlg.entries) { mutableIntStateOf(initialMode) }
            var owner by remember(dlg.entries) { mutableStateOf(first?.uid?.toString() ?: "") }
            var group by remember(dlg.entries) { mutableStateOf(first?.gid?.toString() ?: "") }
            var selinux by remember(dlg.selinuxContext) { mutableStateOf(dlg.selinuxContext) }
            var recursive by remember { mutableStateOf(false) }

            val octalStr = String.format(Locale.ROOT, "%04o", bits and 0x0FFF)
            AlertDialog(
                onDismissRequest = onDismiss,
                title = { Text(stringResource(R.string.fm_permissions)) },
                text = {
                    Column(
                        modifier = Modifier.verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = "${stringResource(R.string.fm_perm_octal)}: $octalStr",
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            color = theme.accentColor,
                        )
                        PermRow(stringResource(R.string.fm_perm_owner), bits, 0b100_000_000, 0b010_000_000, 0b001_000_000,
                            listOf(R.string.fm_perm_read, R.string.fm_perm_write, R.string.fm_perm_exec)) { bits = it }
                        PermRow(stringResource(R.string.fm_perm_group), bits, 0b000_100_000, 0b000_010_000, 0b000_001_000,
                            listOf(R.string.fm_perm_read, R.string.fm_perm_write, R.string.fm_perm_exec)) { bits = it }
                        PermRow(stringResource(R.string.fm_perm_others), bits, 0b000_000_100, 0b000_000_010, 0b000_000_001,
                            listOf(R.string.fm_perm_read, R.string.fm_perm_write, R.string.fm_perm_exec)) { bits = it }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            SpecialBitChip("SUID", (bits and 0x800) != 0, theme) { bits = bits xor 0x800 }
                            SpecialBitChip("SGID", (bits and 0x400) != 0, theme) { bits = bits xor 0x400 }
                            SpecialBitChip("Sticky", (bits and 0x200) != 0, theme) { bits = bits xor 0x200 }
                        }
                        if (state.isRootEnabled) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Box(Modifier.weight(1f)) {
                                    FmTextInput(owner, stringResource(R.string.fm_perm_uid), theme) { owner = it }
                                }
                                Box(Modifier.weight(1f)) {
                                    FmTextInput(group, stringResource(R.string.fm_perm_gid), theme) { group = it }
                                }
                            }
                            FmTextInput(selinux, stringResource(R.string.fm_perm_selinux), theme) { selinux = it }
                        }
                        if (dlg.entries.any { it.isDirectory }) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Checkbox(checked = recursive, onCheckedChange = { recursive = it })
                                Text(stringResource(R.string.fm_perm_recursive), fontSize = 13.sp)
                            }
                        }
                    }
                },
                confirmButton = {
                    TextButton(onClick = { onApplyPermissions(dlg.entries, octalStr, owner, group, selinux, recursive) }) {
                        Text(stringResource(android.R.string.ok))
                    }
                },
                dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
            )
        }

        is FileManagerDialog.Properties -> {
            val info = dlg.info
            val e = info.entry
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
            AlertDialog(
                onDismissRequest = onDismiss,
                title = { Text(stringResource(R.string.fm_properties)) },
                text = {
                    Column(
                        modifier = Modifier.verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        PropLine(stringResource(R.string.fm_prop_path), e.path, onCopyPath)
                        PropLine(stringResource(R.string.fm_prop_type), if (e.isDirectory) "Directory" else if (e.isSymlink) "Symlink" else "File", onCopyPath)
                        PropLine(
                            stringResource(R.string.fm_prop_size),
                            info.folderSummary ?: "${FileSystemEngine.formatFileSize(e.size)} (${e.size} B)",
                            onCopyPath,
                        )
                        PropLine(stringResource(R.string.fm_prop_modified), FileSystemEngine.formatTimestamp(e.lastModified), onCopyPath)
                        PropLine(stringResource(R.string.fm_prop_perms), "${e.permissions} (${e.octalMode})", onCopyPath)
                        PropLine(stringResource(R.string.fm_prop_owner), "${e.uid}:${e.gid}", onCopyPath)
                        e.symlinkTarget?.let { PropLine(stringResource(R.string.fm_prop_symlink), it, onCopyPath) }
                        if (info.selinuxContext.isNotEmpty()) {
                            PropLine(stringResource(R.string.fm_prop_selinux), info.selinuxContext, onCopyPath)
                        }
                        if (!e.isDirectory && !e.isArchiveEntry) {
                            if (info.md5 == null && !info.isCalculatingHashes) {
                                TextButton(onClick = { onCalculateHashes(e) }) {
                                    Text(stringResource(R.string.fm_calc_hashes))
                                }
                            } else if (info.isCalculatingHashes) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                                    Text(stringResource(R.string.fm_calculating), fontSize = 12.sp)
                                }
                            } else {
                                PropLine("MD5", info.md5.orEmpty(), onCopyPath)
                                PropLine("SHA-1", info.sha1.orEmpty(), onCopyPath)
                                PropLine("SHA-256", info.sha256.orEmpty(), onCopyPath)
                                PropLine("CRC32", info.crc32.orEmpty(), onCopyPath)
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
                confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.close)) } },
            )
        }

        is FileManagerDialog.Compress -> {
            var name by remember(dlg.defaultName) { mutableStateOf(dlg.defaultName) }
            var format by remember { mutableStateOf(CompressFormat.ZIP) }
            AlertDialog(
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
                    TextButton(enabled = name.isNotBlank(), onClick = { onConfirmCompress(dlg.entries, name, format) }) {
                        Text(stringResource(android.R.string.ok))
                    }
                },
                dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
            )
        }

        is FileManagerDialog.SortOptions -> {
            val active = state.activePaneState
            AlertDialog(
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
                confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.close)) } },
            )
        }

        is FileManagerDialog.Search -> {
            var nameQuery by remember { mutableStateOf("") }
            var contentQuery by remember { mutableStateOf("") }
            var useRegex by remember { mutableStateOf(false) }
            AlertDialog(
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
                            ) {
                                Text(stringResource(R.string.fm_search_title))
                            }
                        }
                        when {
                            dlg.isRunning -> Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                                Text(stringResource(R.string.fm_search_running), fontSize = 12.sp)
                            }
                            dlg.hasSearched && dlg.results.isEmpty() -> Text(stringResource(R.string.fm_search_no_results), fontSize = 12.sp)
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
                                            Text(r.name, fontWeight = FontWeight.Medium, fontSize = 12.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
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
                confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.close)) } },
            )
        }

        is FileManagerDialog.Bookmarks -> {
            AlertDialog(
                onDismissRequest = onDismiss,
                title = { Text(stringResource(R.string.fm_bookmarks)) },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        TextButton(onClick = onAddBookmark) {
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
                                        Text(bm.label, fontSize = 13.sp, fontWeight = FontWeight.Medium)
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
                confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.close)) } },
            )
        }

        is FileManagerDialog.AppExtractor -> {
            var query by remember { mutableStateOf("") }
            val filtered = remember(dlg.apps, query) {
                val q = query.trim()
                if (q.isEmpty()) dlg.apps
                else dlg.apps.filter { it.appName.contains(q, true) || it.packageName.contains(q, true) }
            }
            AlertDialog(
                onDismissRequest = onDismiss,
                title = { Text(stringResource(R.string.fm_extract_apps)) },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        FmTextInput(query, stringResource(R.string.fm_extract_apps_hint), theme) { query = it }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(checked = dlg.includeSystem, onCheckedChange = onToggleAppSystem)
                            Text(stringResource(R.string.fm_show_system_apps), fontSize = 12.5.sp)
                        }
                        if (dlg.isLoading) {
                            Box(modifier = Modifier.fillMaxWidth().padding(20.dp), contentAlignment = Alignment.Center) {
                                CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.dp)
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
                                            Text(app.appName, fontSize = 12.5.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            Text(
                                                "${app.packageName} · ${FileSystemEngine.formatFileSize(app.apkSize)}",
                                                fontSize = 10.sp,
                                                fontFamily = FontFamily.Monospace,
                                                color = theme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                        TextButton(onClick = { onExtractApp(app) }) {
                                            Text(stringResource(R.string.fm_extract_app_btn), fontSize = 11.5.sp)
                                        }
                                    }
                                }
                            }
                        }
                    }
                },
                confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.close)) } },
            )
        }

        is FileManagerDialog.ApkInspector -> {
            val info = dlg.info
            AlertDialog(
                onDismissRequest = onDismiss,
                title = { Text(info?.appName ?: stringResource(R.string.fm_apk_info)) },
                text = {
                    when {
                        dlg.isLoading -> Box(Modifier.fillMaxWidth().padding(20.dp), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator(modifier = Modifier.size(24.dp), strokeWidth = 2.dp)
                        }
                        dlg.error != null || info == null -> Text(dlg.error ?: "Failed to parse APK", color = theme.errorColor)
                        else -> Column(
                            modifier = Modifier.verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            PropLine(stringResource(R.string.fm_apk_package), info.packageName, onCopyPath)
                            PropLine(stringResource(R.string.fm_apk_version), "${info.versionName} (${info.versionCode})", onCopyPath)
                            PropLine(stringResource(R.string.fm_apk_sdk), "${info.minSdk} / ${info.targetSdk}", onCopyPath)
                            PropLine(stringResource(R.string.fm_prop_size), FileSystemEngine.formatFileSize(info.fileSize), onCopyPath)
                            PropLine(stringResource(R.string.fm_apk_abis), info.abis.joinToString(", ").ifBlank { "universal" }, onCopyPath)
                            PropLine(stringResource(R.string.fm_apk_dex_count), info.dexCount.toString(), onCopyPath)
                            PropLine(
                                stringResource(R.string.fm_apk_components),
                                "A:${info.activityCount} S:${info.serviceCount} R:${info.receiverCount} P:${info.providerCount}",
                                onCopyPath,
                            )
                            PropLine(stringResource(R.string.fm_apk_signature), info.certSubject, onCopyPath)
                            PropLine("SHA-256", info.certSha256, onCopyPath)
                            PropLine("SHA-1", info.certSha1, onCopyPath)
                            PropLine("MD5", info.certMd5, onCopyPath)
                            if (info.permissions.isNotEmpty()) {
                                Text(
                                    stringResource(R.string.fm_apk_permissions, info.permissions.size),
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 11.5.sp,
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
                            TextButton(onClick = { onInspectArchiveBrowse(info.filePath) }) {
                                Text(stringResource(R.string.fm_apk_browse))
                            }
                            TextButton(enabled = !dlg.isInstalling, onClick = { onInstallApk(info.stagedPath) }) {
                                if (dlg.isInstalling) {
                                    CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp)
                                } else {
                                    Icon(Icons.Rounded.InstallMobile, null, modifier = Modifier.size(16.dp))
                                    Text(" ${stringResource(R.string.fm_apk_install)}")
                                }
                            }
                        }
                    } else {
                        TextButton(onClick = onDismiss) { Text(stringResource(R.string.close)) }
                    }
                },
                dismissButton = {
                    if (info != null) {
                        TextButton(onClick = onDismiss) { Text(stringResource(R.string.close)) }
                    }
                },
            )
        }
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
    onValueChange: (String) -> Unit,
) {
    val state = rememberControlledTextFieldState(value, onValueChange)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(theme.cardHighColor)
            .border(0.6.dp, theme.borderColor, RoundedCornerShape(8.dp))
            .padding(horizontal = 10.dp, vertical = 8.dp),
    ) {
        BasicTextField(
            state = state,
            lineLimits = TextFieldLineLimits.SingleLine,
            textStyle = androidx.compose.ui.text.TextStyle(
                color = theme.onSurface,
                fontSize = 13.sp,
                fontFamily = FontFamily.Monospace,
            ),
            cursorBrush = SolidColor(theme.accentColor),
            modifier = Modifier.fillMaxWidth(),
            decorator = { inner ->
                if (value.isEmpty()) {
                    Text(placeholder, color = theme.onSurfaceVariant, fontSize = 12.sp)
                }
                inner()
            },
        )
    }
}

@Composable
private fun PropLine(
    label: String,
    value: String,
    onCopy: (String) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCopy(value) }
            .padding(vertical = 2.dp),
    ) {
        Text(label, fontSize = 10.5.sp, fontWeight = FontWeight.SemiBold, color = Color(0xFF79C0FF))
        Text(value, fontSize = 11.5.sp, fontFamily = FontFamily.Monospace)
    }
}

@Composable
private fun PermRow(
    title: String,
    bits: Int,
    rMask: Int,
    wMask: Int,
    xMask: Int,
    labels: List<Int>,
    onBitsChange: (Int) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(title, fontSize = 12.sp, fontWeight = FontWeight.Medium, modifier = Modifier.width(60.dp))
        listOf(rMask, wMask, xMask).forEachIndexed { i, mask ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(
                    checked = (bits and mask) != 0,
                    onCheckedChange = { onBitsChange(bits xor mask) },
                )
                Text(stringResource(labels[i]), fontSize = 10.5.sp)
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
