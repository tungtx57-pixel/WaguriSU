package com.sukisu.nova.ui.screen.filemanager

import android.graphics.Paint
import android.graphics.Typeface
import android.util.LruCache
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.captionBar
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sukisu.nova.R
import com.sukisu.nova.ui.component.rememberControlledTextFieldState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale

private class EditorSyntaxVisualTransformation(
    private val mode: EditorSyntaxMode,
    private val syntaxEnabled: Boolean,
    private val showAsciiControls: Boolean,
    private val showUnicodeControls: Boolean,
    private val pageMatches: List<IntRange>,
    private val activeMatchRange: IntRange?,
) : VisualTransformation {
    override fun filter(text: AnnotatedString): TransformedText {
        val highlighted = EditorSyntaxHighlighter.highlightToAnnotatedString(
            text = text.text,
            mode = mode,
            syntaxEnabled = syntaxEnabled,
            showAsciiControls = showAsciiControls,
            showUnicodeControls = showUnicodeControls,
            matches = pageMatches,
            activeMatchRange = activeMatchRange,
        )
        return TransformedText(highlighted, OffsetMapping.Identity)
    }
}

private enum class EditorToolAction {
    SELECT_ALL,
    COPY_ALL,
    FORMAT_JSON,
    MINIFY_JSON,
    FORMAT_XML,
    DUPLICATE_LINE,
    DELETE_LINE,
    TOGGLE_COMMENT,
    SORT_LINES,
    REMOVE_DUPLICATES,
    REMOVE_EMPTY,
    TRIM_TRAILING,
    UPPERCASE,
    LOWERCASE,
    INSERT_TIMESTAMP,
    JUMP_TOP,
    JUMP_BOTTOM,
}

