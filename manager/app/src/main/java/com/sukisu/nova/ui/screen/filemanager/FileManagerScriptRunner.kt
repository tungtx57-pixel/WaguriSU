package com.sukisu.nova.ui.screen.filemanager

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.clearText
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.sukisu.nova.R
import com.sukisu.nova.ui.component.rememberControlledTextFieldState
import kotlinx.coroutines.delay
import java.util.Locale

@Composable
internal fun FmScriptActionDialog(
    dlg: FileManagerDialog.ScriptAction,
    theme: FileManagerTheme,
    onDismiss: () -> Unit,
    onUpdatePrefs: (ScriptEnvMode?, Boolean?, RcRunMode?, Boolean) -> Unit,
    onEdit: (FileEntry) -> Unit,
    onExecute: (FileEntry, ScriptEnvMode, Boolean, RcRunMode) -> Unit,
) {
    val isRc = remember(dlg.entry.name) { FileSystemEngine.isRcFile(dlg.entry.name) }
    val warnColor = if (theme.isDark) Color(0xFFFF5252) else Color(0xFFD32F2F)
    val panelColor = if (theme.isDark) Color(0xFF2B2B2E) else theme.cardHighColor
    val headerColor = if (theme.isDark) Color(0xFF3A3A3C) else theme.dialogColor
    val dividerColor = if (theme.isDark) Color.White.copy(alpha = 0.12f) else theme.borderColor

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
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .widthIn(max = 420.dp)
                .clip(RoundedCornerShape(14.dp))
                .border(0.6.dp, dividerColor, RoundedCornerShape(14.dp)),
        ) {
            // Top action card (matches MT Manager dialog layout)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(headerColor)
                    .padding(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = dlg.entry.name,
                    color = theme.onSurface,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = stringResource(R.string.fm_script_select_action),
                    color = theme.onSurfaceVariant,
                    fontSize = 14.sp,
                )
                AnimatedVisibility(
                    visible = dlg.executeAsRoot,
                    enter = fadeIn() + expandVertically(),
                    exit = fadeOut() + shrinkVertically(),
                ) {
                    Text(
                        text = stringResource(R.string.fm_script_root_warning),
                        color = warnColor,
                        fontSize = 12.5.sp,
                        lineHeight = 17.sp,
                    )
                }

                Spacer(modifier = Modifier.height(6.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    ScriptActionButton(
                        label = stringResource(R.string.fm_script_preferences),
                        color = theme.accentColor,
                        onClick = { onUpdatePrefs(null, null, null, true) },
                    )
                    Spacer(modifier = Modifier.weight(1f))
                    ScriptActionButton(
                        label = stringResource(R.string.fm_script_edit),
                        color = theme.accentColor,
                        onClick = {
                            onDismiss()
                            onEdit(dlg.entry)
                        },
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    ScriptActionButton(
                        label = stringResource(R.string.fm_script_execute),
                        color = theme.accentColor,
                        bold = true,
                        onClick = {
                            onExecute(dlg.entry, dlg.envMode, dlg.executeAsRoot, dlg.rcMode)
                        },
                    )
                }
            }

            // Attached Preferences Drawer
            AnimatedVisibility(
                visible = dlg.showPreferences,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut(),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(panelColor),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(0.8.dp)
                            .background(dividerColor),
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onUpdatePrefs(ScriptEnvMode.SYSTEM, null, null, false) }
                            .padding(start = 20.dp, end = 12.dp, top = 6.dp, bottom = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = stringResource(R.string.fm_script_env_system),
                            color = theme.onSurface,
                            fontSize = 14.sp,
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
                            .padding(start = 20.dp, end = 12.dp, top = 6.dp, bottom = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = stringResource(R.string.fm_script_env_ext),
                            color = theme.onSurface,
                            fontSize = 14.sp,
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

                    if (isRc) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(0.6.dp)
                                .background(dividerColor),
                        )
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text(
                                text = stringResource(R.string.fm_script_rc_mode),
                                color = theme.onSurfaceVariant,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium,
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                RcModeChip(
                                    label = stringResource(R.string.fm_rc_mode_auto),
                                    selected = dlg.rcMode == RcRunMode.AUTO,
                                    theme = theme,
                                    modifier = Modifier.weight(1f),
                                ) { onUpdatePrefs(null, null, RcRunMode.AUTO, false) }
                                RcModeChip(
                                    label = stringResource(R.string.fm_rc_mode_shell),
                                    selected = dlg.rcMode == RcRunMode.SHELL,
                                    theme = theme,
                                    modifier = Modifier.weight(1f),
                                ) { onUpdatePrefs(null, null, RcRunMode.SHELL, false) }
                                RcModeChip(
                                    label = stringResource(R.string.fm_rc_mode_init),
                                    selected = dlg.rcMode == RcRunMode.INIT_RC,
                                    theme = theme,
                                    modifier = Modifier.weight(1f),
                                ) { onUpdatePrefs(null, null, RcRunMode.INIT_RC, false) }
                            }
                        }
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(0.8.dp)
                            .background(dividerColor),
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onUpdatePrefs(null, !dlg.executeAsRoot, null, false) }
                            .padding(start = 20.dp, end = 12.dp, top = 8.dp, bottom = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = stringResource(R.string.fm_script_exec_root),
                            color = theme.onSurface,
                            fontSize = 14.sp,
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
                }
            }
        }
    }
}

