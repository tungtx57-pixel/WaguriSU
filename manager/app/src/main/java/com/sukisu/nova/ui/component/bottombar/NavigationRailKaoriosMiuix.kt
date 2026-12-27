package com.sukisu.nova.ui.component.bottombar

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Extension
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.layout.layout
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.sukisu.nova.R
import com.sukisu.nova.ui.LocalMainPagerState
import com.sukisu.nova.ui.component.miuix.GlassSearchHost
import com.sukisu.nova.ui.component.miuix.LocalSearchTopPadding
import com.sukisu.nova.ui.theme.LocalEnableBlur
import com.sukisu.nova.ui.util.customText
import com.sukisu.nova.ui.util.rememberBackdropWithAppBackground
import com.sukisu.nova.ui.util.rememberBlurBackdrop
import com.sukisu.nova.ui.util.shouldKaoriosRailStartExpanded
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.glass.GlassNavigationItem
import top.yukonga.miuix.kmp.glass.GlassNavigationRail
import top.yukonga.miuix.kmp.glass.GlassNavigationRailDefaults
import top.yukonga.miuix.kmp.glass.GlassNavigationRailState
import top.yukonga.miuix.kmp.glass.rememberGlassNavigationRailState

internal val LocalKaoriosRailStartDp = compositionLocalOf<(() -> Dp)?> { null }
internal val LocalKaoriosRailExpanded = compositionLocalOf { false }

/**
 * Kaorios-only rail host that shifts and narrows each pager page in the layout phase instead of
 * feeding animated [WindowInsets] into `AppScaffold`'s `SubcomposeLayout`. Offscreen pages stay
 * frozen while the rail animates so only the active page re-lays out.
 */
@Composable
internal fun KaoriosRailPageHost(
    freeze: () -> Boolean,
    content: @Composable () -> Unit,
) {
    val railStartDp = LocalKaoriosRailStartDp.current
    if (railStartDp == null) {
        content()
        return
    }

    val shiftModifier = remember(railStartDp, freeze) {
        var lastStartDp = Dp.Unspecified
        Modifier
            .fillMaxSize()
            .clipToBounds()
            .layout { measurable, constraints ->
                val currentDp = if (freeze() && lastStartDp != Dp.Unspecified) {
                    lastStartDp
                } else {
                    railStartDp().also { lastStartDp = it }
                }
                val startPx = currentDp.roundToPx().coerceIn(0, (constraints.maxWidth - 1).coerceAtLeast(0))
                val childMaxWidth = (constraints.maxWidth - startPx).coerceAtLeast(0)
                val childMinWidth = constraints.minWidth.coerceAtMost(childMaxWidth)
                val placeable = measurable.measure(
                    constraints.copy(minWidth = childMinWidth, maxWidth = childMaxWidth)
                )
                layout(constraints.maxWidth, placeable.height) {
                    placeable.placeRelative(startPx, 0)
                }
            }
    }
    Box(modifier = shiftModifier) {
        content()
    }
}

/**
 * Starts collapsed (floating top pill) on phone landscape (640..899dp) and expanded on tablets
 * (>= 900dp), matching Kaorios Toolbox's `sh2.java` without touching WaguriSU's persisted setting.
 */
@Composable
internal fun rememberKaoriosNavigationRailState(): GlassNavigationRailState {
    return rememberGlassNavigationRailState(initialExpanded = shouldKaoriosRailStartExpanded())
}

@Composable
internal fun NavigationRailKaoriosMiuix(
    navigationBadge: NavigationBadgeState,
    state: GlassNavigationRailState = rememberKaoriosNavigationRailState(),
    content: @Composable () -> Unit,
) {
    val mainState = LocalMainPagerState.current
    val titleAlpha: () -> Float = remember(state) { { state.progress } }
    val centerObstructionStart: () -> Dp = remember(state) {
        { if (!state.expanded && state.collapsedWidth > 0.dp) state.collapsedStart else Dp.Unspecified }
    }
    val searchTopPadding: () -> Dp = remember(state) {
        { (GlassNavigationRailDefaults.CollapsedTop + GlassNavigationRailDefaults.CollapsedHeight + 4.dp) * (1f - state.progress) }
    }
    val railStartDp: () -> Dp = remember(state) {
        { (GlassNavigationRailDefaults.Margin + GlassNavigationRailDefaults.ExpandedWidth) * state.progress }
    }
    val railLayerBackdrop = rememberBlurBackdrop(LocalEnableBlur.current)
    val glassBackdrop = rememberBackdropWithAppBackground(railLayerBackdrop)

    val items = BottomBarDestination.entries.mapIndexed { index, destination ->
        val outlinedIcon = when (destination) {
            BottomBarDestination.Home -> Icons.Outlined.Home
            BottomBarDestination.SuperUser -> Icons.Outlined.Shield
            BottomBarDestination.Module -> Icons.Outlined.Extension
            BottomBarDestination.Setting -> Icons.Outlined.Settings
        }
        GlassNavigationItem(
            icon = outlinedIcon,
            label = customText(destination.textKey),
            badge = rememberNavigationBadge(index, navigationBadge),
        )
    }

    Box(Modifier.fillMaxSize()) {
        Box(
            Modifier
                .fillMaxSize()
                .then(if (railLayerBackdrop != null) Modifier.layerBackdrop(railLayerBackdrop) else Modifier)
        ) {
            CompositionLocalProvider(
                LocalRailTitleAlpha provides titleAlpha,
                LocalRailCenterObstructionStart provides centerObstructionStart,
                LocalKaoriosRailStartDp provides railStartDp,
                LocalKaoriosRailExpanded provides state.expanded,
                LocalSearchTopPadding provides searchTopPadding,
            ) {
                GlassSearchHost(content)
            }
        }
        GlassNavigationRail(
            items = items,
            selectedIndex = mainState.selectedPage,
            onSelect = { mainState.animateToPage(it) },
            backdrop = glassBackdrop,
            modifier = Modifier.windowInsetsPadding(miuixSafeInsets()),
            defaultWindowInsetsPadding = false,
            state = state,
            expandContentDescription = stringResource(R.string.nav_rail_expand),
            collapseContentDescription = stringResource(R.string.nav_rail_collapse),
        )
    }
}
