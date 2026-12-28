package com.sukisu.nova.ui.screen.filemanager

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.add
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.captionBar
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.sukisu.nova.ui.component.material.ExpressiveScaffold
import com.sukisu.nova.ui.theme.LocalBackgroundImagePath
import com.sukisu.nova.ui.theme.isInDarkTheme

@Composable
internal fun FileManagerMaterial(
    state: FileManagerUiState,
    onBack: () -> Unit,
    onRefresh: () -> Unit,
    content: @Composable (FileManagerTheme, Dp, Modifier) -> Unit,
) {
    val hasCustomBackground = LocalBackgroundImagePath.current.isNotEmpty()
    val colors = MaterialTheme.colorScheme
    val isDark = isInDarkTheme()
    val layoutDirection = LocalLayoutDirection.current
    val statusBarTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()

    val theme = FileManagerTheme(
        isKaorios = false,
        isMaterial = true,
        isDark = isDark,
        accentColor = colors.primary,
        rootColor = if (isDark) Color(0xFF3FB950) else Color(0xFF1F883D),
        surfaceColor = if (hasCustomBackground) Color.Transparent else colors.surfaceContainer,
        dialogColor = colors.surfaceContainerHigh.copy(alpha = 1f),
        cardColor = colors.surfaceContainerLow,
        cardHighColor = colors.surfaceContainerHigh,
        borderColor = colors.outlineVariant,
        onSurface = colors.onSurface,
        onSurfaceVariant = colors.onSurfaceVariant,
        errorColor = colors.error,
        cornerRadius = 18.dp,
    )

    ExpressiveScaffold(
        containerColor = if (hasCustomBackground) Color.Transparent else colors.surfaceContainer,
        contentWindowInsets = WindowInsets.systemBars.add(WindowInsets.displayCutout)
            .only(WindowInsetsSides.Horizontal),
    ) { innerPadding ->
        val bottomInsets = WindowInsets.ime.union(WindowInsets.navigationBars).union(WindowInsets.captionBar)
        val topPad = maxOf(innerPadding.calculateTopPadding(), statusBarTop)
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