@Composable
internal fun FileManagerTextEditorOverlay(
    editor: TextEditorState,
    openTabs: List<EditorTabSummary>,
    prefs: TextEditorPreferences,
    theme: FileManagerTheme,
    topPadding: Dp,
    onPageTextChange: (newText: String, cursorBefore: Int, cursorAfter: Int) -> Unit,
    onReplaceSmoothRange: (start: Int, end: Int, replacement: String) -> Unit,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    onSave: () -> Unit,
    onSaveAs: (destPath: String) -> Unit,
    onReload: () -> Unit,
    onDismissExternalModified: () -> Unit,
    onEncodingChange: (String) -> Unit,
    onLineEndingChange: (EditorLineEnding) -> Unit,
    onSyntaxModeChange: (EditorSyntaxMode) -> Unit,
    onToggleReadOnly: () -> Unit,
    onToggleSmoothMode: () -> Unit,
    onSwitchPage: (Int) -> Unit,
    onJumpToLine: (Int) -> Unit,
    onRecordCursorJump: (Int) -> Unit,
    onPrevPosition: () -> Unit,
    onNextPosition: () -> Unit,
    onSearchAllPages: suspend (query: String, caseSensitive: Boolean, regex: Boolean, wholeWord: Boolean) -> List<EditorSearchMatch>,
    onReplaceSingleMatch: (match: EditorSearchMatch, replacement: String) -> Unit,
    onReplaceAllMatches: (query: String, replacement: String, caseSensitive: Boolean, regex: Boolean, wholeWord: Boolean) -> Unit,
    onComputeStats: () -> DocumentStats,
    onOpenNewBlank: () -> Unit,
    onSwitchTab: (String) -> Unit,
    onCloseTab: (String) -> Unit,
    onCloseAllTabs: () -> Unit,
    onMinimize: () -> Unit,
    onSetPreferencesOpen: (Boolean) -> Unit,
    onUpdatePrefs: ((TextEditorPreferences) -> TextEditorPreferences) -> Unit,
    onCopyAll: (String) -> Unit,
    onShareFile: () -> Unit,
    onOpenExternal: () -> Unit,
    onShowToast: (String) -> Unit,
    onClose: () -> Unit,
) {
    if (editor.showPreferences) {
        MtEditorPreferencesScreen(
            prefs = prefs,
            theme = theme,
            topPadding = topPadding,
            onUpdatePrefs = onUpdatePrefs,
            onClose = { onSetPreferencesOpen(false) },
        )
        return
    }

    val scope = rememberCoroutineScope()
    val density = LocalDensity.current

    var showDrawer by remember { mutableStateOf(false) }
    var showOverflowMenu by remember { mutableStateOf(false) }
    var showToolsMenu by remember { mutableStateOf(false) }
    var showFileMenuDialog by remember { mutableStateOf(false) }
    var showEncodingDialog by remember { mutableStateOf(false) }
    var showLineEndingDialog by remember { mutableStateOf(false) }
    var showSyntaxDialog by remember { mutableStateOf(false) }
    var showStatsDialog by remember { mutableStateOf(false) }
    var showSaveAsDialog by remember { mutableStateOf(false) }
    var showGotoDialog by remember { mutableStateOf(false) }
    var showJumpPageDialog by remember { mutableStateOf(false) }
    var showUnsavedDialog by remember { mutableStateOf(false) }
    var pendingCloseTabId by remember { mutableStateOf<String?>(null) }

    var showFindBar by remember { mutableStateOf(false) }
    var showReplaceRow by remember { mutableStateOf(false) }
    var findQuery by remember { mutableStateOf("") }
    var replaceQuery by remember { mutableStateOf("") }
    var caseSensitive by remember { mutableStateOf(false) }
    var regexSearch by remember { mutableStateOf(false) }
    var wholeWord by remember { mutableStateOf(false) }
    var searchMatches by remember { mutableStateOf<List<EditorSearchMatch>>(emptyList()) }
    var activeMatchIndex by remember { mutableIntStateOf(-1) }
    var isSearching by remember { mutableStateOf(false) }
    var searchVersion by remember { mutableIntStateOf(0) }

    var zoomHudVisible by remember { mutableStateOf(false) }
    var zoomHudToken by remember { mutableIntStateOf(0) }
    var lastBackPressMs by remember { mutableLongStateOf(0L) }
    var editingSegment by remember { mutableStateOf<DisplaySegment?>(null) }

    val effectiveSyntax = remember(editor.syntaxMode, editor.title, editor.currentPageText.take(120)) {
        if (editor.syntaxMode == EditorSyntaxMode.AUTO) {
            EditorSyntaxHighlighter.detectSyntax(editor.title, editor.currentPageText.lineSequence().firstOrNull().orEmpty())
        } else {
            editor.syntaxMode
        }
    }

    val fontFamily = if (prefs.fontChoice == EditorFontChoice.MONOSPACE) FontFamily.Monospace else FontFamily.Default
    val tabString = remember(prefs.useTabsForIndent, prefs.tabSize) {
        if (prefs.useTabsForIndent) "\t" else " ".repeat(prefs.tabSize.coerceIn(1, 8))
    }

    // IME-safe TextFieldValue kept locally in Normal Edit Mode.
    var tfv by remember(editor.tabId, editor.currentPageIndex) {
        mutableStateOf(
            TextFieldValue(
                text = editor.currentPageText,
                selection = TextRange((editor.pendingCursorOffset ?: 0).coerceIn(0, editor.currentPageText.length)),
            ),
        )
    }
    var lastSyncedVersion by remember(editor.tabId, editor.currentPageIndex) {
        mutableLongStateOf(editor.externalSyncVersion)
    }
    LaunchedEffect(editor.externalSyncVersion, editor.tabId, editor.currentPageIndex) {
        if (editor.externalSyncVersion != lastSyncedVersion) {
            lastSyncedVersion = editor.externalSyncVersion
            val targetOffset = (editor.pendingCursorOffset ?: tfv.selection.end).coerceIn(0, editor.currentPageText.length)
            tfv = TextFieldValue(
                text = editor.currentPageText,
                selection = TextRange(targetOffset),
            )
        }
    }

    // Async multi-page search across all pages.
    LaunchedEffect(showFindBar, findQuery, caseSensitive, regexSearch, wholeWord, editor.externalSyncVersion, searchVersion) {
        if (!showFindBar || findQuery.isEmpty()) {
            searchMatches = emptyList()
            activeMatchIndex = -1
            isSearching = false
            return@LaunchedEffect
        }
        delay(180)
        isSearching = true
        val found = withContext(Dispatchers.Default) {
            onSearchAllPages(findQuery, caseSensitive, regexSearch, wholeWord)
        }
        searchMatches = found
        activeMatchIndex = if (found.isEmpty()) -1 else activeMatchIndex.coerceIn(0, found.lastIndex)
        isSearching = false
    }

    val pageMatchRanges by remember(searchMatches, editor.currentPageIndex) {
        derivedStateOf {
            searchMatches.asSequence()
                .filter { it.pageIndex == editor.currentPageIndex && it.endInPage > it.startInPage }
                .map { it.startInPage until it.endInPage }
                .toList()
        }
    }
    val activeMatch = searchMatches.getOrNull(activeMatchIndex)
    val activeMatchRange = remember(activeMatch, editor.currentPageIndex) {
        if (activeMatch != null && activeMatch.pageIndex == editor.currentPageIndex && activeMatch.endInPage > activeMatch.startInPage) {
            activeMatch.startInPage until activeMatch.endInPage
        } else {
            null
        }
    }

    val navigateToMatch: (Int) -> Unit = { idx ->
        if (searchMatches.isNotEmpty()) {
            val wrapped = ((idx % searchMatches.size) + searchMatches.size) % searchMatches.size
            activeMatchIndex = wrapped
            val m = searchMatches[wrapped]
            onRecordCursorJump(tfv.selection.end)
            if (m.pageIndex != editor.currentPageIndex) {
                onSwitchPage(m.pageIndex)
            }
            if (!editor.isSmoothMode) {
                tfv = tfv.copy(selection = TextRange(m.startInPage.coerceIn(0, tfv.text.length)))
            } else {
                onJumpToLine(m.globalLine)
            }
        }
    }

    val completionPrefix by remember(tfv.text, tfv.selection.end, prefs.codeCompletion, editor.isSmoothMode) {
        derivedStateOf {
            if (!prefs.codeCompletion || editor.readOnly || editor.isSmoothMode) ""
            else PagedTextDocument.extractWordPrefix(tfv.text, tfv.selection.end)
        }
    }
    val completionCandidates by remember(completionPrefix, effectiveSyntax, tfv.text) {
        derivedStateOf {
            if (completionPrefix.length < 2) emptyList()
            else PagedTextDocument.extractCompletionCandidates(tfv.text, completionPrefix, effectiveSyntax, limit = 8)
        }
    }

    val applyCompletion: (String) -> Unit = { word ->
        val end = tfv.selection.end.coerceIn(0, tfv.text.length)
        val start = (end - completionPrefix.length).coerceIn(0, end)
        val updatedText = tfv.text.replaceRange(start, end, word)
        val nextCursor = start + word.length
        onPageTextChange(updatedText, end, nextCursor)
        tfv = TextFieldValue(updatedText, TextRange(nextCursor))
    }

    val doubleConfirmMsg = stringResource(R.string.fm_editor_exit_again)
    val requestCloseCurrent: () -> Unit = {
        if (editor.isDirty) {
            pendingCloseTabId = editor.tabId
            showUnsavedDialog = true
        } else if (prefs.doubleConfirmExit) {
            val now = System.currentTimeMillis()
            if (now - lastBackPressMs < 1800L) {
                onClose()
            } else {
                lastBackPressMs = now
                onShowToast(doubleConfirmMsg)
            }
        } else {
            onClose()
        }
    }

    val cursorLineCol by remember(editor.currentPageStartLine, tfv.text, tfv.selection.end, editor.isSmoothMode) {
        derivedStateOf {
            if (editor.isSmoothMode) {
                "${editor.currentPageStartLine}:1"
            } else {
                val end = tfv.selection.end.coerceIn(0, tfv.text.length)
                var lineOff = 0
                var lastNl = -1
                var i = 0
                while (i < end) {
                    val nl = tfv.text.indexOf('\n', i)
                    if (nl < 0 || nl >= end) break
                    lineOff++
                    lastNl = nl
                    i = nl + 1
                }
                "${editor.currentPageStartLine + lineOff}:${end - lastNl}"
            }
        }
    }

    val verticalScroll = rememberScrollState()
    val horizontalScroll = rememberScrollState()
    val smoothListState = rememberLazyListState()

    val runTool: (EditorToolAction) -> Unit = { action ->
        showToolsMenu = false
        val src = if (editor.isSmoothMode) editor.currentPageText else tfv.text
        val cur = tfv.selection.end.coerceIn(0, src.length)
        val applyEdit: (String, Int) -> Unit = { updated, nextCur ->
            if (!editor.readOnly) {
                onPageTextChange(updated, cur, nextCur)
                tfv = TextFieldValue(updated, TextRange(nextCur.coerceIn(0, updated.length)))
            }
        }
        when (action) {
            EditorToolAction.SELECT_ALL -> {
                if (!editor.isSmoothMode) tfv = tfv.copy(selection = TextRange(0, tfv.text.length))
            }
            EditorToolAction.COPY_ALL -> onCopyAll(src)
            EditorToolAction.FORMAT_JSON -> applyEdit(PagedTextDocument.formatJson(src, tabString), 0)
            EditorToolAction.MINIFY_JSON -> applyEdit(PagedTextDocument.minifyJson(src), 0)
            EditorToolAction.FORMAT_XML -> applyEdit(PagedTextDocument.formatXml(src, tabString), 0)
            EditorToolAction.DUPLICATE_LINE -> {
                val (u, c) = PagedTextDocument.duplicateCurrentLine(src, cur)
                applyEdit(u, c)
            }
            EditorToolAction.DELETE_LINE -> {
                val (u, c) = PagedTextDocument.deleteCurrentLine(src, cur)
                applyEdit(u, c)
            }
            EditorToolAction.TOGGLE_COMMENT -> {
                val (u, c) = PagedTextDocument.toggleLineComment(src, cur, effectiveSyntax)
                applyEdit(u, c)
            }
            EditorToolAction.SORT_LINES -> applyEdit(PagedTextDocument.sortLines(src), 0)
            EditorToolAction.REMOVE_DUPLICATES -> applyEdit(PagedTextDocument.removeDuplicateLines(src), 0)
            EditorToolAction.REMOVE_EMPTY -> applyEdit(PagedTextDocument.removeEmptyLines(src), 0)
            EditorToolAction.TRIM_TRAILING -> applyEdit(PagedTextDocument.trimTrailingSpaces(src), cur)
            EditorToolAction.UPPERCASE -> {
                if (!editor.isSmoothMode && !tfv.selection.collapsed) {
                    val s = tfv.selection.min
                    val e = tfv.selection.max
                    applyEdit(src.replaceRange(s, e, src.substring(s, e).uppercase(Locale.ROOT)), e)
                } else applyEdit(src.uppercase(Locale.ROOT), cur)
            }
            EditorToolAction.LOWERCASE -> {
                if (!editor.isSmoothMode && !tfv.selection.collapsed) {
                    val s = tfv.selection.min
                    val e = tfv.selection.max
                    applyEdit(src.replaceRange(s, e, src.substring(s, e).lowercase(Locale.ROOT)), e)
                } else applyEdit(src.lowercase(Locale.ROOT), cur)
            }
            EditorToolAction.INSERT_TIMESTAMP -> {
                val ts = PagedTextDocument.formattedTimestamp()
                val s = if (editor.isSmoothMode) 0 else tfv.selection.min
                val e = if (editor.isSmoothMode) 0 else tfv.selection.max
                applyEdit(src.replaceRange(s, e, ts), s + ts.length)
            }
            EditorToolAction.JUMP_TOP -> {
                onRecordCursorJump(cur)
                onJumpToLine(1)
                scope.launch {
                    verticalScroll.scrollTo(0)
                    smoothListState.scrollToItem(0)
                }
            }
            EditorToolAction.JUMP_BOTTOM -> {
                onRecordCursorJump(cur)
                onJumpToLine(editor.totalLineCount)
                scope.launch {
                    verticalScroll.scrollTo(verticalScroll.maxValue)
                }
            }
        }
    }

    LaunchedEffect(zoomHudToken) {
        if (zoomHudToken > 0) {
            zoomHudVisible = true
            delay(1100)
            zoomHudVisible = false
        }
    }

    val bottomInsets = WindowInsets.ime.union(WindowInsets.navigationBars).union(WindowInsets.captionBar)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF151515))
            .padding(top = topPadding)
            .windowInsetsPadding(bottomInsets),
    ) {
        Column(modifier = Modifier.fillMaxSize().background(Color(0xFF292929))) {
            // Top Toolbar matching MT Manager
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFF151515))
                    .padding(horizontal = 4.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Menu,
                    contentDescription = stringResource(R.string.fm_editor_tabs),
                    tint = Color(0xFFE6EDF3),
                    modifier = Modifier
                        .size(38.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { showDrawer = true }
                        .padding(8.dp),
                )
                Spacer(Modifier.weight(1f))
                if (!editor.readOnly) {
                    Icon(
                        imageVector = Icons.Rounded.History,
                        contentDescription = stringResource(R.string.fm_editor_undo),
                        tint = if (editor.canUndo) Color(0xFFE6EDF3) else Color(0xFF5A5E66),
                        modifier = Modifier
                            .size(36.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .clickable(enabled = editor.canUndo, onClick = onUndo)
                            .padding(7.dp),
                    )
                    Icon(
                        imageVector = Icons.Rounded.RestartAlt,
                        contentDescription = stringResource(R.string.fm_editor_redo),
                        tint = if (editor.canRedo) Color(0xFFE6EDF3) else Color(0xFF5A5E66),
                        modifier = Modifier
                            .size(36.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .clickable(enabled = editor.canRedo, onClick = onRedo)
                            .padding(7.dp),
                    )
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (editor.isDirty) theme.accentColor else Color.Transparent)
                            .clickable(enabled = !editor.isSaving && !editor.isDiskPagedReadOnly, onClick = onSave),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (editor.isSaving) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = Color.White)
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.Save,
                                contentDescription = stringResource(R.string.fm_editor_save),
                                tint = if (editor.isDirty) Color.White else Color(0xFFE6EDF3),
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                    Box {
                        Icon(
                            imageVector = Icons.Rounded.Edit,
                            contentDescription = stringResource(R.string.fm_editor_tools),
                            tint = Color(0xFFE6EDF3),
                            modifier = Modifier
                                .size(36.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { showToolsMenu = true }
                                .padding(7.dp),
                        )
                        DropdownMenu(
                            expanded = showToolsMenu,
                            onDismissRequest = { showToolsMenu = false },
                            containerColor = Color(0xFF2B2B2B),
                            shape = RoundedCornerShape(4.dp),
                        ) {
                            if (!editor.isSmoothMode) {
                                EditorMenuItem(stringResource(R.string.fm_editor_tool_select_all)) { runTool(EditorToolAction.SELECT_ALL) }
                            }
                            EditorMenuItem(stringResource(R.string.fm_editor_tool_copy_all)) { runTool(EditorToolAction.COPY_ALL) }
                            EditorMenuItem(stringResource(R.string.fm_editor_tool_format_json)) { runTool(EditorToolAction.FORMAT_JSON) }
                            EditorMenuItem(stringResource(R.string.fm_editor_tool_minify_json)) { runTool(EditorToolAction.MINIFY_JSON) }
                            EditorMenuItem(stringResource(R.string.fm_editor_tool_format_xml)) { runTool(EditorToolAction.FORMAT_XML) }
                            EditorMenuItem(stringResource(R.string.fm_editor_tool_duplicate_line)) { runTool(EditorToolAction.DUPLICATE_LINE) }
                            EditorMenuItem(stringResource(R.string.fm_editor_tool_delete_line)) { runTool(EditorToolAction.DELETE_LINE) }
                            EditorMenuItem(stringResource(R.string.fm_editor_tool_toggle_comment)) { runTool(EditorToolAction.TOGGLE_COMMENT) }
                            EditorMenuItem(stringResource(R.string.fm_editor_tool_sort_lines)) { runTool(EditorToolAction.SORT_LINES) }
                            EditorMenuItem(stringResource(R.string.fm_editor_tool_dedupe_lines)) { runTool(EditorToolAction.REMOVE_DUPLICATES) }
                            EditorMenuItem(stringResource(R.string.fm_editor_tool_remove_empty)) { runTool(EditorToolAction.REMOVE_EMPTY) }
                            EditorMenuItem(stringResource(R.string.fm_editor_tool_trim_spaces)) { runTool(EditorToolAction.TRIM_TRAILING) }
                            EditorMenuItem(stringResource(R.string.fm_editor_tool_uppercase)) { runTool(EditorToolAction.UPPERCASE) }
                            EditorMenuItem(stringResource(R.string.fm_editor_tool_lowercase)) { runTool(EditorToolAction.LOWERCASE) }
                            EditorMenuItem(stringResource(R.string.fm_editor_tool_timestamp)) { runTool(EditorToolAction.INSERT_TIMESTAMP) }
                            EditorMenuItem(stringResource(R.string.fm_editor_jump_top)) { runTool(EditorToolAction.JUMP_TOP) }
                            EditorMenuItem(stringResource(R.string.fm_editor_jump_bottom)) { runTool(EditorToolAction.JUMP_BOTTOM) }
                        }
                    }
                }
                Box {
                    Icon(
                        imageVector = Icons.Rounded.MoreVert,
                        contentDescription = stringResource(R.string.fm_editor_prefs),
                        tint = Color(0xFFE6EDF3),
                        modifier = Modifier
                            .size(38.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { showOverflowMenu = true }
                            .padding(8.dp),
                    )
                    DropdownMenu(
                        expanded = showOverflowMenu,
                        onDismissRequest = { showOverflowMenu = false },
                        containerColor = Color(0xFF2B2B2B),
                        shape = RoundedCornerShape(4.dp),
                    ) {
                        EditorMenuItem(stringResource(R.string.fm_editor_file_menu)) {
                            showOverflowMenu = false
                            showFileMenuDialog = true
                        }
                        EditorMenuItem(stringResource(R.string.fm_editor_search)) {
                            showOverflowMenu = false
                            showFindBar = !showFindBar
                        }
                        EditorMenuItem(stringResource(R.string.fm_editor_syntax)) {
                            showOverflowMenu = false
                            showSyntaxDialog = true
                        }
                        EditorMenuItem(
                            label = stringResource(R.string.fm_editor_prev_pos),
                            enabled = editor.canGoPrevPosition,
                        ) {
                            showOverflowMenu = false
                            onPrevPosition()
                        }
                        EditorMenuItem(
                            label = stringResource(R.string.fm_editor_next_pos),
                            enabled = editor.canGoNextPosition,
                        ) {
                            showOverflowMenu = false
                            onNextPosition()
                        }
                        EditorMenuItem(stringResource(R.string.fm_editor_goto_line)) {
                            showOverflowMenu = false
                            showGotoDialog = true
                        }
                        EditorCheckMenuItem(stringResource(R.string.fm_editor_wrap), prefs.wordWrap, theme.accentColor) {
                            onUpdatePrefs { it.copy(wordWrap = !it.wordWrap) }
                        }
                        EditorCheckMenuItem(stringResource(R.string.fm_editor_readonly_mode), editor.readOnly, theme.accentColor) {
                            showOverflowMenu = false
                            onToggleReadOnly()
                        }
                        EditorCheckMenuItem(stringResource(R.string.fm_editor_smooth_mode), editor.isSmoothMode, theme.accentColor) {
                            showOverflowMenu = false
                            onToggleSmoothMode()
                        }
                        EditorCheckMenuItem(stringResource(R.string.fm_editor_code_completion), prefs.codeCompletion, theme.accentColor) {
                            onUpdatePrefs { it.copy(codeCompletion = !it.codeCompletion) }
                        }
                        HorizontalDivider(thickness = 0.5.dp, color = Color.White.copy(alpha = 0.1f))
                        EditorMenuItem(stringResource(R.string.fm_editor_prefs)) {
                            showOverflowMenu = false
                            onSetPreferencesOpen(true)
                        }
                        EditorMenuItem(stringResource(R.string.fm_editor_close_file)) {
                            showOverflowMenu = false
                            requestCloseCurrent()
                        }
                    }
                }
            }

            // Sub-header info bar (filename + status chips + cursor:col + lineEnding + encoding)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFF151515))
                    .padding(horizontal = 12.dp, vertical = 3.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = (if (editor.isDirty) "* " else "") + editor.title,
                    color = Color(0xFFE6EDF3),
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                if (editor.readOnly) {
                    StatusChip(stringResource(R.string.fm_editor_chip_ro), Color(0xFFFFB74D))
                }
                if (editor.isSmoothMode) {
                    StatusChip(stringResource(R.string.fm_editor_chip_smooth), Color(0xFF64B5F6))
                }
                Text(cursorLineCol, color = Color(0xFFCFD4DC), fontSize = 11.5.sp, fontFamily = FontFamily.Monospace)
                Text(
                    text = editor.lineEnding.label,
                    color = Color(0xFF9EA4AE),
                    fontSize = 11.sp,
                    fontFamily = FontFamily.Monospace,
                    modifier = Modifier.clickable(enabled = !editor.readOnly) { showLineEndingDialog = true },
                )
                val encLabel = if (editor.isAxmlDecoded) "AXML" else editor.encoding
                Text(
                    text = encLabel,
                    color = Color(0xFFCFD4DC),
                    fontSize = 11.5.sp,
                    fontFamily = FontFamily.Monospace,
                    modifier = Modifier.clickable(enabled = editor.archivePath == null && !editor.isAxmlDecoded) {
                        showEncodingDialog = true
                    },
                )
                if (editor.pageCount > 1) {
                    Text(
                        text = "P${editor.currentPageIndex + 1}/${editor.pageCount}",
                        color = theme.accentColor,
                        fontSize = 11.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier
                            .clip(RoundedCornerShape(4.dp))
                            .background(theme.accentColor.copy(alpha = 0.16f))
                            .clickable { showJumpPageDialog = true }
                            .padding(horizontal = 5.dp, vertical = 1.dp),
                    )
                }
            }

            // External modification banner
            if (editor.externalModifiedPrompt) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color(0xFF4A3512))
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = stringResource(R.string.fm_editor_modified_banner),
                        color = Color(0xFFFFD54F),
                        fontSize = 12.sp,
                        modifier = Modifier.weight(1f),
                    )
                    EditorPill(stringResource(R.string.fm_editor_reload), true, Color(0xFFFFD54F)) {
                        onReload()
                    }
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = stringResource(R.string.close),
                        tint = Color(0xFFFFD54F),
                        modifier = Modifier.size(18.dp).clickable(onClick = onDismissExternalModified),
                    )
                }
            }

            // Multi-page switcher bar
            if (editor.pageCount > 1) {
                val pageLines = remember(editor.currentPageText) { PagedTextDocument.countNewlines(editor.currentPageText) }
                val endLine = editor.currentPageStartLine + pageLines
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color(0xFF1F2329))
                        .padding(horizontal = 6.dp, vertical = 3.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                        contentDescription = stringResource(R.string.fm_hex_prev_page),
                        tint = if (editor.currentPageIndex > 0) Color(0xFFE6EDF3) else Color(0xFF555B63),
                        modifier = Modifier
                            .size(28.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .clickable(enabled = editor.currentPageIndex > 0) {
                                onSwitchPage(editor.currentPageIndex - 1)
                            }
                            .padding(3.dp),
                    )
                    Text(
                        text = stringResource(
                            R.string.fm_editor_page_info,
                            editor.currentPageIndex + 1,
                            editor.pageCount,
                            editor.currentPageStartLine,
                            endLine,
                            FileSystemEngine.formatFileSize(editor.totalFileBytes),
                        ),
                        color = Color(0xFFD0D5DC),
                        fontSize = 11.sp,
                        fontFamily = FontFamily.Monospace,
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .clickable { showJumpPageDialog = true }
                            .padding(horizontal = 8.dp, vertical = 2.dp),
                    )
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                        contentDescription = stringResource(R.string.fm_hex_next_page),
                        tint = if (editor.currentPageIndex < editor.pageCount - 1) Color(0xFFE6EDF3) else Color(0xFF555B63),
                        modifier = Modifier
                            .size(28.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .clickable(enabled = editor.currentPageIndex < editor.pageCount - 1) {
                                onSwitchPage(editor.currentPageIndex + 1)
                            }
                            .padding(3.dp),
                    )
                }
            }

            // Upgraded Search & Replace Bar
            if (showFindBar) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color(0xFF1C2128))
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        val findState = rememberControlledTextFieldState(findQuery) { findQuery = it }
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(6.dp))
                                .background(Color(0xFF292929))
                                .border(0.6.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(6.dp))
                                .padding(horizontal = 8.dp, vertical = 6.dp),
                        ) {
                            BasicTextField(
                                state = findState,
                                lineLimits = androidx.compose.foundation.text.input.TextFieldLineLimits.SingleLine,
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
                        if (isSearching) {
                            CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 1.5.dp, color = theme.accentColor)
                        } else {
                            val counterText = if (searchMatches.isEmpty()) "0/0" else "${activeMatchIndex + 1}/${searchMatches.size}"
                            Text(counterText, color = Color(0xFF9EA4AE), fontSize = 10.5.sp, fontFamily = FontFamily.Monospace)
                        }
                        Icon(
                            imageVector = Icons.Rounded.KeyboardArrowUp,
                            contentDescription = null,
                            tint = if (searchMatches.isNotEmpty()) Color(0xFFE6EDF3) else Color(0xFF555B63),
                            modifier = Modifier.size(26.dp).clickable(enabled = searchMatches.isNotEmpty()) {
                                navigateToMatch(activeMatchIndex - 1)
                            }.padding(2.dp),
                        )
                        Icon(
                            imageVector = Icons.Rounded.KeyboardArrowDown,
                            contentDescription = null,
                            tint = if (searchMatches.isNotEmpty()) Color(0xFFE6EDF3) else Color(0xFF555B63),
                            modifier = Modifier.size(26.dp).clickable(enabled = searchMatches.isNotEmpty()) {
                                navigateToMatch(activeMatchIndex + 1)
                            }.padding(2.dp),
                        )
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = stringResource(R.string.close),
                            tint = Color(0xFF8B949E),
                            modifier = Modifier.size(22.dp).clickable { showFindBar = false }.padding(2.dp),
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        EditorPill(stringResource(R.string.fm_editor_case_sensitive), caseSensitive, theme.accentColor) {
                            caseSensitive = !caseSensitive
                        }
                        EditorPill(".*", regexSearch, theme.accentColor) { regexSearch = !regexSearch }
                        EditorPill("\\b", wholeWord, theme.accentColor) { wholeWord = !wholeWord }
                        Spacer(Modifier.weight(1f))
                        if (!editor.readOnly) {
                            EditorPill(stringResource(R.string.fm_editor_replace), showReplaceRow, theme.accentColor) {
                                showReplaceRow = !showReplaceRow
                            }
                        }
                    }
                    if (showReplaceRow && !editor.readOnly) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            val repState = rememberControlledTextFieldState(replaceQuery) { replaceQuery = it }
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(Color(0xFF292929))
                                    .border(0.6.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(6.dp))
                                    .padding(horizontal = 8.dp, vertical = 6.dp),
                            ) {
                                BasicTextField(
                                    state = repState,
                                    lineLimits = androidx.compose.foundation.text.input.TextFieldLineLimits.SingleLine,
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
                                val target = searchMatches.getOrNull(activeMatchIndex) ?: searchMatches.firstOrNull()
                                if (target != null) {
                                    onReplaceSingleMatch(target, replaceQuery)
                                    searchVersion++
                                }
                            }
                            EditorPill(stringResource(R.string.fm_editor_replace_all), false, theme.accentColor) {
                                if (findQuery.isNotEmpty()) {
                                    onReplaceAllMatches(findQuery, replaceQuery, caseSensitive, regexSearch, wholeWord)
                                    searchVersion++
                                }
                            }
                        }
                    }
                }
            }

            HorizontalDivider(thickness = 0.5.dp, color = Color.White.copy(alpha = 0.1f))

            // Main Editor Viewport with Pinch-to-Zoom wrapper
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .background(Color(0xFF292929))
                    .pointerInput(prefs.pinchToZoom) {
                        if (!prefs.pinchToZoom) return@pointerInput
                        awaitEachGesture {
                            awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                            var pinchSize = prefs.fontSizeSp
                            var pinching = false
                            while (true) {
                                val event = awaitPointerEvent(PointerEventPass.Initial)
                                val pressedCount = event.changes.count { it.pressed }
                                if (pressedCount >= 2) {
                                    pinching = true
                                    val zoom = event.calculateZoom()
                                    if (zoom != 1f) {
                                        pinchSize = (pinchSize * zoom).coerceIn(6f, 32f)
                                        onUpdatePrefs { it.copy(fontSizeSp = pinchSize) }
                                        zoomHudToken++
                                        event.changes.forEach { it.consume() }
                                    }
                                } else if (pressedCount == 0) {
                                    break
                                } else if (pinching) {
                                    break
                                }
                            }
                        }
                    },
            ) {
                if (editor.isSmoothMode) {
                    SmoothVirtualizedEditorViewport(
                        editor = editor,
                        prefs = prefs,
                        effectiveSyntax = effectiveSyntax,
                        fontFamily = fontFamily,
                        pageMatchRanges = pageMatchRanges,
                        activeMatchRange = activeMatchRange,
                        listState = smoothListState,
                        accentColor = theme.accentColor,
                        onTapSegment = { seg ->
                            if (!editor.readOnly) editingSegment = seg
                        },
                    )
                } else {
                    NormalRichEditorViewport(
                        editor = editor,
                        prefs = prefs,
                        effectiveSyntax = effectiveSyntax,
                        fontFamily = fontFamily,
                        tfv = tfv,
                        onTfvChange = { incoming ->
                            val prevText = tfv.text
                            val prevCursor = tfv.selection.end
                            val nextCursor = incoming.selection.end
                            var finalValue = incoming
                            if (!editor.readOnly && incoming.text.length == prevText.length + 1 && nextCursor > 0 && incoming.text[nextCursor - 1] == '\n') {
                                if (prefs.codeCompletion && prefs.applyCompletionOnEnter && completionCandidates.isNotEmpty() && completionPrefix.length >= 2) {
                                    val choice = completionCandidates.first()
                                    val baseEnd = (nextCursor - 1).coerceIn(0, prevText.length)
                                    val baseStart = (baseEnd - completionPrefix.length).coerceIn(0, baseEnd)
                                    val applied = prevText.replaceRange(baseStart, baseEnd, choice)
                                    finalValue = TextFieldValue(applied, TextRange(baseStart + choice.length))
                                } else if (prefs.autoIndent) {
                                    val indent = PagedTextDocument.autoIndentForNewline(
                                        incoming.text.substring(0, nextCursor - 1),
                                        tabString,
                                    )
                                    if (indent.isNotEmpty()) {
                                        val withIndent = incoming.text.replaceRange(nextCursor, nextCursor, indent)
                                        finalValue = TextFieldValue(withIndent, TextRange(nextCursor + indent.length))
                                    }
                                }
                            }
                            tfv = finalValue
                            if (finalValue.text != prevText) {
                                onPageTextChange(finalValue.text, prevCursor, finalValue.selection.end)
                            }
                        },
                        pageMatchRanges = pageMatchRanges,
                        activeMatchRange = activeMatchRange,
                        verticalScroll = verticalScroll,
                        horizontalScroll = horizontalScroll,
                        accentColor = theme.accentColor,
                        densityPx = density.density,
                    )
                }

                // Floating Zoom HUD Pill
                androidx.compose.animation.AnimatedVisibility(
                    visible = zoomHudVisible,
                    enter = fadeIn(),
                    exit = fadeOut(),
                    modifier = Modifier.align(Alignment.TopCenter).padding(top = 12.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(16.dp))
                            .background(Color.Black.copy(alpha = 0.78f))
                            .padding(horizontal = 12.dp, vertical = 5.dp),
                    ) {
                        Text(
                            text = "${String.format(Locale.ROOT, "%.1f", prefs.fontSizeSp)} sp",
                            color = Color.White,
                            fontSize = 12.sp,
                            fontFamily = FontFamily.Monospace,
                        )
                    }
                }
            }

            // Code Completion Strip
            if (completionCandidates.isNotEmpty() && !editor.readOnly && !editor.isSmoothMode) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color(0xFF20252C))
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 6.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    completionCandidates.forEach { candidate ->
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(Color(0xFF313844))
                                .clickable { applyCompletion(candidate) }
                                .padding(horizontal = 10.dp, vertical = 4.dp),
                        ) {
                            Text(candidate, color = Color(0xFFE8BF6A), fontSize = 12.sp, fontFamily = FontFamily.Monospace)
                        }
                    }
                }
            }

            // Bottom Customizable Function / Symbol Bar
            if (prefs.showFunctionBar && !editor.readOnly) {
                HorizontalDivider(thickness = 0.5.dp, color = Color.White.copy(alpha = 0.08f))
                val symbols = remember(prefs.functionBarSymbols) {
                    prefs.functionBarSymbols.split(Regex("\\s+")).filter { it.isNotEmpty() }
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color(0xFF303030))
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 4.dp, vertical = 3.dp),
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    symbols.forEach { sym ->
                        val insertText = if (sym == "→") tabString else sym
                        Box(
                            modifier = Modifier
                                .size(width = 42.dp, height = 38.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .clickable {
                                    if (!editor.isSmoothMode) {
                                        val s = tfv.selection.min.coerceIn(0, tfv.text.length)
                                        val e = tfv.selection.max.coerceIn(s, tfv.text.length)
                                        val updated = tfv.text.replaceRange(s, e, insertText)
                                        val next = s + insertText.length
                                        tfv = TextFieldValue(updated, TextRange(next))
                                        onPageTextChange(updated, s, next)
                                    } else {
                                        onShowToast(insertText)
                                    }
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = sym,
                                color = Color(0xFFE6EDF3),
                                fontSize = 14.sp,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Medium,
                            )
                        }
                    }
                }
            }
        }

        // Slide-over Open Files Tab Drawer matching MT Manager
        AnimatedVisibility(
            visible = showDrawer,
            enter = fadeIn(),
            exit = fadeOut(),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.5f))
                    .clickable { showDrawer = false },
            )
        }
        AnimatedVisibility(
            visible = showDrawer,
            enter = slideInHorizontally(initialOffsetX = { -it }),
            exit = slideOutHorizontally(targetOffsetX = { -it }),
        ) {
            Column(
                modifier = Modifier
                    .width(276.dp)
                    .fillMaxHeight()
                    .background(Color(0xFF2B2B2B)),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color(0xFF232323))
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(R.string.fm_editor_title),
                        color = Color(0xFFE6EDF3),
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.weight(1f),
                    )
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = stringResource(R.string.fm_editor_new_file),
                        tint = Color(0xFFE6EDF3),
                        modifier = Modifier
                            .size(34.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .clickable {
                                showDrawer = false
                                onOpenNewBlank()
                            }
                            .padding(6.dp),
                    )
                    Icon(
                        imageVector = Icons.Rounded.DeleteSweep,
                        contentDescription = stringResource(R.string.fm_editor_close_all),
                        tint = Color(0xFFE6EDF3),
                        modifier = Modifier
                            .size(34.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .clickable {
                                showDrawer = false
                                onCloseAllTabs()
                            }
                            .padding(6.dp),
                    )
                }
                HorizontalDivider(thickness = 0.5.dp, color = Color.White.copy(alpha = 0.08f))
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                ) {
                    openTabs.forEach { tab ->
                        val active = tab.tabId == editor.tabId
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(if (active) theme.accentColor.copy(alpha = 0.2f) else Color.Transparent)
                                .clickable {
                                    showDrawer = false
                                    onSwitchTab(tab.tabId)
                                }
                                .padding(start = 12.dp, end = 6.dp, top = 10.dp, bottom = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Edit,
                                contentDescription = null,
                                tint = if (active) theme.accentColor else Color(0xFF9EA4AE),
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = (if (tab.isDirty) "* " else "") + tab.title,
                                    color = if (active) theme.accentColor else Color(0xFFE6EDF3),
                                    fontSize = 13.5.sp,
                                    fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = tab.sourcePath,
                                    color = Color(0xFF8C929C),
                                    fontSize = 10.5.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = stringResource(R.string.fm_editor_close_file),
                                tint = Color(0xFF8C929C),
                                modifier = Modifier
                                    .size(28.dp)
                                    .clip(RoundedCornerShape(6.dp))
                                    .clickable {
                                        if (tab.isDirty) {
                                            pendingCloseTabId = tab.tabId
                                            showUnsavedDialog = true
                                        } else {
                                            onCloseTab(tab.tabId)
                                        }
                                    }
                                    .padding(6.dp),
                            )
                        }
                    }
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(10.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(theme.accentColor)
                        .clickable {
                            showDrawer = false
                            onMinimize()
                        }
                        .padding(vertical = 11.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = stringResource(R.string.fm_editor_minimize).uppercase(Locale.ROOT),
                        color = Color.White,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 0.6.sp,
                    )
                }
            }
        }
    }

    // Inline Block Editor Dialog for Smooth Mode
    editingSegment?.let { seg ->
        var segText by remember(seg) { mutableStateOf(seg.text) }
        val segState = rememberControlledTextFieldState(segText) { segText = it }
        FmAlertDialog(
            theme = theme,
            onDismissRequest = { editingSegment = null },
            title = {
                Text(
                    text = stringResource(R.string.fm_editor_edit_line, seg.globalLineNumber),
                    fontSize = 15.sp,
                )
            },
            text = {
                EditorDialogTextBox(segState, theme, singleLine = false)
            },
            confirmButton = {
                FmDialogTextButton(stringResource(android.R.string.ok), theme.accentColor) {
                    onReplaceSmoothRange(seg.charStartInPage, seg.charEndInPage, segText)
                    editingSegment = null
                }
            },
            dismissButton = {
                FmDialogTextButton(stringResource(R.string.cancel), theme.onSurfaceVariant) { editingSegment = null }
            },
        )
    }

    // File submenu dialog
    if (showFileMenuDialog) {
        FmAlertDialog(
            theme = theme,
            onDismissRequest = { showFileMenuDialog = false },
            title = { Text(stringResource(R.string.fm_editor_file_menu)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    if (!editor.readOnly && !editor.isDiskPagedReadOnly) {
                        DialogMenuRow(stringResource(R.string.fm_editor_save)) {
                            showFileMenuDialog = false
                            onSave()
                        }
                    }
                    if (!editor.isAxmlDecoded && !editor.isDiskPagedReadOnly) {
                        DialogMenuRow(stringResource(R.string.fm_editor_save_as)) {
                            showFileMenuDialog = false
                            showSaveAsDialog = true
                        }
                    }
                    if (editor.archivePath == null) {
                        DialogMenuRow(stringResource(R.string.fm_editor_reload)) {
                            showFileMenuDialog = false
                            onReload()
                        }
                        if (!editor.isAxmlDecoded) {
                            DialogMenuRow("${stringResource(R.string.fm_editor_encoding)}: ${editor.encoding}") {
                                showFileMenuDialog = false
                                showEncodingDialog = true
                            }
                        }
                    }
                    DialogMenuRow("${stringResource(R.string.fm_editor_line_ending)}: ${editor.lineEnding.label}") {
                        showFileMenuDialog = false
                        showLineEndingDialog = true
                    }
                    DialogMenuRow(stringResource(R.string.fm_editor_stats)) {
                        showFileMenuDialog = false
                        showStatsDialog = true
                    }
                    if (editor.archivePath == null) {
                        DialogMenuRow(stringResource(R.string.fm_share)) {
                            showFileMenuDialog = false
                            onShareFile()
                        }
                        DialogMenuRow(stringResource(R.string.fm_open_system)) {
                            showFileMenuDialog = false
                            onOpenExternal()
                        }
                    }
                }
            },
            confirmButton = {
                FmDialogTextButton(stringResource(R.string.close), theme.accentColor) { showFileMenuDialog = false }
            },
        )
    }

    if (showEncodingDialog) {
        FmAlertDialog(
            theme = theme,
            onDismissRequest = { showEncodingDialog = false },
            title = { Text(stringResource(R.string.fm_editor_encoding)) },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    EditorEncodings.forEach { enc ->
                        RadioChoiceRow(enc, editor.encoding.equals(enc, ignoreCase = true), theme.accentColor) {
                            showEncodingDialog = false
                            onEncodingChange(enc)
                        }
                    }
                }
            },
            confirmButton = {
                FmDialogTextButton(stringResource(R.string.close), theme.accentColor) { showEncodingDialog = false }
            },
        )
    }

    if (showLineEndingDialog) {
        FmAlertDialog(
            theme = theme,
            onDismissRequest = { showLineEndingDialog = false },
            title = { Text(stringResource(R.string.fm_editor_line_ending)) },
            text = {
                Column {
                    EditorLineEnding.entries.forEach { le ->
                        RadioChoiceRow(le.label, editor.lineEnding == le, theme.accentColor) {
                            showLineEndingDialog = false
                            onLineEndingChange(le)
                        }
                    }
                }
            },
            confirmButton = {
                FmDialogTextButton(stringResource(R.string.close), theme.accentColor) { showLineEndingDialog = false }
            },
        )
    }

    if (showSyntaxDialog) {
        FmAlertDialog(
            theme = theme,
            onDismissRequest = { showSyntaxDialog = false },
            title = { Text(stringResource(R.string.fm_editor_syntax)) },
            text = {
                Column(modifier = Modifier.heightIn(max = 380.dp).verticalScroll(rememberScrollState())) {
                    EditorSyntaxMode.entries.forEach { mode ->
                        val label = if (mode == EditorSyntaxMode.AUTO) {
                            "${mode.label} (${effectiveSyntax.label})"
                        } else {
                            mode.label
                        }
                        RadioChoiceRow(label, editor.syntaxMode == mode, theme.accentColor) {
                            showSyntaxDialog = false
                            onSyntaxModeChange(mode)
                        }
                    }
                }
            },
            confirmButton = {
                FmDialogTextButton(stringResource(R.string.close), theme.accentColor) { showSyntaxDialog = false }
            },
        )
    }

    if (showStatsDialog) {
        val stats = remember(editor.externalSyncVersion, editor.totalCharCount, editor.totalLineCount) {
            onComputeStats()
        }
        FmAlertDialog(
            theme = theme,
            onDismissRequest = { showStatsDialog = false },
            title = { Text(stringResource(R.string.fm_editor_stats)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    StatLine(stringResource(R.string.fm_prop_path), editor.sourcePath)
                    StatLine(stringResource(R.string.fm_prop_size), FileSystemEngine.formatFileSize(stats.bytesEstimate))
                    StatLine(stringResource(R.string.fm_editor_stat_chars), stats.chars.toString())
                    StatLine(stringResource(R.string.fm_editor_stat_words), stats.words.toString())
                    StatLine(stringResource(R.string.fm_editor_stat_lines), stats.lines.toString())
                    StatLine(stringResource(R.string.fm_editor_stat_pages), stats.pages.toString())
                    StatLine(stringResource(R.string.fm_editor_encoding), editor.encoding)
                    StatLine(stringResource(R.string.fm_editor_line_ending), editor.lineEnding.label)
                    StatLine(stringResource(R.string.fm_editor_syntax), effectiveSyntax.label)
                }
            },
            confirmButton = {
                FmDialogTextButton(stringResource(R.string.close), theme.accentColor) { showStatsDialog = false }
            },
        )
    }

    if (showSaveAsDialog) {
        var pathInput by remember { mutableStateOf(editor.sourcePath) }
        val state = rememberControlledTextFieldState(pathInput) { pathInput = it }
        FmAlertDialog(
            theme = theme,
            onDismissRequest = { showSaveAsDialog = false },
            title = { Text(stringResource(R.string.fm_editor_save_as)) },
            text = { EditorDialogTextBox(state, theme, singleLine = true) },
            confirmButton = {
                FmDialogTextButton(stringResource(android.R.string.ok), theme.accentColor, enabled = pathInput.isNotBlank()) {
                    onSaveAs(pathInput.trim())
                    showSaveAsDialog = false
                }
            },
            dismissButton = {
                FmDialogTextButton(stringResource(R.string.cancel), theme.onSurfaceVariant) { showSaveAsDialog = false }
            },
        )
    }

    if (showGotoDialog) {
        var lineInput by remember { mutableStateOf("") }
        FmAlertDialog(
            theme = theme,
            onDismissRequest = { showGotoDialog = false },
            title = { Text("${stringResource(R.string.fm_editor_goto_line)} (1–${editor.totalLineCount})") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(theme.cardHighColor)
                            .border(0.6.dp, theme.borderColor, RoundedCornerShape(8.dp))
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                    ) {
                        BasicTextField(
                            value = lineInput,
                            onValueChange = { s -> lineInput = s.filter { it.isDigit() } },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            textStyle = TextStyle(color = theme.onSurface, fontFamily = FontFamily.Monospace, fontSize = 14.sp),
                            cursorBrush = SolidColor(theme.accentColor),
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        EditorPill(stringResource(R.string.fm_editor_jump_top), false, theme.accentColor) {
                            onRecordCursorJump(tfv.selection.end)
                            onJumpToLine(1)
                            showGotoDialog = false
                        }
                        EditorPill(stringResource(R.string.fm_editor_jump_bottom), false, theme.accentColor) {
                            onRecordCursorJump(tfv.selection.end)
                            onJumpToLine(editor.totalLineCount)
                            showGotoDialog = false
                        }
                    }
                }
            },
            confirmButton = {
                FmDialogTextButton(stringResource(android.R.string.ok), theme.accentColor) {
                    val target = lineInput.trim().toIntOrNull()
                    if (target != null) {
                        onRecordCursorJump(tfv.selection.end)
                        onJumpToLine(target.coerceIn(1, editor.totalLineCount))
                    }
                    showGotoDialog = false
                }
            },
            dismissButton = {
                FmDialogTextButton(stringResource(R.string.cancel), theme.onSurfaceVariant) { showGotoDialog = false }
            },
        )
    }

    if (showJumpPageDialog) {
        var pageInput by remember { mutableStateOf((editor.currentPageIndex + 1).toString()) }
        FmAlertDialog(
            theme = theme,
            onDismissRequest = { showJumpPageDialog = false },
            title = { Text("${stringResource(R.string.fm_editor_jump_page)} (1–${editor.pageCount})") },
            text = {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(theme.cardHighColor)
                        .border(0.6.dp, theme.borderColor, RoundedCornerShape(8.dp))
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                ) {
                    BasicTextField(
                        value = pageInput,
                        onValueChange = { s -> pageInput = s.filter { it.isDigit() } },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        textStyle = TextStyle(color = theme.onSurface, fontFamily = FontFamily.Monospace, fontSize = 14.sp),
                        cursorBrush = SolidColor(theme.accentColor),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            },
            confirmButton = {
                FmDialogTextButton(stringResource(android.R.string.ok), theme.accentColor) {
                    val target = pageInput.toIntOrNull()
                    if (target != null) {
                        onSwitchPage((target - 1).coerceIn(0, editor.pageCount - 1))
                    }
                    showJumpPageDialog = false
                }
            },
            dismissButton = {
                FmDialogTextButton(stringResource(R.string.cancel), theme.onSurfaceVariant) { showJumpPageDialog = false }
            },
        )
    }

    if (showUnsavedDialog) {
        FmAlertDialog(
            theme = theme,
            onDismissRequest = { showUnsavedDialog = false },
            title = { Text(stringResource(R.string.fm_editor_unsaved_title)) },
            text = { Text(stringResource(R.string.fm_editor_unsaved_msg)) },
            confirmButton = {
                FmDialogTextButton(stringResource(R.string.fm_editor_discard), theme.errorColor) {
                    val tabId = pendingCloseTabId
                    showUnsavedDialog = false
                    pendingCloseTabId = null
                    if (tabId != null) onCloseTab(tabId) else onClose()
                }
            },
            dismissButton = {
                FmDialogTextButton(stringResource(R.string.cancel), theme.accentColor) {
                    showUnsavedDialog = false
                    pendingCloseTabId = null
                }
            },
        )
    }
}

