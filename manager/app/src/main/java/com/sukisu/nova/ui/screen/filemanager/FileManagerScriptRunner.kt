package com.sukisu.nova.ui.screen.filemanager

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.text.InputType
import android.view.KeyEvent
import android.view.View
import android.view.inputmethod.BaseInputConnection
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputConnection
import android.view.inputmethod.InputMethodManager
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateZoom
import androidx.activity.compose.BackHandler
import androidx.compose.runtime.key
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Extension
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.sukisu.nova.R
import com.sukisu.nova.ui.viewmodel.FileManagerViewModel
import com.sukisu.nova.ui.screen.terminal.TerminalSessions

@Composable
internal fun FmScriptActionDialog(
    dlg: FileManagerDialog.ScriptAction,
    theme: FileManagerTheme,
    onDismiss: () -> Unit,
    onUpdatePrefs: (ScriptEnvMode?, Boolean?, RcRunMode?, Boolean) -> Unit,
    onEdit: (FileEntry) -> Unit,
    onExecute: (FileEntry, ScriptEnvMode, Boolean, RcRunMode) -> Unit,
) {
    val isRc = FileSystemEngine.isRcFile(dlg.entry.name)
    val radioColors = RadioButtonDefaults.colors(
        selectedColor = theme.accentColor,
        unselectedColor = theme.onSurfaceVariant,
    )
    val checkColors = CheckboxDefaults.colors(
        checkedColor = theme.accentColor,
        uncheckedColor = theme.onSurfaceVariant,
        checkmarkColor = if (theme.isDark) Color(0xFF0C0C0E) else Color.White,
    )

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .clickable(interactionSource = null, indication = null, onClick = onDismiss)
                .padding(horizontal = 24.dp),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 380.dp)
                    .heightIn(min = (maxHeight * 0.44f).coerceIn(260.dp, 370.dp)),
                contentAlignment = Alignment.TopCenter,
            ) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = theme.dialogColor,
                    shadowElevation = 12.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(interactionSource = null, indication = null) {},
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState()),
                    ) {
                        // Header block
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 22.dp, end = 22.dp, top = 20.dp, bottom = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                text = dlg.entry.name,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 18.sp,
                                color = theme.onSurface,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = stringResource(R.string.fm_script_select_action),
                                fontSize = 14.sp,
                                color = theme.onSurface,
                            )
                            if (dlg.executeAsRoot) {
                                Text(
                                    text = stringResource(R.string.fm_script_root_warning),
                                    fontSize = 12.5.sp,
                                    lineHeight = 17.sp,
                                    color = theme.errorColor,
                                )
                            }
                        }

                        // Fixed action button row (stays anchored while preferences drawer slides below)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 10.dp, end = 10.dp, top = 4.dp, bottom = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            FmDialogTextButton(
                                label = stringResource(R.string.fm_script_preferences),
                                color = theme.accentColor,
                                onClick = { onUpdatePrefs(null, null, null, true) },
                            )
                            Spacer(Modifier.weight(1f))
                            FmDialogTextButton(
                                label = stringResource(R.string.fm_script_edit),
                                color = theme.accentColor,
                                onClick = { onEdit(dlg.entry) },
                            )
                            FmDialogTextButton(
                                label = stringResource(R.string.fm_script_execute),
                                color = theme.accentColor,
                                onClick = { onExecute(dlg.entry, dlg.envMode, dlg.executeAsRoot, dlg.rcMode) },
                            )
                        }

                        // Expandable preferences drawer strictly BELOW the button row
                        AnimatedVisibility(
                            visible = dlg.showPreferences,
                            enter = expandVertically(
                                animationSpec = tween(200),
                                expandFrom = Alignment.Top,
                            ) + fadeIn(tween(180)),
                            exit = shrinkVertically(
                                animationSpec = tween(180),
                                shrinkTowards = Alignment.Top,
                            ) + fadeOut(tween(140)),
                        ) {
                            Column(modifier = Modifier.fillMaxWidth()) {
                                HorizontalDivider(thickness = 0.6.dp, color = theme.borderColor)
                                Spacer(Modifier.height(4.dp))

                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { onUpdatePrefs(ScriptEnvMode.SYSTEM, null, null, false) }
                                        .padding(start = 22.dp, end = 10.dp, top = 2.dp, bottom = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = stringResource(R.string.fm_script_env_system),
                                        fontSize = 13.5.sp,
                                        color = theme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f),
                                    )
                                    RadioButton(
                                        selected = dlg.envMode == ScriptEnvMode.SYSTEM,
                                        onClick = { onUpdatePrefs(ScriptEnvMode.SYSTEM, null, null, false) },
                                        colors = radioColors,
                                    )
                                }

                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { onUpdatePrefs(ScriptEnvMode.EXTENSION_PACK, null, null, false) }
                                        .padding(start = 22.dp, end = 10.dp, top = 2.dp, bottom = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = stringResource(R.string.fm_script_env_ext),
                                        fontSize = 13.5.sp,
                                        color = theme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f),
                                    )
                                    RadioButton(
                                        selected = dlg.envMode == ScriptEnvMode.EXTENSION_PACK,
                                        onClick = { onUpdatePrefs(ScriptEnvMode.EXTENSION_PACK, null, null, false) },
                                        colors = radioColors,
                                    )
                                }

                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { onUpdatePrefs(null, !dlg.executeAsRoot, null, false) }
                                        .padding(start = 22.dp, end = 10.dp, top = 2.dp, bottom = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = stringResource(R.string.fm_script_exec_root),
                                        fontSize = 13.5.sp,
                                        color = theme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f),
                                    )
                                    Checkbox(
                                        checked = dlg.executeAsRoot,
                                        onCheckedChange = { onUpdatePrefs(null, it, null, false) },
                                        colors = checkColors,
                                    )
                                }

                                if (isRc) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 22.dp, vertical = 6.dp),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        listOf(
                                            RcRunMode.AUTO to R.string.fm_rc_mode_auto,
                                            RcRunMode.SHELL to R.string.fm_rc_mode_shell,
                                            RcRunMode.INIT_RC to R.string.fm_rc_mode_init,
                                        ).forEach { (mode, labelRes) ->
                                            val selected = dlg.rcMode == mode
                                            Box(
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .clip(RoundedCornerShape(7.dp))
                                                    .background(if (selected) theme.accentColor.copy(alpha = 0.22f) else theme.cardColor)
                                                    .border(0.6.dp, if (selected) theme.accentColor else theme.borderColor, RoundedCornerShape(7.dp))
                                                    .clickable { onUpdatePrefs(null, null, mode, false) }
                                                    .padding(vertical = 5.dp),
                                                contentAlignment = Alignment.Center,
                                            ) {
                                                Text(
                                                    text = stringResource(labelRes),
                                                    fontSize = 11.sp,
                                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                                    color = if (selected) theme.accentColor else theme.onSurface,
                                                    maxLines = 1,
                                                )
                                            }
                                        }
                                    }
                                }

                                Spacer(Modifier.height(10.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}

private class TerminalInputView(context: Context) : View(context) {
    var onTextInput: (String) -> Unit = {}
    var onBytesInput: (ByteArray) -> Unit = {}
    var onCursorKey: (Char, Int) -> Unit = { _, _ -> }
    var onEnterPressed: () -> Unit = {}
    var onBackspacePressed: () -> Unit = {}
    var onEscapePressed: () -> Unit = {}
    var onTabPressed: () -> Unit = {}

    init {
        isFocusable = true
        isFocusableInTouchMode = true
    }

    override fun onCheckIsTextEditor(): Boolean = true

    override fun onCreateInputConnection(outAttrs: EditorInfo): InputConnection {
        outAttrs.inputType = InputType.TYPE_NULL
        outAttrs.imeOptions = EditorInfo.IME_FLAG_NO_FULLSCREEN or
            EditorInfo.IME_FLAG_NO_EXTRACT_UI or
            EditorInfo.IME_ACTION_NONE
        return object : BaseInputConnection(this, false) {
            private var lastComposing = ""

            private fun applyComposingDelta(next: String, keepAsComposing: Boolean) {
                var prefix = 0
                val maxPrefix = minOf(lastComposing.length, next.length)
                while (prefix < maxPrefix && lastComposing[prefix] == next[prefix]) {
                    prefix++
                }
                val deletions = lastComposing.length - prefix
                repeat(deletions) { onBackspacePressed() }
                if (prefix < next.length) {
                    onTextInput(next.substring(prefix))
                }
                lastComposing = if (keepAsComposing) next else ""
            }

            override fun setComposingText(text: CharSequence?, newCursorPosition: Int): Boolean {
                applyComposingDelta(text?.toString().orEmpty(), keepAsComposing = true)
                return true
            }

            override fun commitText(text: CharSequence?, newCursorPosition: Int): Boolean {
                val next = text?.toString().orEmpty()
                if (lastComposing.isNotEmpty()) {
                    applyComposingDelta(next, keepAsComposing = false)
                } else if (next.isNotEmpty()) {
                    onTextInput(next)
                }
                return true
            }

            override fun finishComposingText(): Boolean {
                lastComposing = ""
                return super.finishComposingText()
            }

            override fun deleteSurroundingText(beforeLength: Int, afterLength: Int): Boolean {
                val delCount = beforeLength.coerceAtLeast(0)
                if (lastComposing.isNotEmpty()) {
                    val drop = minOf(delCount, lastComposing.length)
                    lastComposing = lastComposing.dropLast(drop)
                }
                repeat(delCount) { onBackspacePressed() }
                return true
            }

            override fun deleteSurroundingTextInCodePoints(beforeLength: Int, afterLength: Int): Boolean {
                return deleteSurroundingText(beforeLength, afterLength)
            }

            override fun performEditorAction(actionCode: Int): Boolean {
                lastComposing = ""
                onEnterPressed()
                return true
            }

            override fun sendKeyEvent(event: KeyEvent?): Boolean {
                if (event != null && event.action == KeyEvent.ACTION_DOWN) {
                    if (onKeyDown(event.keyCode, event)) return true
                }
                return super.sendKeyEvent(event)
            }
        }
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent): Boolean {
        val modifier = 1 + (if (event.isShiftPressed) 1 else 0) +
            (if (event.isAltPressed) 2 else 0) + (if (event.isCtrlPressed) 4 else 0)
        when (keyCode) {
            KeyEvent.KEYCODE_BACK,
            KeyEvent.KEYCODE_VOLUME_UP,
            KeyEvent.KEYCODE_VOLUME_DOWN,
            KeyEvent.KEYCODE_VOLUME_MUTE,
            KeyEvent.KEYCODE_POWER,
            KeyEvent.KEYCODE_HOME,
            KeyEvent.KEYCODE_APP_SWITCH,
            KeyEvent.KEYCODE_MENU,
            KeyEvent.KEYCODE_SHIFT_LEFT,
            KeyEvent.KEYCODE_SHIFT_RIGHT,
            KeyEvent.KEYCODE_CTRL_LEFT,
            KeyEvent.KEYCODE_CTRL_RIGHT,
            KeyEvent.KEYCODE_ALT_LEFT,
            KeyEvent.KEYCODE_ALT_RIGHT,
            KeyEvent.KEYCODE_META_LEFT,
            KeyEvent.KEYCODE_META_RIGHT,
            KeyEvent.KEYCODE_CAPS_LOCK,
            -> return false
            KeyEvent.KEYCODE_DEL -> {
                onBackspacePressed()
                return true
            }
            KeyEvent.KEYCODE_FORWARD_DEL -> {
                onTextInput("\u001B[3~")
                return true
            }
            KeyEvent.KEYCODE_ENTER,
            KeyEvent.KEYCODE_NUMPAD_ENTER,
            -> {
                onEnterPressed()
                return true
            }
            KeyEvent.KEYCODE_TAB -> {
                onTabPressed()
                return true
            }
            KeyEvent.KEYCODE_ESCAPE -> {
                onEscapePressed()
                return true
            }
            KeyEvent.KEYCODE_DPAD_UP -> {
                onCursorKey('A', modifier)
                return true
            }
            KeyEvent.KEYCODE_DPAD_DOWN -> {
                onCursorKey('B', modifier)
                return true
            }
            KeyEvent.KEYCODE_DPAD_RIGHT -> {
                onCursorKey('C', modifier)
                return true
            }
            KeyEvent.KEYCODE_DPAD_LEFT -> {
                onCursorKey('D', modifier)
                return true
            }
            KeyEvent.KEYCODE_MOVE_HOME -> {
                onCursorKey('H', modifier)
                return true
            }
            KeyEvent.KEYCODE_MOVE_END -> {
                onCursorKey('F', modifier)
                return true
            }
            KeyEvent.KEYCODE_PAGE_UP -> {
                onTextInput("\u001B[5~")
                return true
            }
            KeyEvent.KEYCODE_PAGE_DOWN -> {
                onTextInput("\u001B[6~")
                return true
            }
        }
        if (event.isCtrlPressed) {
            val rawChar = event.getUnicodeChar(0)
            if (rawChar != 0) {
                val lower = rawChar.toChar().lowercaseChar()
                val ctrlByte = when {
                    lower in 'a'..'z' -> (lower.code - 'a'.code + 1).toByte()
                    lower == '[' -> 0x1B.toByte()
                    lower == '\\' -> 0x1C.toByte()
                    lower == ']' -> 0x1D.toByte()
                    lower == ' ' || lower == '@' -> 0x00.toByte()
                    else -> null
                }
                if (ctrlByte != null) {
                    onBytesInput(byteArrayOf(ctrlByte))
                    return true
                }
            }
        }
        val unicode = event.unicodeChar
        if (unicode != 0) {
            val str = String(Character.toChars(unicode))
            if (event.isAltPressed) {
                onBytesInput(byteArrayOf(0x1B.toByte()) + str.toByteArray(Charsets.UTF_8))
            } else {
                onTextInput(str)
            }
            return true
        }
        return super.onKeyDown(keyCode, event)
    }

    override fun onKeyMultiple(keyCode: Int, repeatCount: Int, event: KeyEvent): Boolean {
        val chars = event.characters
        if (keyCode == KeyEvent.KEYCODE_UNKNOWN && chars != null) {
            onTextInput(chars)
            return true
        }
        return super.onKeyMultiple(keyCode, repeatCount, event)
    }
}

@Composable
internal fun MtTerminal(
    state: FileManagerUiState,
    viewModel: FileManagerViewModel,
    topPadding: Dp,
    sessions: TerminalSessions? = null,
    onClose: () -> Unit,
) {
    val runner = state.scriptRunner ?: return
    key(runner.startedAtMs) {
        TerminalSessionScreen(
            runner = runner,
            sessions = sessions,
            prefs = state.terminalPrefs,
            expansionPackLabel = state.expansionPackLabel,
            topPadding = topPadding,
            onSendBytes = viewModel::sendTerminalBytes,
            onSendText = viewModel::sendTerminalText,
            onCursorKey = viewModel::sendCursorKey,
            onPaste = viewModel::pasteTerminal,
            onResizeTerminal = viewModel::resizeTerminal,
            onGetPlainText = viewModel::getTerminalPlainText,
            onUpdatePrefs = viewModel::updateTerminalPreferences,
            onSetPreferencesOpen = viewModel::setTerminalPreferencesOpen,
            onStop = viewModel::stopRunningScript,
            onRerun = viewModel::rerunScript,
            onClear = viewModel::clearScriptOutput,
            onSwitchRoot = viewModel::switchTerminalRoot,
            onToggleBackground = viewModel::toggleBackground,
            onSaveLog = viewModel::saveScriptOutput,
            onClose = onClose,
        )
    }
}

@Composable
private fun TerminalSessionScreen(
    sessions: TerminalSessions?,
    runner: ScriptRunnerState,
    prefs: TerminalPreferences,
    expansionPackLabel: String?,
    topPadding: Dp,
    onSendBytes: (ByteArray) -> Unit,
    onSendText: (String) -> Unit,
    onCursorKey: (Char, Int) -> Unit,
    onPaste: (String) -> Unit,
    onResizeTerminal: (cols: Int, rows: Int) -> Unit,
    onGetPlainText: () -> String,
    onUpdatePrefs: ((TerminalPreferences) -> TerminalPreferences) -> Unit,
    onSetPreferencesOpen: (Boolean) -> Unit,
    onStop: () -> Unit,
    onRerun: () -> Unit,
    onClear: () -> Unit,
    onSwitchRoot: () -> Unit,
    onToggleBackground: () -> Unit,
    onSaveLog: () -> Unit,
    onClose: () -> Unit,
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val textMeasurer = rememberTextMeasurer()
    val listState = rememberLazyListState()
    val imm = remember(context) {
        context.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
    }

    var inputViewRef by remember { mutableStateOf<TerminalInputView?>(null) }
    var ctrlActive by remember { mutableStateOf(false) }
    var altActive by remember { mutableStateOf(false) }
    var menuExpanded by remember { mutableStateOf(false) }
    var followTerminalBottom by remember { mutableStateOf(true) }
    var lastExitPressMs by remember { mutableLongStateOf(0L) }

    val isImeVisible = WindowInsets.ime.getBottom(density) > 0

    val showKeyboard: () -> Unit = {
        inputViewRef?.let { v ->
            v.requestFocus()
            v.post { imm?.showSoftInput(v, InputMethodManager.SHOW_IMPLICIT) }
        }
    }
    val hideKeyboard: () -> Unit = {
        inputViewRef?.let { v ->
            imm?.hideSoftInputFromWindow(v.windowToken, 0)
        }
    }

    val canvasBg = if (prefs.keepBlackTheme) Color(0xFF000000) else Color(0xFF101216)
    val fontWeight = if (prefs.boldFont) FontWeight.Bold else FontWeight.Normal
    val lineHeightSp = prefs.fontSizeSp * 1.18f

    val requestExit: () -> Unit = {
        if (runner.isRunning && prefs.doubleConfirmExit) {
            val now = System.currentTimeMillis()
            if (now - lastExitPressMs < 2000L) {
                onClose()
            } else {
                lastExitPressMs = now
                Toast.makeText(context, R.string.fm_term_exit_again, Toast.LENGTH_SHORT).show()
            }
        } else {
            onClose()
        }
    }

    BackHandler {
        if (runner.showPreferences) onSetPreferencesOpen(false) else requestExit()
    }

    val isRunningNow by rememberUpdatedState(runner.isRunning)

    val sendBytesFollow: (ByteArray) -> Unit = { bytes ->
        followTerminalBottom = true
        onSendBytes(bytes)
    }
    val sendTextFollow: (String) -> Unit = { text ->
        followTerminalBottom = true
        onSendText(text)
    }

    val sendCursor: (Char, Int) -> Unit = { key, modifier ->
        followTerminalBottom = true
        val flags = (modifier - 1) or (if (ctrlActive) 4 else 0) or (if (altActive) 2 else 0)
        ctrlActive = false
        altActive = false
        onCursorKey(key, flags + 1)
    }

    val processTypedChar: (Char) -> Unit = { ch ->
        when {
            ch == '\n' || ch == '\r' -> {
                if (!isRunningNow) onClose() else sendBytesFollow(byteArrayOf('\r'.code.toByte()))
            }
            ctrlActive -> {
                val lower = ch.lowercaseChar()
                val ctrlByte = when {
                    lower in 'a'..'z' -> (lower.code - 'a'.code + 1).toByte()
                    ch == '[' -> 0x1B.toByte()
                    ch == '\\' -> 0x1C.toByte()
                    ch == ']' -> 0x1D.toByte()
                    ch == ' ' || ch == '@' -> 0x00.toByte()
                    else -> ch.code.toByte()
                }
                ctrlActive = false
                sendBytesFollow(byteArrayOf(ctrlByte))
            }
            altActive -> {
                altActive = false
                sendBytesFollow(byteArrayOf(0x1B.toByte()) + ch.toString().toByteArray(Charsets.UTF_8))
            }
            else -> sendTextFollow(ch.toString())
        }
    }

    LaunchedEffect(listState.isScrollInProgress, listState.firstVisibleItemIndex, runner.scrollbackCount) {
        if (listState.isScrollInProgress) {
            followTerminalBottom = listState.firstVisibleItemIndex >= (runner.scrollbackCount - 1).coerceAtLeast(0)
        }
    }

    LaunchedEffect(runner.isRunning, runner.snapshotVersion, runner.scrollbackCount, runner.terminalRows.size) {
        if (!runner.isRunning) followTerminalBottom = true
        if (followTerminalBottom && runner.terminalRows.isNotEmpty()) {
            val targetIndex = runner.scrollbackCount.coerceIn(0, runner.terminalRows.lastIndex)
            listState.scrollToItem(index = targetIndex, scrollOffset = 0)
        }
    }

    if (runner.showPreferences) {
        MtTerminalPreferencesScreen(
            prefs = prefs,
            expansionPackLabel = expansionPackLabel,
            topPadding = topPadding,
            onUpdatePrefs = onUpdatePrefs,
            onClose = { onSetPreferencesOpen(false) },
        )
        return
    }

    LaunchedEffect(inputViewRef) {
        inputViewRef?.requestFocus()
        if (runner.isInteractiveShell && runner.isRunning) showKeyboard()
    }

    val bottomInsets = WindowInsets.ime.union(WindowInsets.navigationBars).union(WindowInsets.captionBar)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(canvasBg)
            .padding(top = topPadding)
            .windowInsetsPadding(bottomInsets),
    ) {
        // Pure edge-to-edge MT terminal screen buffer (zero bulky header bar).
        BoxWithConstraints(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .pointerInput(Unit) {
                    awaitEachGesture {
                        awaitFirstDown(requireUnconsumed = false)
                        do {
                            val event = awaitPointerEvent()
                            if (event.changes.count { it.pressed } >= 2) {
                                val zoom = event.calculateZoom()
                                if (zoom != 1f) {
                                    onUpdatePrefs { p -> p.copy(fontSizeSp = (p.fontSizeSp * zoom).coerceIn(8f, 24f)) }
                                    event.changes.forEach { it.consume() }
                                }
                            }
                        } while (event.changes.any { it.pressed })
                    }
                }
                .clickable(interactionSource = null, indication = null) {
                    showKeyboard()
                },
        ) {
            val horizPadPx = with(density) { 6.dp.toPx() }
            val vertPadPx = with(density) { 6.dp.toPx() }
            val cellWidthPx = remember(prefs.fontSizeSp, prefs.boldFont, density) {
                textMeasurer.measure(
                    text = "MMMMMMMMMM",
                    style = TextStyle(
                        fontFamily = FontFamily.Monospace,
                        fontSize = prefs.fontSizeSp.sp,
                        fontWeight = fontWeight,
                    ),
                ).size.width / 10f
            }.coerceAtLeast(6f)
            val cellHeightPx = remember(prefs.fontSizeSp, prefs.boldFont, density) {
                textMeasurer.measure(
                    text = "Mg",
                    style = TextStyle(
                        fontFamily = FontFamily.Monospace,
                        fontSize = prefs.fontSizeSp.sp,
                        lineHeight = lineHeightSp.sp,
                        fontWeight = fontWeight,
                    ),
                ).size.height.toFloat()
            }.coerceAtLeast(10f)
            val cellHeightDp = with(density) { cellHeightPx.toDp() }

            val cols = ((constraints.maxWidth - horizPadPx) / cellWidthPx).toInt().coerceIn(24, 160)
            val rows = ((constraints.maxHeight - vertPadPx) / cellHeightPx).toInt().coerceIn(8, 96)

            LaunchedEffect(cols, rows) {
                onResizeTerminal(cols, rows)
            }

            // Native TYPE_NULL input bridge avoids IME composing/Telex glitches on Gboard.
            AndroidView(
                factory = { ctx ->
                    TerminalInputView(ctx).also { inputViewRef = it }
                },
                update = { view ->
                    inputViewRef = view
                    view.onTextInput = { text ->
                        for (ch in text) processTypedChar(ch)
                    }
                    view.onCursorKey = sendCursor
                    view.onBytesInput = sendBytesFollow
                    view.onEnterPressed = {
                        if (!isRunningNow) onClose() else sendBytesFollow(byteArrayOf('\r'.code.toByte()))
                    }
                    view.onBackspacePressed = {
                        sendBytesFollow(byteArrayOf(0x7F.toByte()))
                    }
                    view.onEscapePressed = {
                        sendBytesFollow(byteArrayOf(0x1B.toByte()))
                    }
                    view.onTabPressed = {
                        sendBytesFollow(byteArrayOf('\t'.code.toByte()))
                    }
                },
                modifier = Modifier.size(1.dp),
            )

            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 3.dp, vertical = 3.dp),
            ) {
                itemsIndexed(
                    items = runner.terminalRows,
                    key = { index, _ -> index },
                ) { _, rowText ->
                    Text(
                        text = rowText,
                        color = Color(0xFFF2F2F2),
                        letterSpacing = 0.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = fontWeight,
                        fontSize = prefs.fontSizeSp.sp,
                        lineHeight = lineHeightSp.sp,
                        softWrap = false,
                        maxLines = 1,
                        modifier = Modifier.height(cellHeightDp),
                    )
                }
            }
        }

        // Authentic MT 2-row 7-column Extra Keys Bar
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(if (isImeVisible) canvasBg else Color(0xFF141519)),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().height(36.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ExtraKeyButton("Esc", Modifier.weight(1f)) { sendBytesFollow(byteArrayOf(0x1B.toByte())) }
                ExtraKeyButton("Tab", Modifier.weight(1f)) { sendBytesFollow(byteArrayOf('\t'.code.toByte())) }
                ExtraKeyButton("PgUp", Modifier.weight(1f)) { sendTextFollow("\u001B[5~") }
                ExtraKeyButton("Home", Modifier.weight(1f)) { sendCursor('H', 1) }
                ExtraKeyButton("▲", Modifier.weight(1f)) { sendCursor('A', 1) }
                ExtraKeyButton("End", Modifier.weight(1f)) { sendCursor('F', 1) }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(36.dp)
                        .clickable { menuExpanded = true },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Filled.MoreVert,
                        contentDescription = null,
                        tint = Color(0xFFE6EDF3),
                        modifier = Modifier.size(18.dp),
                    )
                    DropdownMenu(
                        expanded = menuExpanded,
                        onDismissRequest = { menuExpanded = false },
                        containerColor = Color(0xFF1E2228),
                    ) {
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.fm_menu_exit), color = Color(0xFFFF7B72)) },
                            leadingIcon = { Icon(Icons.AutoMirrored.Rounded.ArrowBack, null, tint = Color(0xFFFF7B72)) },
                            onClick = { menuExpanded = false; requestExit() },
                        )
                        if (runner.isRunning) {
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.terminal_keep_running), color = Color.White) },
                                trailingIcon = { Switch(checked = runner.pinned, onCheckedChange = null) },
                                onClick = { menuExpanded = false; onToggleBackground() },
                            )
                        }
                        if (sessions != null) {
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.terminal_new_session), color = Color.White) },
                                onClick = {
                                    menuExpanded = false
                                    sessions.open(runner.workingDir, runner.asRoot)
                                },
                            )
                            if (sessions.ids.size > 1) {
                                sessions.ids.forEach { id ->
                                    DropdownMenuItem(
                                        text = { Text("Terminal #$id", color = if (id == sessions.selectedId) Color.Cyan else Color.White) },
                                        onClick = { menuExpanded = false; sessions.select(id) },
                                    )
                                }
                            }
                        }
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.fm_term_prefs), color = Color(0xFFE6EDF3)) },
                            leadingIcon = { Icon(Icons.Rounded.Settings, null, tint = Color(0xFFE6EDF3)) },
                            onClick = { menuExpanded = false; onSetPreferencesOpen(true) },
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.fm_term_paste), color = Color(0xFFE6EDF3)) },
                            leadingIcon = { Icon(Icons.Rounded.Code, null, tint = Color(0xFFE6EDF3)) },
                            onClick = {
                                menuExpanded = false
                                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                val pasted = cm?.primaryClip?.getItemAt(0)?.coerceToText(context)?.toString().orEmpty()
                                if (pasted.isNotEmpty()) {
                                    followTerminalBottom = true
                                    onPaste(pasted)
                                }
                            },
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.terminal_action_copy), color = Color(0xFFE6EDF3)) },
                            leadingIcon = { Icon(Icons.Rounded.ContentCopy, null, tint = Color(0xFFE6EDF3)) },
                            onClick = {
                                menuExpanded = false
                                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                cm?.setPrimaryClip(ClipData.newPlainText("WaguriSU Terminal", onGetPlainText()))
                                Toast.makeText(context, R.string.fm_script_copied, Toast.LENGTH_SHORT).show()
                            },
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.fm_script_save_log), color = Color(0xFFE6EDF3)) },
                            leadingIcon = { Icon(Icons.Rounded.Save, null, tint = Color(0xFFE6EDF3)) },
                            onClick = { menuExpanded = false; onSaveLog() },
                        )
                        if (runner.isInteractiveShell) {
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.terminal_root_switch_title), color = Color.White) },
                                trailingIcon = { Switch(checked = runner.asRoot, onCheckedChange = null) },
                                onClick = { menuExpanded = false; onSwitchRoot() },
                            )
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.terminal_action_restart), color = Color.White) },
                                onClick = { menuExpanded = false; onRerun() },
                            )
                        }
                        if (runner.isRunning) {
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.terminal_action_clear), color = Color.White) },
                                onClick = { menuExpanded = false; onClear() },
                            )
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.fm_script_stop), color = Color(0xFFFFA657)) },
                                leadingIcon = { Icon(Icons.Rounded.Stop, null, tint = Color(0xFFFFA657)) },
                                onClick = { menuExpanded = false; onStop() },
                            )
                        } else if (!runner.isInteractiveShell) {
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.fm_script_rerun), color = Color(0xFF56D364)) },
                                leadingIcon = { Icon(Icons.Rounded.Refresh, null, tint = Color(0xFF56D364)) },
                                onClick = { menuExpanded = false; onRerun() },
                            )
                        }
                    }
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth().height(36.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ExtraKeyButton("Ctrl", Modifier.weight(1f), active = ctrlActive) {
                    ctrlActive = !ctrlActive
                }
                ExtraKeyButton("Alt", Modifier.weight(1f), active = altActive) {
                    altActive = !altActive
                }
                ExtraKeyButton("PgDn", Modifier.weight(1f)) { sendTextFollow("\u001B[6~") }
                ExtraKeyButton("◄", Modifier.weight(1f)) { sendCursor('D', 1) }
                ExtraKeyButton("▼", Modifier.weight(1f)) { sendCursor('B', 1) }
                ExtraKeyButton("►", Modifier.weight(1f)) { sendCursor('C', 1) }
                ExtraKeyButton("Im", Modifier.weight(1f)) {
                    if (isImeVisible) hideKeyboard() else showKeyboard()
                }
            }
        }
    }
}

