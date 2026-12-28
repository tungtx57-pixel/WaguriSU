package com.sukisu.nova.ui.screen.filemanager

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.captionBar
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.runtime.derivedStateOf
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sukisu.nova.R
import com.sukisu.nova.ui.component.rememberControlledTextFieldState
import kotlinx.coroutines.launch

private val EditorEncodings = listOf("UTF-8", "UTF-16", "ISO-8859-1", "GBK")

@Composable
internal fun FileManagerTextEditorOverlay(
    editor: TextEditorState,
    theme: FileManagerTheme,
    topPadding: androidx.compose.ui.unit.Dp,
    onContentChange: (String) -> Unit,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    onSave: () -> Unit,
    onEncodingChange: (String) -> Unit,
    onClose: () -> Unit,
) {
    var showUnsavedDialog by remember { mutableStateOf(false) }
    var showFindBar by remember { mutableStateOf(false) }
    var showGotoDialog by remember { mutableStateOf(false) }
    var wordWrap by remember { mutableStateOf(false) }
    var fontSizeSp by remember { mutableFloatStateOf(12.5f) }
    var findQuery by remember { mutableStateOf("") }
    var replaceQuery by remember { mutableStateOf("") }
    var caseSensitive by remember { mutableStateOf(false) }
    val verticalScroll = rememberScrollState()
    val horizontalScroll = rememberScrollState()
    val scope = rememberCoroutineScope()

    val requestClose: () -> Unit = {
        if (editor.isDirty) showUnsavedDialog = true else onClose()
    }

    val matchCount = remember(editor.content, findQuery, caseSensitive) {
        if (findQuery.isEmpty()) 0
        else {
            var count = 0
            var idx = 0
            while (true) {
                val found = editor.content.indexOf(findQuery, idx, ignoreCase = !caseSensitive)
                if (found < 0) break
                count++
                idx = found + findQuery.length
            }
            count
        }
    }

    val lineCount = remember(editor.content) {
        editor.content.count { it == '\n' } + 1
    }

    val bottomInsets = WindowInsets.ime.union(WindowInsets.navigationBars).union(WindowInsets.captionBar)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF151515))
            .padding(top = topPadding)
            .background(Color(0xFF292929))
            .windowInsetsPadding(bottomInsets),
    ) {
        val textState = rememberControlledTextFieldState(editor.content, onContentChange)
        var menuOpen by remember { mutableStateOf(false) }
        // Editor Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color(0xFF151515))
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                contentDescription = null,
                tint = Color(0xFFE6EDF3),
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(onClick = requestClose)
                    .padding(6.dp),
            )
            Box(Modifier.weight(1f))
            if (!editor.readOnly) {
                Icon(
                    imageVector = Icons.Rounded.History,
                    contentDescription = stringResource(R.string.fm_editor_undo),
                    tint = if (editor.undoStack.isNotEmpty()) Color(0xFFE6EDF3) else Color(0xFF484F58),
                    modifier = Modifier
                        .size(32.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(enabled = editor.undoStack.isNotEmpty(), onClick = onUndo)
                        .padding(6.dp),
                )
                Icon(
                    imageVector = Icons.Rounded.RestartAlt,
                    contentDescription = stringResource(R.string.fm_editor_redo),
                    tint = if (editor.redoStack.isNotEmpty()) Color(0xFFE6EDF3) else Color(0xFF484F58),
                    modifier = Modifier
                        .size(32.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(enabled = editor.redoStack.isNotEmpty(), onClick = onRedo)
                        .padding(6.dp),
                )
            }
            Icon(
                imageVector = Icons.Rounded.Search,
                contentDescription = stringResource(R.string.fm_editor_find_hint),
                tint = if (showFindBar) theme.accentColor else Color(0xFFE6EDF3),
                modifier = Modifier
                    .size(32.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .clickable { showFindBar = !showFindBar }
                    .padding(6.dp),
            )
            if (!editor.readOnly) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (editor.isDirty) theme.accentColor else Color.White.copy(alpha = 0.1f))
                        .clickable(enabled = !editor.isSaving, onClick = onSave),
                    contentAlignment = Alignment.Center,
                ) {
                    if (editor.isSaving) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = Color.White)
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.Save,
                            contentDescription = stringResource(R.string.fm_editor_save),
                            tint = Color.White,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }
            Box {
                Icon(
                    Icons.Filled.MoreVert, stringResource(R.string.fm_menu_preferences), tint = Color.White,
                    modifier = Modifier.size(40.dp).clickable { menuOpen = true }.padding(8.dp),
                )
                DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false },
                    containerColor = theme.surfaceColor, shape = RoundedCornerShape(2.dp)) {
                    DropdownMenuItem(text = {
                        Text((if (wordWrap) "✓ " else "") + stringResource(R.string.fm_editor_wrap))
                    }, onClick = { wordWrap = !wordWrap; menuOpen = false })
                    DropdownMenuItem(text = { Text("A−") }, onClick = { fontSizeSp = (fontSizeSp - 1f).coerceAtLeast(9f) })
                    DropdownMenuItem(text = { Text("A+") }, onClick = { fontSizeSp = (fontSizeSp + 1f).coerceAtMost(22f) })
                    DropdownMenuItem(text = { Text(stringResource(R.string.fm_editor_goto_line)) },
                        onClick = { showGotoDialog = true; menuOpen = false })
                    if (editor.archivePath == null && !editor.isAxmlDecoded) {
                        EditorEncodings.forEach { enc ->
                            DropdownMenuItem(text = { Text(if (editor.encoding == enc) "✓ $enc" else enc) },
                                onClick = { onEncodingChange(enc); menuOpen = false })
                        }
                    }
                }
            }
        }

        val cursor by remember(textState) {
            derivedStateOf {
                val text = textState.text
                val end = textState.selection.end
                var line = 1
                var start = 0
                for (i in 0 until end) {
                    if (text[i] == '\n') {
                        line++
                        start = i + 1
                    }
                }
                "$line:${end - start + 1}"
            }
        }
        Row(Modifier.fillMaxWidth().background(Color(0xFF151515)).padding(horizontal = 12.dp, vertical = 3.dp)) {
            Text((if (editor.isDirty) "* " else "") + editor.title, color = Color.White, fontSize = 12.sp,
                maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
            val encoding = if (editor.isAxmlDecoded) stringResource(R.string.fm_editor_axml_readonly) else editor.encoding
            Text("$cursor   $encoding", color = Color.White, fontSize = 12.sp)
        }

        if (showFindBar) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFF1C2128))
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    val findState = rememberControlledTextFieldState(findQuery) { findQuery = it }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color(0xFF292929))
                            .border(0.6.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(8.dp))
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                    ) {
                        BasicTextField(
                            state = findState,
                            lineLimits = TextFieldLineLimits.SingleLine,
                            textStyle = TextStyle(color = Color(0xFFE6EDF3), fontSize = 12.sp, fontFamily = FontFamily.Monospace),
                            cursorBrush = SolidColor(theme.accentColor),
                            modifier = Modifier.fillMaxWidth(),
                            decorator = { inner ->
                                if (findQuery.isEmpty()) {
                                    Text(stringResource(R.string.fm_editor_find_hint), color = Color(0xFFA9A9A9), fontSize = 12.sp)
                                }
                                inner()
                            },
                        )
                    }
                    EditorPill(stringResource(R.string.fm_editor_case_sensitive), caseSensitive, theme.accentColor) {
                        caseSensitive = !caseSensitive
                    }
                    Text(
                        text = stringResource(R.string.fm_editor_matches, matchCount),
                        color = Color(0xFF8B949E),
                        fontSize = 10.5.sp,
                        fontFamily = FontFamily.Monospace,
                    )
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = null,
                        tint = Color(0xFF8B949E),
                        modifier = Modifier
                            .size(18.dp)
                            .clickable { showFindBar = false },
                    )
                }

                if (!editor.readOnly) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        val repState = rememberControlledTextFieldState(replaceQuery) { replaceQuery = it }
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(8.dp))
                                .background(Color(0xFF292929))
                                .border(0.6.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(8.dp))
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                        ) {
                            BasicTextField(
                                state = repState,
                                lineLimits = TextFieldLineLimits.SingleLine,
                                textStyle = TextStyle(color = Color(0xFFE6EDF3), fontSize = 12.sp, fontFamily = FontFamily.Monospace),
                                cursorBrush = SolidColor(theme.accentColor),
                                modifier = Modifier.fillMaxWidth(),
                                decorator = { inner ->
                                    if (replaceQuery.isEmpty()) {
                                        Text(stringResource(R.string.fm_editor_replace_hint), color = Color(0xFFA9A9A9), fontSize = 12.sp)
                                    }
                                    inner()
                                },
                            )
                        }
                        EditorPill(stringResource(R.string.fm_editor_replace), false, theme.accentColor) {
                            if (findQuery.isNotEmpty()) {
                                val idx = editor.content.indexOf(findQuery, ignoreCase = !caseSensitive)
                                if (idx >= 0) {
                                    onContentChange(editor.content.replaceRange(idx, idx + findQuery.length, replaceQuery))
                                }
                            }
                        }
                        EditorPill(stringResource(R.string.fm_editor_replace_all), false, theme.accentColor) {
                            if (findQuery.isNotEmpty()) {
                                onContentChange(editor.content.replace(findQuery, replaceQuery, ignoreCase = !caseSensitive))
                            }
                        }
                    }
                }
            }
        }

        Box(modifier = Modifier.fillMaxWidth().height(0.5.dp).background(Color.White.copy(alpha = 0.1f)))

        // Code Editor Viewport with Line Numbers Gutter
        val lineHeightSp = fontSizeSp * 1.48f
        val gutterText = remember(lineCount) {
            (1..lineCount).joinToString("\n")
        }

        Row(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(verticalScroll)
                .padding(vertical = 8.dp),
        ) {
            Text(
                text = gutterText,
                color = Color(0xFFA9A9A9),
                fontSize = fontSizeSp.sp,
                lineHeight = lineHeightSp.sp,
                fontFamily = FontFamily.Monospace,
                textAlign = TextAlign.End,
                modifier = Modifier
                    .background(Color(0xFF383838))
                    .widthIn(min = 20.dp)
                    .padding(horizontal = 8.dp),
            )
            Box(
                modifier = Modifier
                    .weight(1f)
                    .then(if (wordWrap) Modifier else Modifier.horizontalScroll(horizontalScroll))
                    .padding(end = 12.dp),
            ) {
                BasicTextField(
                    state = textState,
                    readOnly = editor.readOnly,
                    lineLimits = TextFieldLineLimits.MultiLine(),
                    textStyle = TextStyle(
                        color = Color(0xFFE6EDF3),
                        fontSize = fontSizeSp.sp,
                        lineHeight = lineHeightSp.sp,
                        fontFamily = FontFamily.Monospace,
                    ),
                    cursorBrush = SolidColor(theme.accentColor),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }

        if (!editor.readOnly) {
            Box(modifier = Modifier.fillMaxWidth().height(0.5.dp).background(Color.White.copy(alpha = 0.08f)))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFF303030))
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 6.dp, vertical = 5.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val symbols = listOf(
                    "→" to "\t", "/" to "/", "+" to "+", "-" to "-", "*" to "*", "=" to "=",
                    "${'$'}" to "${'$'}", "\"" to "\"", "'" to "'", "(" to "(", ")" to ")",
                    "[" to "[", "]" to "]", "{" to "{", "}" to "}", ";" to ";",
                    "|" to "|", "&" to "&", "<" to "<", ">" to ">", "#" to "#", "_" to "_",
                )
                symbols.forEach { (label, insert) ->
                    Box(
                        modifier = Modifier
                            .size(48.dp, 40.dp)
                            .clickable {
                                textState.edit {
                                    replace(selection.min, selection.max, insert)
                                }
                                onContentChange(textState.text.toString())
                            }
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = label,
                            color = Color(0xFFE6EDF3),
                            fontSize = 13.sp,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Medium,
                        )
                    }
                }
            }
        }
    }

    if (showUnsavedDialog) {
        FmAlertDialog(
            theme = theme,
            onDismissRequest = { showUnsavedDialog = false },
            title = { Text(stringResource(R.string.fm_editor_unsaved_title)) },
            text = { Text(stringResource(R.string.fm_editor_unsaved_msg)) },
            confirmButton = {
                FmDialogTextButton(
                    label = stringResource(R.string.fm_editor_discard),
                    color = theme.errorColor,
                ) {
                    showUnsavedDialog = false
                    onClose()
                }
            },
            dismissButton = {
                FmDialogTextButton(
                    label = stringResource(R.string.cancel),
                    color = theme.accentColor,
                ) {
                    showUnsavedDialog = false
                }
            },
        )
    }

    if (showGotoDialog) {
        var lineInput by remember { mutableStateOf("") }
        val lineState = rememberControlledTextFieldState(lineInput) { lineInput = it }
        FmAlertDialog(
            theme = theme,
            onDismissRequest = { showGotoDialog = false },
            title = { Text(stringResource(R.string.fm_editor_goto_line)) },
            text = {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(theme.cardHighColor)
                        .border(0.6.dp, theme.borderColor, RoundedCornerShape(8.dp))
                        .padding(10.dp),
                ) {
                    BasicTextField(
                        state = lineState,
                        lineLimits = TextFieldLineLimits.SingleLine,
                        textStyle = TextStyle(color = theme.onSurface, fontFamily = FontFamily.Monospace, fontSize = 14.sp),
                        cursorBrush = SolidColor(theme.accentColor),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            },
            confirmButton = {
                FmDialogTextButton(
                    label = stringResource(android.R.string.ok),
                    color = theme.accentColor,
                ) {
                    val target = lineInput.trim().toIntOrNull()
                    if (target != null && lineCount > 0) {
                        val frac = ((target - 1).toFloat() / lineCount.toFloat()).coerceIn(0f, 1f)
                        scope.launch {
                            verticalScroll.scrollTo((verticalScroll.maxValue * frac).toInt())
                        }
                    }
                    showGotoDialog = false
                }
            },
            dismissButton = {
                FmDialogTextButton(
                    label = stringResource(R.string.cancel),
                    color = theme.accentColor,
                ) {
                    showGotoDialog = false
                }
            },
        )
    }
}

@Composable
private fun EditorPill(
    label: String,
    active: Boolean,
    accent: Color,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(7.dp))
            .background(if (active) accent.copy(alpha = 0.24f) else Color.White.copy(alpha = 0.08f))
            .border(0.5.dp, if (active) accent.copy(alpha = 0.6f) else Color.White.copy(alpha = 0.14f), RoundedCornerShape(7.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 4.dp),
    ) {
        Text(
            text = label,
            color = if (active) accent else Color(0xFFD0D7DE),
            fontSize = 11.sp,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Medium,
        )
    }
}