@Composable
private fun NormalRichEditorViewport(
    editor: TextEditorState,
    prefs: TextEditorPreferences,
    effectiveSyntax: EditorSyntaxMode,
    fontFamily: FontFamily,
    tfv: TextFieldValue,
    onTfvChange: (TextFieldValue) -> Unit,
    pageMatchRanges: List<IntRange>,
    activeMatchRange: IntRange?,
    verticalScroll: androidx.compose.foundation.ScrollState,
    horizontalScroll: androidx.compose.foundation.ScrollState,
    accentColor: Color,
    densityPx: Float,
) {
    var textLayoutResult by remember { mutableStateOf<TextLayoutResult?>(null) }
    val lineHeightSp = prefs.fontSizeSp * prefs.lineSpacingMultiplier

    val lineStartOffsets = remember(tfv.text) {
        val list = ArrayList<Int>(tfv.text.length / 40 + 16)
        list.add(0)
        for (i in tfv.text.indices) {
            if (tfv.text[i] == '\n') list.add(i + 1)
        }
        list
    }

    val gutterPaint = remember(prefs.fontSizeSp, densityPx) {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color(0xFF9E9E9E).toArgb()
            textSize = prefs.fontSizeSp * densityPx * 0.88f
            typeface = Typeface.MONOSPACE
            textAlign = Paint.Align.RIGHT
        }
    }
    val wrapArrowPaint = remember(prefs.fontSizeSp, densityPx) {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color(0xFF6B7280).toArgb()
            textSize = prefs.fontSizeSp * densityPx * 0.72f
            typeface = Typeface.MONOSPACE
            textAlign = Paint.Align.RIGHT
        }
    }
    val blankPaint = remember(prefs.fontSizeSp, densityPx) {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color(0x55A9B7C6).toArgb()
            textSize = prefs.fontSizeSp * densityPx * 0.8f
            typeface = Typeface.MONOSPACE
        }
    }

    val maxLineNumDigits = (editor.currentPageStartLine + lineStartOffsets.size).toString().length
    val gutterWidthDp = remember(maxLineNumDigits, prefs.fontSizeSp, prefs.showLineNumbers) {
        if (!prefs.showLineNumbers) 0.dp
        else maxOf(34.dp, ((maxLineNumDigits + 1.4f) * prefs.fontSizeSp * 0.62f).dp)
    }

    val visualTransformation = remember(
        effectiveSyntax,
        prefs.syntaxHighlight,
        prefs.showAsciiControlChars,
        prefs.showUnicodeControlChars,
        pageMatchRanges,
        activeMatchRange,
    ) {
        EditorSyntaxVisualTransformation(
            mode = effectiveSyntax,
            syntaxEnabled = prefs.syntaxHighlight,
            showAsciiControls = prefs.showAsciiControlChars,
            showUnicodeControls = prefs.showUnicodeControlChars,
            pageMatches = pageMatchRanges,
            activeMatchRange = activeMatchRange,
        )
    }

    // Jump vertically when Go-to-Line updates pendingCursorOffset.
    LaunchedEffect(editor.externalSyncVersion, editor.pendingJumpLineInPage, textLayoutResult != null) {
        val targetLine = editor.pendingJumpLineInPage ?: return@LaunchedEffect
        val layout = textLayoutResult ?: return@LaunchedEffect
        if (layout.lineCount == 0) return@LaunchedEffect
        val lineOffset = lineStartOffsets.getOrNull(targetLine) ?: 0
        val visualLine = layout.getLineForOffset(lineOffset.coerceIn(0, tfv.text.length))
        verticalScroll.scrollTo(layout.getLineTop(visualLine).toInt().coerceAtLeast(0))
    }

    val drawGutter: androidx.compose.ui.graphics.drawscope.DrawScope.(Boolean) -> Unit = { isFixed ->
        val layout = textLayoutResult
        if (layout != null && layout.lineCount > 0 && prefs.showLineNumbers) {
            val viewTop = verticalScroll.value.toFloat()
            val yShift = if (isFixed) -viewTop else 0f
            val viewBottom = viewTop + size.height + 64f
            val firstVis = layout.getLineForVerticalPosition(viewTop.coerceAtLeast(0f)).coerceIn(0, layout.lineCount - 1)
            val lastVis = layout.getLineForVerticalPosition(viewBottom.coerceAtLeast(0f)).coerceIn(firstVis, layout.lineCount - 1)
            val rightX = size.width - 6f * densityPx
            val drawBlock: androidx.compose.ui.graphics.drawscope.DrawScope.() -> Unit = {
                drawIntoCanvas { canvas ->
                    val nc = canvas.nativeCanvas
                    var logicalIdx = findLogicalLineIndex(lineStartOffsets, layout.getLineStart(firstVis))
                    for (vis in firstVis..lastVis) {
                        val visStart = layout.getLineStart(vis)
                        while (logicalIdx + 1 < lineStartOffsets.size && lineStartOffsets[logicalIdx + 1] <= visStart) {
                            logicalIdx++
                        }
                        val isFirstSeg = lineStartOffsets[logicalIdx] == visStart
                        val baseline = layout.getLineBaseline(vis) + 8f * densityPx + yShift
                        if (baseline < -32f || baseline > size.height + 32f) continue
                        if (isFirstSeg) {
                            nc.drawText((editor.currentPageStartLine + logicalIdx).toString(), rightX, baseline, gutterPaint)
                        } else if (prefs.showSoftWrapArrows && prefs.wordWrap) {
                            nc.drawText("↩", rightX, baseline, wrapArrowPaint)
                        }
                    }
                }
            }
            if (isFixed) {
                clipRect { drawBlock() }
            } else {
                drawBlock()
            }
        }
    }

    val fieldModifier = Modifier
        .fillMaxWidth()
        .padding(start = 6.dp, end = 14.dp, top = 8.dp, bottom = 36.dp)
        .drawBehind {
            val layout = textLayoutResult ?: return@drawBehind
            if (layout.lineCount == 0) return@drawBehind
            // Current line highlight
            val cursor = tfv.selection.end.coerceIn(0, tfv.text.length)
            val curVis = layout.getLineForOffset(cursor).coerceIn(0, layout.lineCount - 1)
            drawRect(
                color = Color(0x18FFFFFF),
                topLeft = Offset(0f, layout.getLineTop(curVis)),
                size = Size(size.width, layout.getLineBottom(curVis) - layout.getLineTop(curVis)),
            )
            // Indent guides for visible lines
            if (prefs.showIndentGuides) {
                val spaceW = (prefs.fontSizeSp * densityPx * 0.6f).coerceAtLeast(4f)
                val tabStep = spaceW * prefs.tabSize.coerceIn(2, 8)
                val firstVis = layout.getLineForVerticalPosition(verticalScroll.value.toFloat().coerceAtLeast(0f))
                    .coerceIn(0, layout.lineCount - 1)
                val lastVis = layout.getLineForVerticalPosition((verticalScroll.value + 2400f).coerceAtLeast(0f))
                    .coerceIn(firstVis, layout.lineCount - 1)
                for (vis in firstVis..lastVis) {
                    val safeLe = layout.getLineEnd(vis).coerceAtMost(tfv.text.length)
                    val safeLs = layout.getLineStart(vis).coerceIn(0, safeLe)
                    var spaces = 0
                    for (i in safeLs until safeLe) {
                        when (tfv.text[i]) {
                            ' ' -> spaces++
                            '\t' -> spaces += prefs.tabSize
                            else -> break
                        }
                    }
                    val levels = spaces / prefs.tabSize.coerceAtLeast(2)
                    val topY = layout.getLineTop(vis)
                    val botY = layout.getLineBottom(vis)
                    for (lvl in 1..levels) {
                        val x = lvl * tabStep
                        if (x < size.width) {
                            drawLine(
                                color = Color.White.copy(alpha = 0.08f),
                                start = Offset(x, topY),
                                end = Offset(x, botY),
                                strokeWidth = 1f,
                            )
                        }
                    }
                }
            }
        }
        .drawWithContent {
            drawContent()
            if (prefs.showBlankSymbols) {
                val layout = textLayoutResult ?: return@drawWithContent
                if (layout.lineCount == 0) return@drawWithContent
                val firstVis = layout.getLineForVerticalPosition(verticalScroll.value.toFloat().coerceAtLeast(0f))
                    .coerceIn(0, layout.lineCount - 1)
                val lastVis = layout.getLineForVerticalPosition((verticalScroll.value + 2400f).coerceAtLeast(0f))
                    .coerceIn(firstVis, layout.lineCount - 1)
                drawIntoCanvas { canvas ->
                    val nc = canvas.nativeCanvas
                    for (vis in firstVis..lastVis) {
                        val safeLe = layout.getLineEnd(vis, visibleEnd = true).coerceAtMost(tfv.text.length)
                        val safeLs = layout.getLineStart(vis).coerceIn(0, safeLe)
                        val baseline = layout.getLineBaseline(vis)
                        var i = safeLs
                        while (i < safeLe) {
                            val ch = tfv.text[i]
                            if (ch == '\t') {
                                val box = layout.getBoundingBox(i)
                                nc.drawText("→", box.left, baseline, blankPaint)
                            } else if (ch == ' ') {
                                val isSingle = (i == safeLs || tfv.text[i - 1] != ' ') && (i + 1 >= safeLe || tfv.text[i + 1] != ' ')
                                if (!prefs.hideSingleSpace || !isSingle) {
                                    val box = layout.getBoundingBox(i)
                                    nc.drawText("·", box.left, baseline, blankPaint)
                                }
                            }
                            i++
                        }
                    }
                }
            }
        }

    val textStyle = TextStyle(
        color = EditorSyntaxHighlighter.SyntaxPalette.PlainText,
        fontSize = prefs.fontSizeSp.sp,
        lineHeight = lineHeightSp.sp,
        fontFamily = fontFamily,
        lineBreak = if (prefs.wordWrap && prefs.wrapWithoutSplittingWords) LineBreak.Paragraph else LineBreak.Simple,
    )

    Row(modifier = Modifier.fillMaxSize()) {
        if (prefs.showLineNumbers && prefs.fixedLineNumbers && !prefs.wordWrap) {
            Canvas(
                modifier = Modifier
                    .width(gutterWidthDp)
                    .fillMaxHeight()
                    .background(Color(0xFF333333)),
            ) { drawGutter(true) }
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .verticalScroll(verticalScroll)
                    .horizontalScroll(horizontalScroll),
            ) {
                BasicTextField(
                    value = tfv,
                    onValueChange = onTfvChange,
                    readOnly = editor.readOnly,
                    textStyle = textStyle,
                    cursorBrush = SolidColor(accentColor),
                    visualTransformation = visualTransformation,
                    onTextLayout = { textLayoutResult = it },
                    modifier = fieldModifier,
                )
            }
        } else {
            val docHeightDp = ((textLayoutResult?.size?.height ?: 0) / densityPx).dp + 44.dp
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(verticalScroll),
            ) {
                if (prefs.showLineNumbers) {
                    Canvas(
                        modifier = Modifier
                            .width(gutterWidthDp)
                            .height(maxOf(240.dp, docHeightDp))
                            .background(Color(0xFF333333)),
                    ) { drawGutter(false) }
                }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .then(if (prefs.wordWrap) Modifier else Modifier.horizontalScroll(horizontalScroll)),
                ) {
                    BasicTextField(
                        value = tfv,
                        onValueChange = onTfvChange,
                        readOnly = editor.readOnly,
                        textStyle = textStyle,
                        cursorBrush = SolidColor(accentColor),
                        visualTransformation = visualTransformation,
                        onTextLayout = { textLayoutResult = it },
                        modifier = fieldModifier,
                    )
                }
            }
        }
    }
}