@Composable
private fun ScriptActionButton(
    label: String,
    color: Color,
    bold: Boolean = false,
    onClick: () -> Unit,
) {
    Text(
        text = label,
        color = color,
        fontSize = 13.sp,
        fontWeight = if (bold) FontWeight.Bold else FontWeight.SemiBold,
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 10.dp),
    )
}

@Composable
private fun RcModeChip(
    label: String,
    selected: Boolean,
    theme: FileManagerTheme,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(if (selected) theme.accentColor.copy(alpha = 0.22f) else Color.Transparent)
            .border(
                width = 0.8.dp,
                color = if (selected) theme.accentColor else theme.borderColor,
                shape = RoundedCornerShape(8.dp),
            )
            .clickable(onClick = onClick)
            .padding(vertical = 7.dp, horizontal = 4.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            color = if (selected) theme.accentColor else theme.onSurfaceVariant,
            fontSize = 11.5.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
internal fun FileManagerScriptRunnerOverlay(
    runner: ScriptRunnerState,
    theme: FileManagerTheme,
    topPadding: Dp,
    onSendInput: (String, Boolean) -> Unit,
    onStop: () -> Unit,
    onRerun: () -> Unit,
    onCopyOutput: (String) -> Unit,
    onSaveLog: () -> Unit,
    onClear: () -> Unit,
    onClose: () -> Unit,
) {
    var fontSizeSp by remember { mutableFloatStateOf(12f) }
    var stdinText by remember { mutableStateOf("") }
    var showStopConfirm by remember { mutableStateOf(false) }
    var nowMs by remember(runner.startedAtMs) { mutableLongStateOf(System.currentTimeMillis()) }

    val listState = rememberLazyListState()
    val horizontalScroll = rememberScrollState()
    val bottomInsets = WindowInsets.ime.union(WindowInsets.navigationBars).union(WindowInsets.captionBar)

    LaunchedEffect(runner.isRunning, runner.startedAtMs) {
        while (runner.isRunning) {
            nowMs = System.currentTimeMillis()
            delay(500L)
        }
        nowMs = runner.finishedAtMs ?: System.currentTimeMillis()
    }

    val totalItems = runner.lines.size + if (runner.partialLine.isNotEmpty()) 1 else 0
    LaunchedEffect(totalItems, runner.partialLine) {
        if (totalItems > 0) {
            listState.scrollToItem(totalItems - 1)
        }
    }

    val elapsedSec = ((if (runner.isRunning) nowMs else (runner.finishedAtMs ?: nowMs)) - runner.startedAtMs)
        .coerceAtLeast(0L) / 1000L
    val elapsedLabel = String.format(Locale.ROOT, "%02d:%02d", elapsedSec / 60L, elapsedSec % 60L)

    val statusColor = when {
        runner.isRunning -> Color(0xFF58A6FF)
        runner.wasStopped -> Color(0xFFD29922)
        runner.exitCode == 0 -> Color(0xFF3FB950)
        else -> Color(0xFFFF7B72)
    }
    val statusText = when {
        runner.isRunning -> stringResource(R.string.fm_script_running)
        runner.wasStopped -> stringResource(R.string.fm_script_stopped)
        runner.exitCode == 0 -> stringResource(R.string.fm_script_finished_ok)
        else -> stringResource(R.string.fm_script_finished_err, runner.exitCode ?: -1)
    }

    val requestClose = {
        if (runner.isRunning) {
            showStopConfirm = true
        } else {
            onClose()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF0D1117))
            .padding(top = topPadding)
            .windowInsetsPadding(bottomInsets),
    ) {
        // Header bar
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
                    .size(32.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(onClick = requestClose)
                    .padding(6.dp),
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = runner.title,
                    color = Color(0xFFE6EDF3),
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    RunnerBadge(
                        text = if (runner.asRoot) "ROOT" else "USER",
                        color = if (runner.asRoot) Color(0xFF3FB950) else Color(0xFF8B949E),
                    )
                    RunnerBadge(
                        text = if (runner.envMode == ScriptEnvMode.EXTENSION_PACK) {
                            stringResource(R.string.fm_script_env_tag_ext)
                        } else {
                            stringResource(R.string.fm_script_env_tag_sys)
                        },
                        color = Color(0xFF58A6FF),
                    )
                    if (runner.resolvedModeLabel.isNotEmpty()) {
                        RunnerBadge(text = runner.resolvedModeLabel, color = Color(0xFFD2A8FF))
                    }
                    Text(
                        text = elapsedLabel,
                        color = Color(0xFF8B949E),
                        fontSize = 10.5.sp,
                        fontFamily = FontFamily.Monospace,
                    )
                }
            }
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(statusColor.copy(alpha = 0.16f))
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                if (runner.isRunning) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(11.dp),
                        strokeWidth = 1.6.dp,
                        color = statusColor,
                    )
                }
                Text(
                    text = statusText,
                    color = statusColor,
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                )
            }
        }

        // Toolbar row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color(0xFF161B22))
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 10.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (runner.isRunning) {
                ConsoleToolPill(
                    label = stringResource(R.string.fm_script_stop),
                    icon = Icons.Rounded.Stop,
                    tint = Color(0xFFFF7B72),
                    onClick = onStop,
                )
            } else {
                ConsoleToolPill(
                    label = stringResource(R.string.fm_script_rerun),
                    icon = Icons.Rounded.Refresh,
                    tint = Color(0xFF58A6FF),
                    onClick = onRerun,
                )
            }
            ConsoleToolPill(
                label = stringResource(R.string.terminal_action_copy),
                icon = Icons.Rounded.ContentCopy,
                tint = Color(0xFFD0D7DE),
                onClick = {
                    val text = buildString {
                        for (line in runner.lines) append(line.text).append('\n')
                        if (runner.partialLine.isNotEmpty()) append(runner.partialLine)
                    }
                    onCopyOutput(text)
                },
            )
            ConsoleToolPill(
                label = stringResource(R.string.fm_script_save_log),
                icon = Icons.Rounded.Save,
                tint = Color(0xFFD0D7DE),
                onClick = onSaveLog,
            )
            ConsoleToolPill(
                label = stringResource(R.string.terminal_action_clear),
                icon = Icons.Rounded.DeleteOutline,
                tint = Color(0xFFD0D7DE),
                onClick = onClear,
            )
            ConsoleTextPill("A-") { fontSizeSp = (fontSizeSp - 1f).coerceAtLeast(9f) }
            ConsoleTextPill("A+") { fontSizeSp = (fontSizeSp + 1f).coerceAtMost(20f) }
        }

        Box(modifier = Modifier.fillMaxWidth().height(0.5.dp).background(Color.White.copy(alpha = 0.1f)))

        // Live streaming output
        LazyColumn(
            state = listState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .horizontalScroll(horizontalScroll)
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            items(runner.lines, key = { it.id }) { line ->
                val color = when (line.kind) {
                    ScriptOutputKind.STDOUT -> Color(0xFFE6EDF3)
                    ScriptOutputKind.STDERR -> Color(0xFFFF7B72)
                    ScriptOutputKind.INPUT -> Color(0xFF58A6FF)
                    ScriptOutputKind.SYSTEM -> Color(0xFF8B949E)
                }
                Text(
                    text = line.text,
                    color = color,
                    fontSize = fontSizeSp.sp,
                    lineHeight = (fontSizeSp * 1.42f).sp,
                    fontFamily = FontFamily.Monospace,
                    softWrap = false,
                )
            }
            if (runner.partialLine.isNotEmpty()) {
                item(key = "partial_line") {
                    Text(
                        text = "${runner.partialLine}▌",
                        color = Color(0xFFE6EDF3),
                        fontSize = fontSizeSp.sp,
                        lineHeight = (fontSizeSp * 1.42f).sp,
                        fontFamily = FontFamily.Monospace,
                        softWrap = false,
                    )
                }
            }
        }

        // Interactive stdin bar (while running)
        if (runner.isRunning) {
            Box(modifier = Modifier.fillMaxWidth().height(0.5.dp).background(Color.White.copy(alpha = 0.1f)))
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFF161B22))
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    ConsoleTextPill("Enter") { onSendInput("", true) }
                    listOf("y", "n", "1", "2", "3", "0").forEach { key ->
                        ConsoleTextPill(key) { onSendInput(key, true) }
                    }
                    ConsoleTextPill("Ctrl+C", tint = Color(0xFFFF7B72)) { onStop() }
                }

                val inputState = rememberControlledTextFieldState(stdinText) { stdinText = it }
                val submitInput: () -> Unit = {
                    val value = stdinText
                    inputState.clearText()
                    stdinText = ""
                    onSendInput(value, true)
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color(0xFF0D1117))
                            .border(0.6.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(8.dp))
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                    ) {
                        BasicTextField(
                            state = inputState,
                            lineLimits = TextFieldLineLimits.SingleLine,
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                            onKeyboardAction = { submitInput() },
                            textStyle = TextStyle(
                                color = Color(0xFFE6EDF3),
                                fontSize = 13.sp,
                                fontFamily = FontFamily.Monospace,
                            ),
                            cursorBrush = SolidColor(Color(0xFF58A6FF)),
                            modifier = Modifier.fillMaxWidth(),
                            decorator = { inner ->
                                if (stdinText.isEmpty()) {
                                    Text(
                                        text = stringResource(R.string.fm_script_input_hint),
                                        color = Color(0xFF6E7681),
                                        fontSize = 12.sp,
                                    )
                                }
                                inner()
                            },
                        )
                    }
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color(0xFF58A6FF).copy(alpha = 0.2f))
                            .clickable(onClick = submitInput),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.Send,
                            contentDescription = null,
                            tint = Color(0xFF58A6FF),
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }
        }
    }

    if (showStopConfirm) {
        FmAlertDialog(
            theme = theme,
            onDismissRequest = { showStopConfirm = false },
            title = { Text(stringResource(R.string.fm_script_stop_close_title)) },
            text = { Text(stringResource(R.string.fm_script_stop_close_msg)) },
            confirmButton = {
                FmDialogTextButton(
                    label = stringResource(R.string.fm_script_stop_and_close),
                    color = theme.errorColor,
                ) {
                    showStopConfirm = false
                    onClose()
                }
            },
            dismissButton = {
                FmDialogTextButton(
                    label = stringResource(R.string.cancel),
                    color = theme.accentColor,
                ) {
                    showStopConfirm = false
                }
            },
        )
    }
}

@Composable
private fun RunnerBadge(text: String, color: Color) {
    Text(
        text = text,
        color = color,
        fontSize = 9.5.sp,
        fontWeight = FontWeight.Bold,
        fontFamily = FontFamily.Monospace,
        modifier = Modifier
            .clip(RoundedCornerShape(4.dp))
            .background(color.copy(alpha = 0.16f))
            .padding(horizontal = 5.dp, vertical = 1.dp),
    )
}

@Composable
private fun ConsoleToolPill(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    tint: Color,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(7.dp))
            .background(tint.copy(alpha = 0.14f))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(14.dp))
        Text(label, color = tint, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun ConsoleTextPill(
    label: String,
    tint: Color = Color(0xFFD0D7DE),
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(7.dp))
            .background(Color.White.copy(alpha = 0.08f))
            .border(0.5.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(7.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 9.dp, vertical = 5.dp),
    ) {
        Text(label, color = tint, fontSize = 11.sp, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Medium)
    }
}
