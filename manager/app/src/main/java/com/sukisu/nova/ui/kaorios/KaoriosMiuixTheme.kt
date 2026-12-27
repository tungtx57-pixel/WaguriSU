package com.sukisu.nova.ui.kaorios

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowInsetsControllerCompat
import com.sukisu.nova.ui.theme.AppSettings
import com.sukisu.nova.ui.theme.LocalBackgroundImagePath
import com.sukisu.nova.ui.theme.rememberMiuixThemeController
import com.sukisu.nova.ui.theme.withAppearance
import com.sukisu.nova.ui.theme.withPureBlackBackground
import com.sukisu.nova.ui.webui.MonetColorsProvider
import top.yukonga.miuix.kmp.theme.LocalContentColor
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * Design tokens extracted from Kaorios Toolbox v2.0.6.4's HyperOS-inspired MIUIX UI.
 */
object KaoriosTokens {
    val AccentDark = Color(0xFF8BB8F8)
    val AccentLight = Color(0xFF4577D2)
    val AccentDeep = Color(0xFF1A42AC)
    val IceTint = Color(0xFFD7ECF4)
    val BadgeBg = Color(0xFF0A0B0F)

    val DarkBackground = Color(0xFF0C0C0E)
    val DarkSurfaceContainer = Color(0xFF1C1C1E)
    val DarkSurfaceContainerHigh = Color(0xFF2C2C2E)
    val DarkSurfaceContainerHighest = Color(0xFF3A3A3C)
    val DarkSecondaryText = Color(0x99EBEBF5)

    val LightBackground = Color(0xFFF2F2F7)
    val LightSurfaceContainer = Color(0xFFFFFFFF)
    val LightSurfaceContainerHigh = Color(0xFFE5E5EA)
    val LightSurfaceContainerHighest = Color(0xFFD1D1D6)
    val LightSecondaryText = Color(0x993C3C43)

    val HeroTitleBrush = Brush.linearGradient(
        colors = listOf(Color.White, IceTint),
    )

    val ProgressBrush = Brush.horizontalGradient(
        colors = listOf(AccentDeep, AccentLight, IceTint),
    )

    val HeroBorderBrush = Brush.verticalGradient(
        colors = listOf(Color.White.copy(alpha = 0.30f), AccentLight.copy(alpha = 0.24f)),
    )

    val HeroScrimBrush = Brush.verticalGradient(
        0.0f to Color.Black.copy(alpha = 0.22f),
        0.45f to Color.Black.copy(alpha = 0.28f),
        1.0f to Color.Black.copy(alpha = 0.58f),
    )

    val HeroDefaultBaseBrush = Brush.linearGradient(
        colors = listOf(
            Color(0xFF10214A),
            Color(0xFF1A42AC),
            Color(0xFF28559A),
            Color(0xFF111827),
        ),
        start = Offset(0f, 0f),
        end = Offset(900f, 700f),
    )

    val HeroDefaultGlowTopBrush = Brush.radialGradient(
        colors = listOf(
            Color(0xFF8BB8F8).copy(alpha = 0.42f),
            Color.Transparent,
        ),
        center = Offset(720f, 120f),
        radius = 560f,
    )

    val HeroDefaultGlowBottomBrush = Brush.radialGradient(
        colors = listOf(
            Color(0xFFD7ECF4).copy(alpha = 0.24f),
            Color.Transparent,
        ),
        center = Offset(120f, 540f),
        radius = 480f,
    )

    val CardRadius = 20
    val AvatarRadius = 13
    val TabTrackRadius = 14
    val HorizontalPadding = 16
    val GridSpacing = 12
    val HeroMinHeight = 204
    val TileMinHeight = 92

    val CardShape = RoundedCornerShape(CardRadius.dp)
    val AvatarShape = RoundedCornerShape(AvatarRadius.dp)
}

