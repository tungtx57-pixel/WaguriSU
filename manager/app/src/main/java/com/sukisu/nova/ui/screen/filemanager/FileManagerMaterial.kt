package com.sukisu.nova.ui.screen.filemanager

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.add
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.captionBar
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.sukisu.nova.R
import com.sukisu.nova.ui.component.material.ExpressiveScaffold
import com.sukisu.nova.ui.component.material.TopAppBar
import com.sukisu.nova.ui.component.material.TopBarBackButton
import com.sukisu.nova.ui.component.material.expressiveTopAppBarColors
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

    val theme = FileManagerTheme(
        isKaorios = false,
        isMaterial = true,
        isDark = isDark,
        accentColor = colors.primary,
        rootColor = if (isDark) Color(0xFF3FB950) else Color(0xFF1F883D),
        surfaceColor = colors.surfaceContainer,
        dialogColor = colors.surfaceContainerHigh.copy(alpha = 1f),
        cardColor = colors.surfaceContainerLow,
        cardHighColor = colors.surfaceContainerHigh,
        borderColor = colors.outlineVariant,
        onSurface = colors.onSurface,
        onSurfaceVariant = colors.onSurfaceVariant,
        errorColor = colors.error,
        cornerRadius = 18.dp,
    )

    val hasFullscreenOverlay = state.textEditor != null || state.hexViewer != null || state.diffViewer != null || state.imageViewer != null || state.scriptRunner != null

    ExpressiveScaffold(
        containerColor = if (hasCustomBackground) Color.Transparent else colors.surfaceContainer,
        topBar = {
            if (!hasFullscreenOverlay) {
                TopAppBar(
                    title = { Text(stringResource(R.string.fm_title)) },
                    subtitle = {
                        Text(if (state.isRootEnabled) stringResource(R.string.fm_root_mode) else stringResource(R.string.fm_user_mode))
                    },
                    navigationIcon = {
                        TopBarBackButton(onClick = onBack)
                    },
                    actions = {
                        IconButton(onClick = onRefresh) {
                            Icon(Icons.Rounded.Refresh, contentDescription = stringResource(R.string.refresh))
                        }
                    },
                    colors = expressiveTopAppBarColors(),
                )
            }
        },
        contentWindowInsets = WindowInsets.systemBars.add(WindowInsets.displayCutout)
            .only(WindowInsetsSides.Horizontal),
    ) { innerPadding ->
        val bottomInsets = WindowInsets.ime.union(WindowInsets.navigationBars).union(WindowInsets.captionBar)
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
