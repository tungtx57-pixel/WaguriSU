package com.sukisu.nova.ui.screen.terminal

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.captionBar
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sukisu.nova.R
import com.sukisu.nova.ui.component.bottombar.miuixSafeInsets
import com.sukisu.nova.ui.component.miuix.AppScaffold
import com.sukisu.nova.ui.component.miuix.SmallTopAppBar
import com.sukisu.nova.ui.kaorios.KaoriosCard
import com.sukisu.nova.ui.kaorios.KaoriosStatusPill
import com.sukisu.nova.ui.kaorios.KaoriosTokens
import com.sukisu.nova.ui.kaorios.kaoriosAccentColor
import com.sukisu.nova.ui.kaorios.kaoriosCardBorderColor
import com.sukisu.nova.ui.kaorios.kaoriosCardContainerColor
import com.sukisu.nova.ui.theme.LocalBackgroundImagePath
import com.sukisu.nova.ui.theme.LocalEnableBlur
import com.sukisu.nova.ui.theme.isInDarkTheme
import com.sukisu.nova.ui.util.BlurredBar
import com.sukisu.nova.ui.util.rememberBlurBackdrop
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Switch
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.glass.GlassIconButton
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Back
import top.yukonga.miuix.kmp.icon.symbol.Copy
import top.yukonga.miuix.kmp.icon.symbol.Delete
import top.yukonga.miuix.kmp.icon.symbol.Refresh
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.theme.MiuixTheme.colorScheme

@Composable
fun TerminalScreenKaoriosMiuix(
    state: TerminalUiState,
    actions: TerminalActions,
) {
    val enableBlur = LocalEnableBlur.current
    val backdrop = rememberBlurBackdrop(enableBlur)
    val hasCustomBackground = LocalBackgroundImagePath.current.isNotEmpty()
    val barColor = if (backdrop != null || hasCustomBackground) Color.Transparent else colorScheme.surface
    val accent = kaoriosAccentColor()
    val isDark = isInDarkTheme()
    val haptic = LocalHapticFeedback.current
    val layoutDirection = LocalLayoutDirection.current
    val inputState = remember { TextFieldState() }

    val rootColor = if (isDark) Color(0xFF34C759) else Color(0xFF1F9D45)
    val userColor = accent
    val statusColor = if (state.isRootEnabled) rootColor else userColor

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

    AppScaffold(
        containerColor = if (hasCustomBackground) Color.Transparent else colorScheme.surface,
        topBar = {
            BlurredBar(backdrop = backdrop) {
                SmallTopAppBar(
                    color = barColor,
                    title = stringResource(R.string.terminal_title),
                    subtitle = shortenTerminalPath(state.currentDir),
                    navigationIcon = {
                        GlassIconButton(onClick = actions.onBack) {
                            Icon(
                                modifier = Modifier.graphicsLayer {
                                    if (layoutDirection == LayoutDirection.Rtl) scaleX = -1f
                                },
                                imageVector = MiuixIcons.Symbol.Back.toImageVector(),
                                contentDescription = null,
                                tint = colorScheme.onSurface,
                            )
                        }
                    },
                    actions = {
                        GlassIconButton(onClick = actions.onCopyOutput) {
                            Icon(
                                imageVector = MiuixIcons.Symbol.Copy.toImageVector(),
                                contentDescription = stringResource(R.string.terminal_action_copy),
                                tint = colorScheme.onSurface,
                            )
                        }
                        GlassIconButton(onClick = actions.onClear) {
                            Icon(
                                imageVector = MiuixIcons.Symbol.Delete.toImageVector(),
                                contentDescription = stringResource(R.string.terminal_action_clear),
                                tint = colorScheme.onSurface,
                            )
                        }
                        GlassIconButton(onClick = actions.onRestartSession) {
                            Icon(
                                imageVector = MiuixIcons.Symbol.Refresh.toImageVector(),
                                contentDescription = stringResource(R.string.terminal_action_restart),
                                tint = colorScheme.onSurface,
                            )
                        }
                    },
                )
            }
        },
        popupHost = { },
        contentWindowInsets = miuixSafeInsets().only(WindowInsetsSides.Horizontal),
    ) { innerPadding ->
        val bottomInsets = WindowInsets.ime.union(WindowInsets.navigationBars).union(WindowInsets.captionBar)
        Box(modifier = if (backdrop != null) Modifier.layerBackdrop(backdrop) else Modifier) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(
                        top = innerPadding.calculateTopPadding() + 6.dp,
                        start = innerPadding.calculateStartPadding(layoutDirection) + KaoriosTokens.HorizontalPadding.dp,
                        end = innerPadding.calculateEndPadding(layoutDirection) + KaoriosTokens.HorizontalPadding.dp,
                    )
                    .windowInsetsPadding(bottomInsets)
                    .padding(bottom = 10.dp),
                verticalArrangement = Arrangement.spacedBy(KaoriosTokens.GridSpacing.dp),
            ) {
                KaoriosCard(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 11.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        val iconShape = RoundedCornerShape(11.dp)
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(iconShape)
                                .background(statusColor.copy(alpha = 0.16f))
                                .border(0.5.dp, statusColor.copy(alpha = 0.35f), iconShape),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AdminPanelSettings,
                                contentDescription = stringResource(R.string.terminal_root_switch_title),
                                tint = statusColor,
                                modifier = Modifier.size(21.dp),
                            )
                        }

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
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                KaoriosStatusPill(
                                    text = if (state.isRootEnabled) {
                                        "# ${stringResource(R.string.terminal_root_mode_badge)}"
                                    } else {
                                        "$ ${stringResource(R.string.terminal_user_mode_badge)}"
                                    },
                                    containerColor = statusColor.copy(alpha = 0.16f),
                                    contentColor = statusColor,
                                    borderColor = statusColor.copy(alpha = 0.35f),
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
                                color = colorScheme.onSurfaceVariantSummary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }

                        Switch(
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
                    cornerRadius = KaoriosTokens.CardRadius.dp,
                    modifier = Modifier.weight(1f),
                )

                KaoriosCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        TerminalQuickKeyBar(
                            isRunning = state.isRunningCommand,
                            isRootEnabled = state.isRootEnabled,
                            chipBackground = colorScheme.surfaceContainerHigh,
                            chipBorder = kaoriosCardBorderColor(),
                            chipContentColor = colorScheme.onSurface,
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
                            containerColor = kaoriosCardContainerColor(colorScheme.surfaceContainerHigh),
                            borderColor = kaoriosCardBorderColor(),
                            textColor = colorScheme.onSurface,
                            hintColor = colorScheme.onSurfaceVariantSummary,
                            actionButtonColor = statusColor,
                            onSubmit = submitCommand,
                            onInterrupt = actions.onInterrupt,
                        )
                    }
                }
            }
        }
    }
}
