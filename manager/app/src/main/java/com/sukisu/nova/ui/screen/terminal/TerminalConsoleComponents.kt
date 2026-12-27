package com.sukisu.nova.ui.screen.terminal

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sukisu.nova.R
import com.sukisu.nova.ui.theme.LocalBackgroundImagePath
import com.sukisu.nova.ui.util.ShellHighlightColors
import com.sukisu.nova.ui.util.rememberShellHighlight

internal object TerminalPalette {
    val ConsoleBackground = Color(0xFF0E1116)
    val ConsoleBorder = Color.White.copy(alpha = 0.12f)
    val RootGreen = Color(0xFF3FB950)
    val UserBlue = Color(0xFF58A6FF)
    val StdoutText = Color(0xFFE6EDF3)
    val StderrRed = Color(0xFFFF7B72)
    val SystemCyan = Color(0xFF79C0FF)
    val ExitAmber = Color(0xFFFFA657)
    val MutedText = Color(0xFF8B949E)
    val ChipSurface = Color.White.copy(alpha = 0.08f)
    val ChipBorder = Color.White.copy(alpha = 0.14f)
}

internal fun shortenTerminalPath(path: String): String {
    if (path.isBlank()) return "/"
    if (path.length <= 22) return path
    val segments = path.split('/').filter { it.isNotEmpty() }
    return if (segments.size <= 2) path else "…/${segments.takeLast(2).joinToString("/")}"
}