@Composable
private fun SmoothVirtualizedEditorViewport(
    editor: TextEditorState,
    prefs: TextEditorPreferences,
    effectiveSyntax: EditorSyntaxMode,
    fontFamily: FontFamily,
    pageMatchRanges: List<IntRange>,
    activeMatchRange: IntRange?,
    listState: androidx.compose.foundation.lazy.LazyListState,
    accentColor: Color,
    onTapSegment: (DisplaySegment) -> Unit,
) {
    val segments = remember(editor.tabId, editor.currentPageIndex, editor.externalSyncVersion) {
        PagedTextDocument.fromRawText(editor.currentPageText, Int.MAX_VALUE)
            .buildDisplaySegments(0, PagedTextDocument.MAX_DISPLAY_SEGMENT_CHARS)
            .map { seg -> seg.copy(globalLineNumber = editor.currentPageStartLine + seg.logicalLineInPage) }
    }

    val highlightCache = remember(
        editor.tabId,
        editor.currentPageIndex,
        editor.externalSyncVersion,
        effectiveSyntax,
        prefs.syntaxHighlight,
        prefs.showAsciiControlChars,
        prefs.showUnicodeControlChars,
        pageMatchRanges,
        activeMatchRange,
    ) {
        LruCache<Int, AnnotatedString>(256)
    }

    LaunchedEffect(editor.pendingJumpLineInPage, segments.size) {
        val targetLine = editor.pendingJumpLineInPage ?: return@LaunchedEffect
        val idx = segments.indexOfFirst { it.logicalLineInPage >= targetLine }.coerceAtLeast(0)
        if (segments.isNotEmpty()) {
            listState.scrollToItem(idx)
        }
    }

    val maxLineDigits = remember(editor.currentPageStartLine, segments.size) {
        (editor.currentPageStartLine + (segments.lastOrNull()?.logicalLineInPage ?: 0)).toString().length
    }
    val gutterWidth = remember(maxLineDigits, prefs.fontSizeSp) {
        maxOf(36.dp, ((maxLineDigits + 1.3f) * prefs.fontSizeSp * 0.62f).dp)
    }
    val lineHeightSp = prefs.fontSizeSp * prefs.lineSpacingMultiplier
    val hScroll = rememberScrollState()

    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .then(if (prefs.wordWrap) Modifier else Modifier.horizontalScroll(hScroll))
                .padding(vertical = 6.dp),
        ) {
            itemsIndexed(
                items = segments,
                key = { index, seg -> "${index}_${seg.charStartInPage}" },
            ) { index, seg ->
                val rendered = remember(seg, highlightCache) {
                    highlightCache.get(index) ?: run {
                        val display = if (prefs.showBlankSymbols) {
                            renderBlankMarkers(seg.text, prefs.hideSingleSpace)
                        } else {
                            seg.text
                        }
                        val localMatches = pageMatchRanges.mapNotNull { r ->
                            val s = maxOf(r.first, seg.charStartInPage) - seg.charStartInPage
                            val e = minOf(r.last + 1, seg.charEndInPage) - seg.charStartInPage
                            if (e > s) s until e else null
                        }
                        val localActive = activeMatchRange?.let { r ->
                            val s = maxOf(r.first, seg.charStartInPage) - seg.charStartInPage
                            val e = minOf(r.last + 1, seg.charEndInPage) - seg.charStartInPage
                            if (e > s) s until e else null
                        }
                        EditorSyntaxHighlighter.highlightToAnnotatedString(
                            text = display,
                            mode = effectiveSyntax,
                            syntaxEnabled = prefs.syntaxHighlight,
                            showAsciiControls = prefs.showAsciiControlChars,
                            showUnicodeControls = prefs.showUnicodeControlChars,
                            matches = localMatches,
                            activeMatchRange = localActive,
                        ).also { highlightCache.put(index, it) }
                    }
                }
                Row(
                    modifier = Modifier
                        .then(if (prefs.wordWrap) Modifier.fillMaxWidth() else Modifier)
                        .clickable(enabled = !editor.readOnly) { onTapSegment(seg) },
                    verticalAlignment = Alignment.Top,
                ) {
                    if (prefs.showLineNumbers) {
                        val label = when {
                            seg.isFirstSegment -> seg.globalLineNumber.toString()
                            prefs.showSoftWrapArrows -> "↳"
                            else -> ""
                        }
                        Text(
                            text = label,
                            color = if (seg.isFirstSegment) Color(0xFF9E9E9E) else Color(0xFF6B7280),
                            fontSize = (prefs.fontSizeSp * 0.88f).sp,
                            lineHeight = lineHeightSp.sp,
                            fontFamily = FontFamily.Monospace,
                            maxLines = 1,
                            modifier = Modifier
                                .width(gutterWidth)
                                .background(Color(0xFF333333))
                                .padding(horizontal = 6.dp),
                        )
                    }
                    Text(
                        text = rendered,
                        color = EditorSyntaxHighlighter.SyntaxPalette.PlainText,
                        fontSize = prefs.fontSizeSp.sp,
                        lineHeight = lineHeightSp.sp,
                        fontFamily = fontFamily,
                        softWrap = prefs.wordWrap,
                        maxLines = if (prefs.wordWrap) Int.MAX_VALUE else 1,
                        modifier = Modifier.padding(start = 6.dp, end = 14.dp),
                    )
                }
            }
        }

        // Sleek scrollbar indicator on right edge
        val total = segments.size
        if (total > 30) {
            val fraction = listState.firstVisibleItemIndex.toFloat() / total.coerceAtLeast(1)
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .fillMaxHeight()
                    .width(4.dp)
                    .padding(vertical = 4.dp),
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val thumbH = maxOf(36f, size.height * 0.08f)
                    val y = (size.height - thumbH) * fraction.coerceIn(0f, 1f)
                    drawRect(
                        color = accentColor.copy(alpha = 0.55f),
                        topLeft = Offset(0f, y),
                        size = Size(size.width, thumbH),
                    )
                }
            }
        }
    }
}

