package com.sukisu.nova.ui.screen.filemanager

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.captionBar
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.sukisu.nova.ui.component.bottombar.miuixSafeInsets
import com.sukisu.nova.ui.component.miuix.AppScaffold
import com.sukisu.nova.ui.theme.LocalBackgroundImagePath
import com.sukisu.nova.ui.theme.isInDarkTheme
import top.yukonga.miuix.kmp.theme.MiuixTheme.colorScheme

@Composable
internal fun FileManagerMiuix(
    state: FileManagerUiState,
    onBack: () -> Unit,
    onRefresh: () -> Unit,
    content: @Composable (FileManagerTheme, Dp, Modifier) -> Unit,
) {
    val hasCustomBackground = LocalBackgroundImagePath.current.isNotEmpty()
    val layoutDirection = LocalLayoutDirection.current
    val isDark = isInDarkTheme()
    val statusBarTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()

    val theme = FileManagerTheme(
        isKaorios = false,
        isMaterial = false,
        isDark = isDark,
        accentColor = colorScheme.primary,
        rootColor = if (isDark) Color(0xFF3FB950) else Color(0xFF1F883D),
        surfaceColor = if (hasCustomBackground) Color.Transparent else colorScheme.surface,
        dialogColor = colorScheme.surfaceContainer.copy(alpha = 1f),
        cardColor = colorScheme.surfaceContainer,
        cardHighColor = colorScheme.surfaceContainerHigh,
        borderColor = colorScheme.outline.copy(alpha = 0.25f),
        onSurface = colorScheme.onSurface,
        onSurfaceVariant = colorScheme.onSurfaceVariantSummary,
        errorColor = colorScheme.error,
        cornerRadius = 16.dp,
    )

    AppScaffold(
        containerColor = if (hasCustomBackground) Color.Transparent else colorScheme.surface,
        popupHost = { },
        contentWindowInsets = miuixSafeInsets().only(WindowInsetsSides.Horizontal),
    ) { innerPadding ->
        val bottomInsets = WindowInsets.ime.union(WindowInsets.navigationBars).union(WindowInsets.captionBar)
        val topPad = maxOf(innerPadding.calculateTopPadding(), statusBarTop)
        Box(modifier = Modifier.fillMaxSize()) {
            val contentModifier = Modifier
                .fillMaxSize()
                .padding(
                    top = topPad,
                    start = innerPadding.calculateStartPadding(layoutDirection),
                    end = innerPadding.calculateEndPadding(layoutDirection),
                )
                .windowInsetsPadding(bottomInsets)
            content(theme, topPad, contentModifier)
        }
    }
}