@Composable
internal fun TerminalConsoleSurface(
    state: TerminalUiState,
    onCopyLine: (String) -> Unit,
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 18.dp,
) {
    val hasCustomBackground = LocalBackgroundImagePath.current.isNotEmpty()
    val shape = remember(cornerRadius) { RoundedCornerShape(cornerRadius) }
    val bgColor = if (hasCustomBackground) {
        TerminalPalette.ConsoleBackground.copy(alpha = 0.86f)
    } else {
        TerminalPalette.ConsoleBackground
    }
    val listState = rememberLazyListState()
    val highlightColors = remember {
        ShellHighlightColors.forBackground(TerminalPalette.ConsoleBackground)
    }
    val isNearBottom by remember {
        derivedStateOf {
            val info = listState.layoutInfo
            val lastVisible = info.visibleItemsInfo.lastOrNull()?.index ?: 0
            info.totalItemsCount == 0 || lastVisible >= info.totalItemsCount - 3
        }
    }
    val newestLine = state.lines.lastOrNull()

    LaunchedEffect(newestLine?.id) {
        val lastIndex = state.lines.lastIndex
        if (lastIndex >= 0 && (isNearBottom || newestLine?.kind == TerminalLineKind.COMMAND || newestLine?.kind == TerminalLineKind.SYSTEM)) {
            listState.scrollToItem(lastIndex)
        }
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(bgColor)
            .border(0.75.dp, TerminalPalette.ConsoleBorder, shape),
    ) {
        if (state.lines.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = stringResource(R.string.terminal_empty_hint),
                    color = TerminalPalette.MutedText,
                    fontSize = 13.sp,
                    fontFamily = FontFamily.Monospace,
                    textAlign = TextAlign.Center,
                )
            }
        } else {
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                items(
                    items = state.lines,
                    key = { it.id },
                ) { line ->
                    TerminalLineRow(
                        line = line,
                        highlightColors = highlightColors,
                        onCopyLine = onCopyLine,
                    )
                }
            }
        }

        AnimatedVisibility(
            visible = state.isRunningCommand || state.isSwitchingShell,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(10.dp),
        ) {
            val pulse by rememberInfiniteTransition(label = "terminal_busy_pulse").animateFloat(
                initialValue = 0.35f,
                targetValue = 1f,
                animationSpec = infiniteRepeatable(
                    animation = tween(durationMillis = 600),
                    repeatMode = RepeatMode.Reverse,
                ),
                label = "terminal_busy_alpha",
            )
            val indicatorColor = if (state.isRootEnabled) TerminalPalette.RootGreen else TerminalPalette.UserBlue
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .alpha(pulse)
                    .clip(CircleShape)
                    .background(indicatorColor),
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun TerminalLineRow(
    line: TerminalLine,
    highlightColors: ShellHighlightColors,
    onCopyLine: (String) -> Unit,
) {
    val haptic = LocalHapticFeedback.current
    val baseStyle = TextStyle(
        fontFamily = FontFamily.Monospace,
        fontSize = 12.5.sp,
        lineHeight = 18.sp,
    )

    val plainForCopy = remember(line.kind, line.isRoot, line.text) {
        when (line.kind) {
            TerminalLineKind.COMMAND -> (if (line.isRoot) "# " else "$ ") + line.text
            else -> stripAnsi(line.text)
        }
    }

    val rowModifier = Modifier
        .fillMaxWidth()
        .clip(RoundedCornerShape(4.dp))
        .combinedClickable(
            onClick = {},
            onLongClick = {
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                onCopyLine(plainForCopy)
            },
        )
        .padding(vertical = 1.dp, horizontal = 2.dp)

    when (line.kind) {
        TerminalLineKind.COMMAND -> {
            val highlightedCmd = rememberShellHighlight(line.text, highlightColors)
            val promptColor = if (line.isRoot) TerminalPalette.RootGreen else TerminalPalette.UserBlue
            val dirPrefix = line.promptDir?.let { shortenTerminalPath(it) + " " }.orEmpty()
            val promptSymbol = if (line.isRoot) "# " else "$ "
            val annotated = buildAnnotatedString {
                if (dirPrefix.isNotEmpty()) {
                    withStyle(SpanStyle(color = TerminalPalette.MutedText, fontWeight = FontWeight.Medium)) {
                        append(dirPrefix)
                    }
                }
                withStyle(SpanStyle(color = promptColor, fontWeight = FontWeight.Bold)) {
                    append(promptSymbol)
                }
                append(highlightedCmd)
            }
            Text(
                text = annotated,
                style = baseStyle.copy(color = TerminalPalette.StdoutText),
                modifier = rowModifier,
            )
        }

        TerminalLineKind.STDOUT -> {
            val styled = remember(line.text) {
                parseAnsiToAnnotatedString(line.text, TerminalPalette.StdoutText)
            }
            Text(
                text = styled,
                style = baseStyle.copy(color = TerminalPalette.StdoutText),
                modifier = rowModifier,
            )
        }

        TerminalLineKind.STDERR -> {
            Text(
                text = remember(line.text) { stripAnsi(line.text) },
                style = baseStyle.copy(color = TerminalPalette.StderrRed),
                modifier = rowModifier,
            )
        }

        TerminalLineKind.SYSTEM -> {
            Text(
                text = line.text,
                style = baseStyle.copy(
                    color = TerminalPalette.SystemCyan,
                    fontWeight = FontWeight.SemiBold,
                ),
                modifier = rowModifier,
            )
        }

        TerminalLineKind.EXIT_ERROR -> {
            Text(
                text = line.text,
                style = baseStyle.copy(
                    color = TerminalPalette.ExitAmber,
                    fontWeight = FontWeight.Medium,
                ),
                modifier = rowModifier,
            )
        }
    }
}

private val QuickInsertTokens = listOf("/", "-", "|", "&&", ">", "~", "*", "\"", "id", "pwd")

@Composable
internal fun TerminalQuickKeyBar(
    isRunning: Boolean,
    isRootEnabled: Boolean,
    chipBackground: Color,
    chipBorder: Color,
    chipContentColor: Color,
    onInterrupt: () -> Unit,
    onHistoryPrev: () -> Unit,
    onHistoryNext: () -> Unit,
    onInsertToken: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptic = LocalHapticFeedback.current
    val scrollState = rememberScrollState()
    val pillShape = RoundedCornerShape(10.dp)

    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(scrollState),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (isRunning) {
            Box(
                modifier = Modifier
                    .heightIn(min = 32.dp)
                    .clip(pillShape)
                    .background(TerminalPalette.StderrRed.copy(alpha = 0.2f))
                    .border(0.75.dp, TerminalPalette.StderrRed.copy(alpha = 0.55f), pillShape)
                    .clickable {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onInterrupt()
                    }
                    .padding(horizontal = 10.dp, vertical = 5.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "^C",
                    color = TerminalPalette.StderrRed,
                    fontSize = 12.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                )
            }
        }

        Box(
            modifier = Modifier
                .size(width = 36.dp, height = 32.dp)
                .clip(pillShape)
                .background(chipBackground)
                .border(0.5.dp, chipBorder, pillShape)
                .clickable {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onHistoryPrev()
                },
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Rounded.KeyboardArrowUp,
                contentDescription = stringResource(R.string.terminal_history_prev),
                tint = chipContentColor,
                modifier = Modifier.size(18.dp),
            )
        }

        Box(
            modifier = Modifier
                .size(width = 36.dp, height = 32.dp)
                .clip(pillShape)
                .background(chipBackground)
                .border(0.5.dp, chipBorder, pillShape)
                .clickable {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onHistoryNext()
                },
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Rounded.KeyboardArrowDown,
                contentDescription = stringResource(R.string.terminal_history_next),
                tint = chipContentColor,
                modifier = Modifier.size(18.dp),
            )
        }

        val accentTint = if (isRootEnabled) TerminalPalette.RootGreen else TerminalPalette.UserBlue
        QuickInsertTokens.forEach { token ->
            val isCmdChip = token == "id" || token == "pwd"
            Box(
                modifier = Modifier
                    .heightIn(min = 32.dp)
                    .clip(pillShape)
                    .background(if (isCmdChip) accentTint.copy(alpha = 0.14f) else chipBackground)
                    .border(
                        width = 0.5.dp,
                        color = if (isCmdChip) accentTint.copy(alpha = 0.4f) else chipBorder,
                        shape = pillShape,
                    )
                    .clickable {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onInsertToken(token)
                    }
                    .padding(horizontal = 10.dp, vertical = 5.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = token,
                    color = if (isCmdChip) accentTint else chipContentColor,
                    fontSize = 12.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = if (isCmdChip) FontWeight.SemiBold else FontWeight.Medium,
                )
            }
        }
    }
}

