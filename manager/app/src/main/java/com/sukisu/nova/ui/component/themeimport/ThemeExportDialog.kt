package com.sukisu.nova.ui.component.themeimport

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.sukisu.nova.R
import com.sukisu.nova.ui.screen.settings.ThemePackageOptions
import com.sukisu.nova.ui.util.CustomTextGroup
import com.sukisu.nova.ui.util.ThemePackageStorage
import com.sukisu.nova.ui.util.WaguriIconPalette
import com.sukisu.nova.ui.util.WaguriIconStore

@Composable
fun ThemeExportDialog(
    show: Boolean,
    hasBackgroundImage: Boolean,
    hasCardImage: Boolean,
    hasStickers: Boolean,
    hasAppIcon: Boolean,
    availableCustomTextGroups: Set<CustomTextGroup>,
    onDismissRequest: () -> Unit,
    onConfirm: (ThemePackageOptions, WaguriIconPalette?) -> Unit,
    adaptive: Boolean = false,
    hasCustomColors: Boolean = false,
    hasImageEffects: Boolean = false,
    immersiveHome: Boolean = false,
    hasBottomBarIcons: Boolean = false,
    hasDynamicWallpaper: Boolean = false,
    hasDynamicHomeCard: Boolean = false,
    onUpload: ((ThemePackageOptions) -> Unit)? = null,
) {
    if (!show) return
    val context = LocalContext.current
    val current = remember(context) { WaguriIconStore.read(context) }
    var waguri by rememberSaveable { mutableStateOf(current != null) }
    val colors = MaterialTheme.colorScheme
    // The first export uses the active scheme; re-export keeps all five imported values exactly.
    val palette = current ?: WaguriIconPalette(
        actions = colors.onBackground.toArgb() or 0xff000000.toInt(),
        device = colors.primary.toArgb() or 0xff000000.toInt(),
        storage = colors.tertiary.toArgb() or 0xff000000.toInt(),
        tiles = colors.secondary.toArgb() or 0xff000000.toInt(),
        links = colors.primary.toArgb() or 0xff000000.toInt(),
    )
    ThemeOptionsDialog(
        show = show,
        title = stringResource(R.string.theme_export),
        message = stringResource(R.string.theme_export_dialog_message),
        hasBackgroundImage = hasBackgroundImage,
        hasCardImage = hasCardImage,
        hasStickers = hasStickers,
        hasAppIcon = hasAppIcon,
        availableCustomTextGroups = availableCustomTextGroups,
        onDismissRequest = onDismissRequest,
        onConfirm = { onConfirm(it, palette.takeIf { waguri }) },
        exportWaguri = waguri,
        onWaguriChange = { waguri = it },
        formatVersion = when {
            hasDynamicWallpaper || hasDynamicHomeCard ->
                ThemePackageStorage.DYNAMIC_VERSION

            immersiveHome || hasBottomBarIcons ->
                ThemePackageStorage.HOME_STATUS_VERSION

            hasCustomColors || hasImageEffects ->
                ThemePackageStorage.APPEARANCE_VERSION

            adaptive -> ThemePackageStorage.ADAPTIVE_VERSION
            else -> ThemePackageStorage.BASE_VERSION
        },
        adaptive = adaptive,
        adaptiveNotice = R.string.theme_adaptive_export_notice,
        hasCustomColors = hasCustomColors,
        hasImageEffects = hasImageEffects,
        hasBottomBarIcons = hasBottomBarIcons,
        hasDynamicWallpaper = hasDynamicWallpaper,
        hasDynamicHomeCard = hasDynamicHomeCard,
        onUpload = onUpload,
    )
}