@Composable
private fun ExtraKeyButton(
    label: String,
    modifier: Modifier = Modifier,
    active: Boolean = false,
    onClick: () -> Unit,
) {
    Box(
        modifier = modifier
            .height(36.dp)
            .background(if (active) Color(0xFF2196F3).copy(alpha = 0.30f) else Color.Transparent)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            color = if (active) Color(0xFF5CF2FF) else Color(0xFFE6EDF3),
            fontSize = if (label in listOf("▲", "◄", "▼", "►")) 10.sp else 13.sp,
            fontFamily = FontFamily.SansSerif,
            fontWeight = if (active) FontWeight.Bold else FontWeight.Normal,
            textAlign = TextAlign.Center,
            maxLines = 1,
        )
    }
}

@Composable
private fun MtTerminalPreferencesScreen(
    prefs: TerminalPreferences,
    expansionPackLabel: String?,
    topPadding: Dp,
    onUpdatePrefs: ((TerminalPreferences) -> TerminalPreferences) -> Unit,
    onClose: () -> Unit,
) {
    val bottomInsets = WindowInsets.navigationBars.union(WindowInsets.captionBar)
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF121417))
            .padding(top = topPadding)
            .windowInsetsPadding(bottomInsets),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color(0xFF1A1D22))
                .padding(horizontal = 8.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                contentDescription = null,
                tint = Color(0xFFE6EDF3),
                modifier = Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(onClick = onClose)
                    .padding(6.dp),
            )
            Text(
                text = stringResource(R.string.fm_term_prefs),
                color = Color(0xFFE6EDF3),
                fontSize = 18.sp,
                fontWeight = FontWeight.Medium,
            )
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(vertical = 8.dp),
        ) {
            // Font weight toggle
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onUpdatePrefs { it.copy(boldFont = !it.boldFont) } }
                    .padding(horizontal = 18.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Rounded.Tune, null, tint = Color(0xFF8B949E), modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(16.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(stringResource(R.string.fm_term_font), color = Color(0xFFE6EDF3), fontSize = 15.sp)
                    Text(
                        text = stringResource(if (prefs.boldFont) R.string.fm_term_font_bold else R.string.fm_term_font_default),
                        color = Color(0xFF8B949E),
                        fontSize = 12.5.sp,
                    )
                }
            }

            // Font size stepper
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Rounded.PlayArrow, null, tint = Color(0xFF8B949E), modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(16.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(stringResource(R.string.fm_term_font_size), color = Color(0xFFE6EDF3), fontSize = 15.sp)
                    Text("${prefs.fontSizeSp.toInt()}", color = Color(0xFF8B949E), fontSize = 12.5.sp)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color(0xFF23272E))
                            .clickable { onUpdatePrefs { it.copy(fontSizeSp = (it.fontSizeSp - 1f).coerceAtLeast(8f)) } },
                        contentAlignment = Alignment.Center,
                    ) {
                        Text("−", color = Color(0xFFE6EDF3), fontSize = 16.sp, fontWeight = FontWeight.Bold)
                    }
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color(0xFF23272E))
                            .clickable { onUpdatePrefs { it.copy(fontSizeSp = (it.fontSizeSp + 1f).coerceAtMost(24f)) } },
                        contentAlignment = Alignment.Center,
                    ) {
                        Text("+", color = Color(0xFFE6EDF3), fontSize = 16.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }

            HorizontalDivider(thickness = 0.5.dp, color = Color.White.copy(alpha = 0.08f))

            // Keep black theme switch
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onUpdatePrefs { it.copy(keepBlackTheme = !it.keepBlackTheme) } }
                    .padding(horizontal = 18.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(stringResource(R.string.fm_term_keep_black), color = Color(0xFFE6EDF3), fontSize = 15.sp)
                    Text(stringResource(R.string.fm_term_keep_black_desc), color = Color(0xFF8B949E), fontSize = 12.sp)
                }
                Switch(
                    checked = prefs.keepBlackTheme,
                    onCheckedChange = { checked -> onUpdatePrefs { it.copy(keepBlackTheme = checked) } },
                    colors = SwitchDefaults.colors(checkedTrackColor = Color(0xFF2196F3)),
                )
            }

            // Double confirm to exit switch
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onUpdatePrefs { it.copy(doubleConfirmExit = !it.doubleConfirmExit) } }
                    .padding(horizontal = 18.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(stringResource(R.string.fm_term_double_confirm), color = Color(0xFFE6EDF3), fontSize = 15.sp)
                    Text(stringResource(R.string.fm_term_double_confirm_desc), color = Color(0xFF8B949E), fontSize = 12.sp)
                }
                Switch(
                    checked = prefs.doubleConfirmExit,
                    onCheckedChange = { checked -> onUpdatePrefs { it.copy(doubleConfirmExit = checked) } },
                    colors = SwitchDefaults.colors(checkedTrackColor = Color(0xFF2196F3)),
                )
            }

            HorizontalDivider(thickness = 0.5.dp, color = Color.White.copy(alpha = 0.08f))

            // Terminal Expansion Pack status
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Rounded.Extension, null, tint = if (expansionPackLabel != null) Color(0xFF56D364) else Color(0xFF8B949E), modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(16.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(stringResource(R.string.fm_term_expansion_pack), color = Color(0xFFE6EDF3), fontSize = 15.sp)
                    Text(
                        text = if (expansionPackLabel != null) {
                            stringResource(R.string.fm_term_expansion_ready, expansionPackLabel)
                        } else {
                            stringResource(R.string.fm_term_expansion_none)
                        },
                        color = if (expansionPackLabel != null) Color(0xFF56D364) else Color(0xFF8B949E),
                        fontSize = 12.sp,
                    )
                }
            }
        }
    }
}