private fun renderBlankMarkers(text: String, hideSingleSpace: Boolean): String {
    if (text.indexOf(' ') < 0 && text.indexOf('\t') < 0) return text
    val out = StringBuilder(text.length)
    for (i in text.indices) {
        val c = text[i]
        when (c) {
            '\t' -> out.append('→')
            ' ' -> {
                val isSingle = (i == 0 || text[i - 1] != ' ') && (i + 1 >= text.length || text[i + 1] != ' ')
                out.append(if (hideSingleSpace && isSingle) ' ' else '·')
            }
            else -> out.append(c)
        }
    }
    return out.toString()
}

private fun findLogicalLineIndex(starts: List<Int>, offset: Int): Int {
    var lo = 0
    var hi = starts.lastIndex
    var best = 0
    while (lo <= hi) {
        val mid = (lo + hi) ushr 1
        if (starts[mid] <= offset) {
            best = mid
            lo = mid + 1
        } else {
            hi = mid - 1
        }
    }
    return best
}

@Composable
private fun EditorMenuItem(
    label: String,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    DropdownMenuItem(
        text = {
            Text(
                text = label,
                color = if (enabled) Color(0xFFE6EDF3) else Color(0xFF6E7681),
                fontSize = 14.sp,
            )
        },
        enabled = enabled,
        onClick = onClick,
    )
}

