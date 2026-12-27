package com.sukisu.nova.ui.component.bottombar

import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import com.sukisu.nova.Natives
import com.sukisu.nova.ui.LocalMainPagerState
import com.sukisu.nova.ui.theme.LocalBackgroundImagePath
import com.sukisu.nova.ui.theme.LocalCardBackgroundAlpha
import com.sukisu.nova.ui.theme.LocalEnableBlur
import com.sukisu.nova.ui.theme.LocalEnableProgressiveBlur
import com.sukisu.nova.ui.util.customText
import com.sukisu.nova.ui.util.rememberBackdropWithAppBackground
import com.sukisu.nova.ui.util.rememberProgressiveBarBlurModifier
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.blur.LayerBackdrop
import top.yukonga.miuix.kmp.blur.ProgressiveBlur
import top.yukonga.miuix.kmp.material.isRuntimeShaderSupported
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * Floating glass capsule navigation dock inspired by Kaorios Toolbox's new MIUIX shell (`sh2.java`),
 * wrapped over a seamless bottom progressive blur edge.
 */
@Composable
fun BottomBarKaoriosMiuix(
    blurBackdrop: LayerBackdrop?,
    backdrop: Backdrop,
    navigationBadge: NavigationBadgeState,
    modifier: Modifier = Modifier,
) {
    if (!Natives.isFullFeatured()) return

    val mainState = LocalMainPagerState.current
    val bottomBarIcons = rememberBottomBarIconPaths()
    val items = BottomBarDestination.entries.mapIndexed { index, destination ->
        GlassDockItem(
            icon = destination.icon,
            iconPath = bottomBarIcons[destination.key],
            label = customText(destination.textKey),
            contentDescription = customText(destination.textKey),
            badge = rememberNavigationBadge(index, navigationBadge),
        )
    }

    val effectiveBackdrop = rememberBackdropWithAppBackground(blurBackdrop ?: backdrop)
    val progressiveActive = (LocalEnableProgressiveBlur.current || LocalEnableBlur.current) &&
        isRuntimeShaderSupported()
    val hasCustomBackground = LocalBackgroundImagePath.current.isNotEmpty()
    val surfaceTint = MiuixTheme.colorScheme.surface
    val tintAlpha = if (hasCustomBackground) LocalCardBackgroundAlpha.current.coerceAtMost(0.45f) else 0.72f

    val edgeBlurModifier = if (progressiveActive) {
        rememberProgressiveBarBlurModifier(
            backdrop = blurBackdrop ?: backdrop,
            gradient = ProgressiveBlur.Bottom.copy(curve = 0.65f),
            tint = surfaceTint,
            tintAlpha = tintAlpha,
            blurRadius = 20f,
        )
    } else {
        Modifier
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .then(edgeBlurModifier)
            .pointerInput(Unit) {
                detectTapGestures { }
            },
        contentAlignment = Alignment.BottomCenter,
    ) {
        GlassDockMiuix(
            items = items,
            selectedIndex = mainState.selectedPage,
            onSelect = { mainState.animateToPage(it) },
            backdrop = effectiveBackdrop?.takeIf { isRuntimeShaderSupported() },
            modifier = Modifier
                .padding(horizontal = 16.dp)
                .padding(top = 12.dp)
                .widthIn(max = 520.dp),
        )
    }
}
