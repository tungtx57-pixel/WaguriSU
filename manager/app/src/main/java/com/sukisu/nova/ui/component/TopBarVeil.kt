package com.sukisu.nova.ui.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.constrainHeight
import androidx.compose.ui.unit.constrainWidth
import androidx.compose.ui.unit.dp
import com.sukisu.nova.ui.theme.LocalBackgroundImagePath
import com.sukisu.nova.ui.theme.LocalCardBackgroundAlpha
import com.sukisu.nova.ui.theme.LocalEnableProgressiveBlur
import com.sukisu.nova.ui.theme.LocalTopBarBandProgress
import com.sukisu.nova.ui.util.OpaqueBarTintAlpha
import com.sukisu.nova.ui.util.rememberBackdropWithAppBackground
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.blur.ProgressiveBlur
import top.yukonga.miuix.kmp.blur.progressiveTextureBlur
import top.yukonga.miuix.kmp.material.isRuntimeShaderSupported

private val TopBarVeilOverhang = 12.dp
private const val TopBarVeilBlurRadius = 32f

/**
 * The backdrop treatment behind a transparent top bar.
 *
 * With [LocalEnableProgressiveBlur] on, the bar draws a progressive blur band that is strongest
 * at the screen edge and extends [TopBarVeilOverhang] below the bar so it feathers cleanly into
 * scrolling content; the band follows [LocalTopBarBandProgress] so it fades in while the page
 * scrolls under the bar and fades out again at the top. [blurBackdrop] is the page capture
 * supplied by the Material scaffold; the Miuix shell passes nothing because its top bar already
 * draws the band inside `BlurredBar`.
 *
 * Otherwise this is a soft scrim while a custom background is active. It keeps the bar and its
 * icons readable without hiding the background image, and it works the same way in both shells.
 */
@Composable
fun TopBarVeil(
    color: Color,
    blurBackdrop: Backdrop? = null,
    content: @Composable () -> Unit,
) {
    val hasCustomBackground = LocalBackgroundImagePath.current.isNotEmpty()
    // The band follows the progressive blur switch instead of being forced on, so the switch
    // stays meaningful everywhere.
    val blurActive = LocalEnableProgressiveBlur.current && isRuntimeShaderSupported()
    val effectiveBackdrop = rememberBackdropWithAppBackground(blurBackdrop).takeIf { blurActive }
    val bandDrawn = effectiveBackdrop != null
    // The large bars publish their collapse progress; reading it in the layer phase keeps the
    // band fading per frame without recomposing the bar. Pinned bars never publish, so they keep
    // the band fully visible.
    val bandProgress = LocalTopBarBandProgress.current
    val bandActive by remember(bandProgress) {
        derivedStateOf { bandProgress.fraction > 0.001f }
    }
    val progressiveGradient = remember {
        ProgressiveBlur.Top.copy(curve = 0.6f)
    }
    val peakAlpha = if (hasCustomBackground) {
        LocalCardBackgroundAlpha.current.coerceAtMost(0.56f)
    } else {
        OpaqueBarTintAlpha
    }
    val scrimBrush = remember(color, peakAlpha) {
        Brush.verticalGradient(
            0f to color.copy(alpha = peakAlpha),
            0.25f to color.copy(alpha = peakAlpha * 0.85f),
            0.5f to color.copy(alpha = peakAlpha * 0.60f),
            0.75f to color.copy(alpha = peakAlpha * 0.28f),
            0.9f to color.copy(alpha = peakAlpha * 0.08f),
            1f to Color.Transparent,
        )
    }
    val backgroundModifier = when {
        effectiveBackdrop != null -> Modifier
            // The layer must wrap the blur modifier (outermost) for the alpha to apply.
            .graphicsLayer { alpha = bandProgress.fraction.coerceIn(0f, 1f) }
            .progressiveTextureBlur(
                backdrop = effectiveBackdrop,
                shape = RectangleShape,
                gradient = progressiveGradient,
                blurRadius = TopBarVeilBlurRadius,
                enabled = bandActive,
            )
            .drawWithContent {
                drawContent()
                if (bandActive) {
                    drawRect(brush = scrimBrush)
                }
            }

        hasCustomBackground -> Modifier.background(
            Brush.verticalGradient(
                0f to color.copy(alpha = 0.28f),
                0.5f to color.copy(alpha = 0.16f),
                0.8f to color.copy(alpha = 0.05f),
                1f to Color.Transparent,
            )
        )

        else -> Modifier
    }
    val extendBand = bandDrawn || hasCustomBackground
    Layout(
        content = {
            Box(modifier = backgroundModifier)
            Box { content() }
        },
    ) { measurables, constraints ->
        val foreground = measurables[1].measure(constraints.copy(minWidth = 0, minHeight = 0))
        val width = constraints.constrainWidth(foreground.width)
        val height = constraints.constrainHeight(foreground.height)
        val overhangPx = if (extendBand) TopBarVeilOverhang.roundToPx().coerceAtLeast(0) else 0
        val background = measurables[0].measure(Constraints.fixed(width, height + overhangPx))
        layout(width, height) {
            background.placeRelative(0, 0)
            foreground.placeRelative(0, 0)
        }
    }
}