@Composable
private fun EditorCheckMenuItem(
    label: String,
    checked: Boolean,
    accent: Color,
    onClick: () -> Unit,
) {
    DropdownMenuItem(
        text = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(label, color = Color(0xFFE6EDF3), fontSize = 14.sp, modifier = Modifier.weight(1f))
                if (checked) {
                    Icon(Icons.Rounded.Check, contentDescription = null, tint = accent, modifier = Modifier.size(17.dp))
                }
            }
        },
        onClick = onClick,
    )
}

@Composable
private fun DialogMenuRow(label: String, onClick: () -> Unit) {
    Text(
        text = label,
        color = Color(0xFFE6EDF3),
        fontSize = 14.5.sp,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(6.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 11.dp),
    )
}

@Composable
private fun StatLine(label: String, value: String) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(label, color = Color(0xFF9EA4AE), fontSize = 12.5.sp, modifier = Modifier.widthIn(min = 84.dp))
        Text(value, color = Color(0xFFE6EDF3), fontSize = 12.5.sp, fontFamily = FontFamily.Monospace)
    }
}

@Composable
private fun StatusChip(label: String, color: Color) {
    Text(
        text = label,
        color = color,
        fontSize = 9.5.sp,
        fontWeight = FontWeight.Bold,
        fontFamily = FontFamily.Monospace,
        modifier = Modifier
            .clip(RoundedCornerShape(4.dp))
            .background(color.copy(alpha = 0.16f))
            .padding(horizontal = 4.dp, vertical = 1.dp),
    )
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
            .clip(RoundedCornerShape(6.dp))
            .background(if (active) accent.copy(alpha = 0.24f) else Color.White.copy(alpha = 0.08f))
            .border(0.5.dp, if (active) accent.copy(alpha = 0.65f) else Color.White.copy(alpha = 0.14f), RoundedCornerShape(6.dp))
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