@Composable
fun KaoriosMiuixTheme(
    appSettings: AppSettings,
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val systemDarkTheme = isSystemInDarkTheme()
    val darkTheme = appSettings.colorMode.isDark || (appSettings.colorMode.isSystem && systemDarkTheme)
    val controller = rememberMiuixThemeController(appSettings, darkTheme)

    MiuixTheme(
        controller = controller,
        content = {
            LaunchedEffect(darkTheme) {
                val window = (context as? Activity)?.window ?: return@LaunchedEffect
                WindowInsetsControllerCompat(window, window.decorView).apply {
                    isAppearanceLightStatusBars = !darkTheme
                    isAppearanceLightNavigationBars = !darkTheme
                }
            }
            val baseColors = MiuixTheme.colorScheme
            val useKaoriosDefaults = !appSettings.colorMode.isMonet && appSettings.keyColor == 0
            val styledBase = if (useKaoriosDefaults) {
                if (darkTheme) {
                    baseColors.copy(
                        primary = KaoriosTokens.AccentDark,
                        primaryVariant = KaoriosTokens.AccentDark,
                        onPrimary = KaoriosTokens.BadgeBg,
                        onPrimaryVariant = KaoriosTokens.BadgeBg,
                        background = KaoriosTokens.DarkBackground,
                        surface = KaoriosTokens.DarkBackground,
                        surfaceContainer = KaoriosTokens.DarkSurfaceContainer,
                        surfaceContainerHigh = KaoriosTokens.DarkSurfaceContainerHigh,
                        surfaceContainerHighest = KaoriosTokens.DarkSurfaceContainerHighest,
                        onSurfaceVariantSummary = KaoriosTokens.DarkSecondaryText,
                        onSurfaceVariantActions = KaoriosTokens.DarkSecondaryText,
                        dividerLine = Color.White.copy(alpha = 0.10f),
                        outline = Color.White.copy(alpha = 0.14f),
                    )
                } else {
                    baseColors.copy(
                        primary = KaoriosTokens.AccentLight,
                        primaryVariant = KaoriosTokens.AccentLight,
                        onPrimary = Color.White,
                        onPrimaryVariant = Color.White,
                        background = KaoriosTokens.LightBackground,
                        surface = KaoriosTokens.LightBackground,
                        surfaceContainer = KaoriosTokens.LightSurfaceContainer,
                        surfaceContainerHigh = KaoriosTokens.LightSurfaceContainerHigh,
                        surfaceContainerHighest = KaoriosTokens.LightSurfaceContainerHighest,
                        onSurfaceVariantSummary = KaoriosTokens.LightSecondaryText,
                        onSurfaceVariantActions = KaoriosTokens.LightSecondaryText,
                        dividerLine = Color.Black.copy(alpha = 0.08f),
                        outline = Color.Black.copy(alpha = 0.10f),
                    )
                }
            } else {
                baseColors.copy()
            }

            val hasCustomBackground = LocalBackgroundImagePath.current.isNotEmpty()
            val readableColors = if (hasCustomBackground) {
                styledBase.copy(
                    disabledOnSurface = styledBase.onSurface.copy(alpha = 0.85f),
                    disabledOnSecondary = styledBase.onSecondary.copy(alpha = 0.85f),
                    disabledOnSecondaryVariant = styledBase.onSurface.copy(alpha = 0.85f),
                )
            } else {
                styledBase
            }

            val overlaidColors = readableColors.withAppearance(appSettings.appearance?.colorsFor(darkTheme))
            val pureBlack = appSettings.miuixPureBlack && appSettings.colorMode.isMonet && darkTheme
            val themeColors = if (pureBlack) overlaidColors.withPureBlackBackground() else overlaidColors

            MiuixTheme(themeColors) {
                MonetColorsProvider.UpdateCss()
                CompositionLocalProvider(
                    LocalContentColor provides MiuixTheme.colorScheme.onBackground,
                ) {
                    content()
                }
            }
        },
    )
}
