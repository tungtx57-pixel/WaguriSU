package com.sukisu.nova.ui.screen.terminal

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.add
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.captionBar
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sukisu.nova.R
import com.sukisu.nova.ui.component.material.ExpressiveScaffold
import com.sukisu.nova.ui.component.material.ExpressiveSwitch
import com.sukisu.nova.ui.component.material.TonalCard
import com.sukisu.nova.ui.component.material.TopAppBar
import com.sukisu.nova.ui.component.material.TopBarBackButton
import com.sukisu.nova.ui.component.material.expressiveTopAppBarColors
import com.sukisu.nova.ui.component.statustag.StatusTag
import com.sukisu.nova.ui.theme.LocalBackgroundImagePath
import com.sukisu.nova.ui.theme.isInDarkTheme

@Composable
fun TerminalScreenMaterial(
    state: TerminalUiState,
    actions: TerminalActions,
) {
    val hasCustomBackground = LocalBackgroundImagePath.current.isNotEmpty()
    val colors = MaterialTheme.colorScheme
    val isDark = isInDarkTheme()
    val haptic = LocalHapticFeedback.current
    val layoutDirection = LocalLayoutDirection.current
    val inputState = remember { TextFieldState() }

    val rootColor = if (isDark) Color(0xFF3FB950) else Color(0xFF1F883D)
    val statusColor = if (state.isRootEnabled) rootColor else colors.primary

    val submitCommand: () -> Unit = {
        val text = inputState.text.toString()
        if (text.isNotBlank() || state.isRunningCommand) {
            actions.onRunCommand(text)
            inputState.clearText()
        }
    }

    val insertToken: (String) -> Unit = { token ->
        inputState.edit {
            val start = selection.min.coerceIn(0, length)
            val end = selection.max.coerceIn(start, length)
            replace(start, end, token)
            selection = TextRange(start + token.length)
        }
    }

    ExpressiveScaffold(
        containerColor = if (hasCustomBackground) Color.Transparent else colors.surfaceContainer,
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.terminal_title)) },
                subtitle = {
                    Text(
                        text = shortenTerminalPath(state.currentDir),
                        fontFamily = FontFamily.Monospace,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                navigationIcon = {
                    TopBarBackButton(onClick = actions.onBack)
                },
                actions = {
                    IconButton(onClick = actions.onCopyOutput) {
                        Icon(
                            imageVector = Icons.Rounded.ContentCopy,
                            contentDescription = stringResource(R.string.terminal_action_copy),
                        )
                    }
                    IconButton(onClick = actions.onClear) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteSweep,
                            contentDescription = stringResource(R.string.terminal_action_clear),
                        )
                    }
                    IconButton(onClick = actions.onRestartSession) {
                        Icon(
                            imageVector = Icons.Rounded.RestartAlt,
                            contentDescription = stringResource(R.string.terminal_action_restart),
                        )
                    }
                },
                colors = expressiveTopAppBarColors(),
            )
        },
        contentWindowInsets = WindowInsets.systemBars.add(WindowInsets.displayCutout)
            .only(WindowInsetsSides.Horizontal),
    ) { innerPadding ->
        val bottomInsets = WindowInsets.ime.union(WindowInsets.navigationBars).union(WindowInsets.captionBar)
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(
                    top = innerPadding.calculateTopPadding() + 8.dp,
                    start = innerPadding.calculateStartPadding(layoutDirection) + 16.dp,
                    end = innerPadding.calculateEndPadding(layoutDirection) + 16.dp,
                )
                .windowInsetsPadding(bottomInsets)
                .padding(bottom = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            TonalCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AdminPanelSettings,
                        contentDescription = stringResource(R.string.terminal_root_switch_title),
                        tint = statusColor,
                        modifier = Modifier.size(24.dp),
                    )
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(3.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                text = stringResource(R.string.terminal_root_switch_title),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = colors.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            StatusTag(
                                label = if (state.isRootEnabled) {
                                    "# ${stringResource(R.string.terminal_root_mode_badge)}"
                                } else {
                                    "$ ${stringResource(R.string.terminal_user_mode_badge)}"
                                },
                                backgroundColor = statusColor.copy(alpha = 0.16f),
                                contentColor = statusColor,
                            )
                        }
                        Text(
                            text = if (state.isSwitchingShell) {
                                stringResource(R.string.terminal_switching_shell)
                            } else {
                                "${state.shellUser} · uid=${state.shellUid} · ${shortenTerminalPath(state.currentDir)}"
                            },
                            fontSize = 11.5.sp,
                            fontFamily = FontFamily.Monospace,
                            color = colors.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    ExpressiveSwitch(
                        checked = state.isRootEnabled,
                        enabled = !state.isSwitchingShell,
                        onCheckedChange = { enabled ->
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            actions.onToggleRoot(enabled)
                        },
                    )
                }
            }

            TerminalConsoleSurface(
                state = state,
                onCopyLine = actions.onCopyLine,
                cornerRadius = 20.dp,
                modifier = Modifier.weight(1f),
            )

            TonalCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    TerminalQuickKeyBar(
                        isRunning = state.isRunningCommand,
                        isRootEnabled = state.isRootEnabled,
                        chipBackground = colors.surfaceContainerHigh,
                        chipBorder = colors.outlineVariant,
                        chipContentColor = colors.onSurface,
                        onInterrupt = actions.onInterrupt,
                        onHistoryPrev = {
                            inputState.setTextAndPlaceCursorAtEnd(
                                actions.onHistoryPrev(inputState.text.toString()),
                            )
                        },
                        onHistoryNext = {
                            inputState.setTextAndPlaceCursorAtEnd(actions.onHistoryNext())
                        },
                        onInsertToken = insertToken,
                    )
                    TerminalInputBar(
                        inputState = inputState,
                        isRootEnabled = state.isRootEnabled,
                        isRunning = state.isRunningCommand,
                        isSwitching = state.isSwitchingShell,
                        containerColor = colors.surfaceContainerHigh,
                        borderColor = colors.outlineVariant,
                        textColor = colors.onSurface,
                        hintColor = colors.onSurfaceVariant,
                        actionButtonColor = statusColor,
                        onSubmit = submitCommand,
                        onInterrupt = actions.onInterrupt,
                    )
                }
            }
        }
    }
}