@Composable
internal fun TerminalInputBar(
    inputState: TextFieldState,
    isRootEnabled: Boolean,
    isRunning: Boolean,
    isSwitching: Boolean,
    containerColor: Color,
    borderColor: Color,
    textColor: Color,
    hintColor: Color,
    actionButtonColor: Color,
    onSubmit: () -> Unit,
    onInterrupt: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(16.dp)
    val promptColor = if (isRootEnabled) TerminalPalette.RootGreen else TerminalPalette.UserBlue
    val promptText = if (isRootEnabled) "#" else "$"
    val hasInput = inputState.text.isNotEmpty()
    val showStopAction = isRunning && !hasInput
    val hint = stringResource(
        if (isRunning) R.string.terminal_stdin_hint else R.string.terminal_input_hint,
    )

    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(containerColor)
            .border(0.75.dp, borderColor, shape)
            .padding(start = 14.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = promptText,
            color = promptColor,
            fontSize = 16.sp,
            fontWeight = FontWeight.Bold,
            fontFamily = FontFamily.Monospace,
        )

        Box(
            modifier = Modifier
                .weight(1f)
                .heightIn(min = 36.dp),
            contentAlignment = Alignment.CenterStart,
        ) {
            BasicTextField(
                state = inputState,
                enabled = !isSwitching,
                lineLimits = TextFieldLineLimits.SingleLine,
                textStyle = TextStyle(
                    color = textColor,
                    fontSize = 14.sp,
                    fontFamily = FontFamily.Monospace,
                ),
                cursorBrush = SolidColor(promptColor),
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.None,
                    autoCorrectEnabled = false,
                    keyboardType = KeyboardType.Ascii,
                    imeAction = ImeAction.Send,
                ),
                onKeyboardAction = { onSubmit() },
                modifier = Modifier.fillMaxWidth(),
                decorator = { innerField ->
                    Box(contentAlignment = Alignment.CenterStart) {
                        if (!hasInput) {
                            Text(
                                text = hint,
                                color = hintColor,
                                fontSize = 13.sp,
                                fontFamily = FontFamily.Monospace,
                                maxLines = 1,
                            )
                        }
                        innerField()
                    }
                },
            )
        }

        val buttonBg = when {
            showStopAction -> TerminalPalette.StderrRed
            !isSwitching && (hasInput || isRunning) -> actionButtonColor
            else -> actionButtonColor.copy(alpha = 0.35f)
        }
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(buttonBg)
                .clickable(enabled = !isSwitching && (showStopAction || hasInput)) {
                    if (showStopAction) onInterrupt() else onSubmit()
                },
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = if (showStopAction) Icons.Rounded.Stop else Icons.AutoMirrored.Rounded.Send,
                contentDescription = stringResource(
                    if (showStopAction) R.string.terminal_action_stop else R.string.terminal_action_run,
                ),
                tint = Color.White,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}
