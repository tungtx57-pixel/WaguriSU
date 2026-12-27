package com.sukisu.nova.ui.screen.filemanager

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.captionBar
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.sukisu.nova.R
import com.sukisu.nova.ui.component.bottombar.miuixSafeInsets
import com.sukisu.nova.ui.component.miuix.AppScaffold
import com.sukisu.nova.ui.component.miuix.SmallTopAppBar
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
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.glass.GlassIconButton
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Back
import top.yukonga.miuix.kmp.icon.symbol.Refresh
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.theme.MiuixTheme.colorScheme

@Composable
internal fun FileManagerKaoriosMiuix(
    state: FileManagerUiState,
    onBack: () -> Unit,
    onRefresh: () -> Unit,
    content: @Composable (FileManagerTheme, androidx.compose.ui.unit.Dp, Modifier) -> Unit,
) {
    val enableBlur = LocalEnableBlur.current
    val backdrop = rememberBlurBackdrop(enableBlur)
    val hasCustomBackground = LocalBackgroundImagePath.current.isNotEmpty()
    val barColor = if (backdrop != null || hasCustomBackground) Color.Transparent else colorScheme.surface
    val layoutDirection = LocalLayoutDirection.current
    val isDark = isInDarkTheme()
    val accent = kaoriosAccentColor()

    val theme = FileManagerTheme(
        isKaorios = true,
        isMaterial = false,
        isDark = isDark,
        accentColor = accent,
        rootColor = if (isDark) Color(0xFF34C759) else Color(0xFF1F9D45),
        surfaceColor = colorScheme.surface,
        dialogColor = colorScheme.surfaceContainer.copy(alpha = 1f),
        cardColor = kaoriosCardContainerColor(),
        cardHighColor = kaoriosCardContainerColor(colorScheme.surfaceContainerHigh),
        borderColor = kaoriosCardBorderColor(),
        onSurface = colorScheme.onSurface,
        onSurfaceVariant = colorScheme.onSurfaceVariantSummary,
        errorColor = colorScheme.error,
        cornerRadius = KaoriosTokens.CardRadius.dp,
    )

    val hasFullscreenOverlay = state.textEditor != null || state.hexViewer != null || state.diffViewer != null || state.imageViewer != null || state.scriptRunner != null

    AppScaffold(
        containerColor = if (hasCustomBackground) Color.Transparent else colorScheme.surface,
        topBar = {
            if (!hasFullscreenOverlay) {
                BlurredBar(backdrop = backdrop) {
                    SmallTopAppBar(
                        color = barColor,
                        title = stringResource(R.string.fm_title),
                        subtitle = if (state.isRootEnabled) stringResource(R.string.fm_root_mode) else stringResource(R.string.fm_user_mode),
                        navigationIcon = {
                            GlassIconButton(onClick = onBack) {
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
                            GlassIconButton(onClick = onRefresh) {
                                Icon(
                                    imageVector = MiuixIcons.Symbol.Refresh.toImageVector(),
                                    contentDescription = stringResource(R.string.refresh),
                                    tint = colorScheme.onSurface,
                                )
                            }
                        },
                    )
                }
            }
        },
        popupHost = { },
        contentWindowInsets = miuixSafeInsets().only(WindowInsetsSides.Horizontal),
    ) { innerPadding ->
        val bottomInsets = WindowInsets.ime.union(WindowInsets.navigationBars).union(WindowInsets.captionBar)
        Box(modifier = Modifier.fillMaxSize().then(if (backdrop != null && !hasFullscreenOverlay) Modifier.layerBackdrop(backdrop) else Modifier)) {
            val contentModifier = Modifier
                .fillMaxSize()
                .padding(
                    top = innerPadding.calculateTopPadding() + 4.dp,
                    start = innerPadding.calculateStartPadding(layoutDirection) + 8.dp,
                    end = innerPadding.calculateEndPadding(layoutDirection) + 8.dp,
                )
                .windowInsetsPadding(bottomInsets)
                .padding(bottom = 8.dp)
            content(theme, innerPadding.calculateTopPadding(), contentModifier)
        }
    }
}
