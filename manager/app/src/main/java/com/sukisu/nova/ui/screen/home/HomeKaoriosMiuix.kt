package com.sukisu.nova.ui.screen.home

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.VolunteerActivism
import androidx.compose.material.icons.rounded.Android
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Extension
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.sukisu.nova.Natives
import com.sukisu.nova.R
import com.sukisu.nova.ai.api.AiFeatureBridge
import com.sukisu.nova.data.repository.SettingsRepositoryImpl
import com.sukisu.nova.ui.component.Storefront
import com.sukisu.nova.ui.component.WarningLevel
import com.sukisu.nova.ui.component.avatar.AvatarPickerDialog
import com.sukisu.nova.ui.component.background.DynamicWallpaperBackground
import com.sukisu.nova.ui.component.bottombar.LocalKaoriosRailExpanded
import com.sukisu.nova.ui.component.bottombar.miuixSafeInsets
import com.sukisu.nova.ui.component.dialog.rememberConfirmDialog
import com.sukisu.nova.ui.component.miuix.AppScaffold
import com.sukisu.nova.ui.component.miuix.TopAppBar
import com.sukisu.nova.ui.component.miuix.WarningCard
import com.sukisu.nova.ui.component.rebootlistpopup.RebootListPopupMiuix
import com.sukisu.nova.ui.component.rememberControlledTextFieldState
import com.sukisu.nova.ui.kaorios.KaoriosCard
import com.sukisu.nova.ui.kaorios.KaoriosDivider
import com.sukisu.nova.ui.kaorios.KaoriosInfoRow
import com.sukisu.nova.ui.kaorios.KaoriosSectionTitle
import com.sukisu.nova.ui.kaorios.KaoriosStatusPill
import com.sukisu.nova.ui.kaorios.KaoriosTokens
import com.sukisu.nova.ui.kaorios.kaoriosAccentColor
import com.sukisu.nova.ui.theme.AiAssistantMaterialTheme
import com.sukisu.nova.ui.theme.LocalBackgroundImagePath
import com.sukisu.nova.ui.theme.LocalEnableBlur
import com.sukisu.nova.ui.util.BlurredBar
import com.sukisu.nova.ui.util.CustomTextKey
import com.sukisu.nova.ui.util.TelegramAvatarFetcher
import com.sukisu.nova.ui.util.customText
import com.sukisu.nova.ui.util.rememberBlurBackdrop
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.InfiniteProgressIndicator
import top.yukonga.miuix.kmp.basic.LinearProgressIndicator
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.basic.TextField
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.glass.GlassIconButton
import top.yukonga.miuix.kmp.glass.GlassNavigationRailDefaults
import top.yukonga.miuix.kmp.overlay.OverlayDialog
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme.colorScheme
import top.yukonga.miuix.kmp.utils.overScrollVertical
import top.yukonga.miuix.kmp.utils.scrollEndHaptic
import java.io.File
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun HomePagerKaoriosMiuix(
    state: HomeUiState,
    actions: HomeActions,
    bottomInnerPadding: Dp,
) {
    val context = LocalContext.current
    val scrollBehavior = MiuixScrollBehavior()
    val enableBlur = LocalEnableBlur.current
    val backdrop = rememberBlurBackdrop(enableBlur)
    val hasCustomBackground = LocalBackgroundImagePath.current.isNotEmpty()
    val barColor = if (backdrop != null || hasCustomBackground) Color.Transparent else colorScheme.surface

    var showAvatarDialog by rememberSaveable { mutableStateOf(false) }
    var showDeviceNameDialog by rememberSaveable { mutableStateOf(false) }
    var localAvatarUpdatedAt by remember(state.customAvatarUpdatedAt) {
        mutableStateOf(state.customAvatarUpdatedAt)
    }
    var localAvatarHidden by remember(state.avatarIconHidden) {
        mutableStateOf(state.avatarIconHidden)
    }
    var localTelegramUsername by remember(state.telegramAvatarUsername) {
        mutableStateOf(state.telegramAvatarUsername)
    }
    var localCustomDeviceName by remember(state.customDeviceName) {
        mutableStateOf(state.customDeviceName)
    }

    val copiedTemplate = stringResource(R.string.kaorios_copied)
    val copyToClipboard: (String) -> Unit = remember(context, copiedTemplate) {
        { value ->
            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
            cm?.setPrimaryClip(ClipData.newPlainText("WaguriSU", value))
            Toast.makeText(context, copiedTemplate, Toast.LENGTH_SHORT).show()
        }
    }

    AvatarPickerDialog(
        show = showAvatarDialog,
        avatarUpdatedAt = localAvatarUpdatedAt,
        avatarIconHidden = localAvatarHidden,
        initialTelegramUsername = localTelegramUsername,
        onDismiss = { showAvatarDialog = false },
        onAvatarChanged = { localAvatarUpdatedAt = it },
        onAvatarIconHiddenChange = { localAvatarHidden = it },
        onTelegramUsernameSaved = { localTelegramUsername = it },
    )

    if (showDeviceNameDialog) {
        var draftName by rememberSaveable(localCustomDeviceName) {
            mutableStateOf(localCustomDeviceName.ifBlank { state.systemInfo.deviceModel })
        }
        val textState = rememberControlledTextFieldState(draftName) { draftName = it }
        OverlayDialog(
            show = true,
            title = stringResource(R.string.kaorios_device_name_edit_title),
            summary = stringResource(R.string.kaorios_device_name_edit_hint),
            onDismissRequest = { showDeviceNameDialog = false },
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                TextField(
                    state = textState,
                    label = state.systemInfo.deviceModel,
                    useLabelAsPlaceholder = true,
                    lineLimits = TextFieldLineLimits.SingleLine,
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    TextButton(
                        text = stringResource(R.string.kaorios_reset),
                        onClick = {
                            SettingsRepositoryImpl().customDeviceName = ""
                            localCustomDeviceName = ""
                            showDeviceNameDialog = false
                        },
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(
                        text = stringResource(android.R.string.ok),
                        onClick = {
                            val clean = draftName.trim()
                            SettingsRepositoryImpl().customDeviceName = clean
                            localCustomDeviceName = clean
                            showDeviceNameDialog = false
                        },
                        colors = ButtonDefaults.textButtonColorsPrimary(),
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }

    AppScaffold(
        containerColor = if (hasCustomBackground) Color.Transparent else colorScheme.surface,
        topBar = {
            BlurredBar(backdrop = backdrop, scrollBehavior = scrollBehavior) {
                TopAppBar(
                    color = barColor,
                    title = customText(CustomTextKey.HOME_TITLE),
                    navigationIcon = {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            GlassIconButton(onClick = actions.onOpenThemeStore) {
                                Icon(
                                    imageVector = Icons.Rounded.Storefront,
                                    contentDescription = customText(CustomTextKey.PAGE_THEME_STORE),
                                    tint = colorScheme.onBackground,
                                )
                            }
                            GlassIconButton(onClick = actions.onOpenFileManager) {
                                Icon(
                                    imageVector = Icons.Rounded.FolderOpen,
                                    contentDescription = stringResource(R.string.fm_title),
                                    tint = colorScheme.onBackground,
                                )
                            }
                        }
                    },
                    actions = {
                        GlassIconButton(onClick = actions.onOpenTerminal) {
                            Icon(
                                imageVector = Icons.Rounded.Terminal,
                                contentDescription = stringResource(R.string.terminal_title),
                                tint = colorScheme.onBackground,
                            )
                        }
                        RebootListPopupMiuix()
                    },
                    scrollBehavior = scrollBehavior,
                )
            }
        },
        popupHost = { },
        contentWindowInsets = miuixSafeInsets().only(WindowInsetsSides.Horizontal),
    ) { innerPadding ->
        Box(modifier = if (backdrop != null) Modifier.layerBackdrop(backdrop) else Modifier) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxHeight()
                    .scrollEndHaptic()
                    .overScrollVertical()
                    .nestedScroll(scrollBehavior.nestedScrollConnection)
                    .padding(horizontal = KaoriosTokens.HorizontalPadding.dp),
                contentPadding = innerPadding,
                overscrollEffect = null,
                verticalArrangement = Arrangement.spacedBy(KaoriosTokens.GridSpacing.dp),
            ) {
                item(key = "hyper_bento") {
                    Spacer(Modifier.height(4.dp))
                    KaoriosHyperBentoGrid(
                        state = state,
                        actions = actions,
                        avatarUpdatedAt = localAvatarUpdatedAt,
                        avatarHidden = localAvatarHidden,
                        deviceName = localCustomDeviceName.ifBlank { state.systemInfo.deviceModel },
                        onAvatarClick = { showAvatarDialog = true },
                        onDeviceClick = { showDeviceNameDialog = true },
                        onCopy = copyToClipboard,
                    )
                }

                item(key = "alerts_and_updates") {
                    Column(verticalArrangement = Arrangement.spacedBy(KaoriosTokens.GridSpacing.dp)) {
                        KaoriosUpdateProgressCard(state)
                        if (state.showVersionMismatchWarning) {
                            WarningCard(
                                customText(CustomTextKey.HOME_WARN_VERSION_SPOOF),
                                onClick = actions.onOpenVersionSpoof,
                            )
                        }
                        if (state.checkUpdateEnabled) {
                            KaoriosUpdateCard(state = state, actions = actions)
                        }
                        if (!state.hideHomeWarnings) {
                            if (state.showManagerPrBuildWarning && state.showFullStatus) {
                                WarningCard(customText(CustomTextKey.HOME_WARN_PR_BUILD), level = WarningLevel.Notice)
                            } else if (state.showKernelPrBuildWarning && state.showFullStatus) {
                                WarningCard(customText(CustomTextKey.HOME_WARN_PR_KERNEL), level = WarningLevel.Notice)
                            }
                            if (state.requiresNewKernel && state.showFullStatus) {
                                WarningCard(
                                    customText(
                                        if (state.canInstallKernelUpdate) CustomTextKey.HOME_WARN_REQUIRE_KERNEL
                                        else CustomTextKey.HOME_WARN_REQUIRE_KERNEL_GKI
                                    ),
                                    onClick = if (state.canInstallKernelUpdate) actions.onInstallClick else null,
                                )
                            }
                            if (state.requiresNewManager) {
                                WarningCard(customText(CustomTextKey.HOME_WARN_REQUIRE_MANAGER))
                            }
                            if (state.showLkmUpdate && state.showFullStatus) {
                                WarningCard(
                                    message = customText(CustomTextKey.HOME_WARN_LKM_UPDATE),
                                    level = WarningLevel.Notice,
                                    onClick = actions.onInstallClick,
                                )
                            }
                        }
                        if (state.showRootWarning) {
                            WarningCard(customText(CustomTextKey.HOME_WARN_ROOT_FAILED))
                        }
                        if (state.isPreviewMode && !state.hideHomeWarnings) {
                            WarningCard(customText(CustomTextKey.HOME_WARN_PREVIEW_MODE), level = WarningLevel.Notice)
                        }
                        if (state.showAiHomeCard && AiFeatureBridge.isAvailable) {
                            AiAssistantMaterialTheme {
                                AiFeatureBridge.HomeCard(onOpenChat = actions.onOpenAi)
                            }
                        }
                    }
                }

                item(key = "system_info") {
                    KaoriosSystemInfoSection(
                        systemInfo = state.systemInfo,
                        showFullStatus = state.showFullStatus,
                        onCopy = copyToClipboard,
                    )
                }

                item(key = "support_links") {
                    KaoriosSupportSection(onOpenUrl = actions.onOpenUrl)
                }

                item(key = "bottom_spacer") {
                    Spacer(
                        Modifier.height(
                            bottomInnerPadding + if (!Natives.isFullFeatured()) {
                                WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
                            } else {
                                12.dp
                            }
                        )
                    )
                }
            }
        }
    }
}

@Composable
private fun KaoriosHyperBentoGrid(
    state: HomeUiState,
    actions: HomeActions,
    avatarUpdatedAt: Long,
    avatarHidden: Boolean,
    deviceName: String,
    onAvatarClick: () -> Unit,
    onDeviceClick: () -> Unit,
    onCopy: (String) -> Unit,
) {
    val hw = state.hardwareInfo
    val gap = KaoriosTokens.GridSpacing.dp
    val storageText = if (hw.storageTotalBytes > 0L) {
        "${formatKaoriosBytes(hw.storageUsedBytes)} / ${formatKaoriosBytes(hw.storageTotalBytes)}"
    } else {
        "—"
    }
    val ramUsedText = if (hw.ramTotalBytes > 0L) formatKaoriosBytes(hw.ramUsedBytes) else "—"
    val ramPct = if (hw.ramTotalBytes > 0L) {
        ((hw.ramUsedBytes.toFloat() / hw.ramTotalBytes.toFloat()) * 100f).roundToInt().coerceIn(0, 100)
    } else {
        0
    }
    val ramSub = if (hw.ramTotalBytes > 0L) {
        "${formatKaoriosBytes(hw.ramTotalBytes)} · $ramPct%"
    } else {
        "—"
    }
    val cpuSub = listOfNotNull(
        if (hw.cpuCores > 0) stringResource(R.string.kaorios_cores_fmt, hw.cpuCores) else null,
        hw.primaryAbi.takeIf { it.isNotBlank() },
    ).joinToString(" · ").ifBlank { "—" }

    val heroCard: @Composable (Modifier) -> Unit = { mod ->
        KaoriosHeroCard(
            state = state,
            actions = actions,
            avatarUpdatedAt = avatarUpdatedAt,
            avatarHidden = avatarHidden,
            onAvatarClick = onAvatarClick,
            modifier = mod,
        )
    }

    val deviceCard: @Composable (Modifier) -> Unit = { mod ->
        KaoriosDeviceNameCard(
            deviceName = deviceName,
            androidVersion = hw.androidVersion,
            onClick = onDeviceClick,
            modifier = mod,
        )
    }

    val storageCard: @Composable (Modifier) -> Unit = { mod ->
        KaoriosStorageCard(
            usedBytes = hw.storageUsedBytes,
            totalBytes = hw.storageTotalBytes,
            onClick = { onCopy(storageText) },
            modifier = mod,
        )
    }

    val superuserTile: @Composable (Modifier) -> Unit = { mod ->
        KaoriosBentoTile(
            icon = Icons.Rounded.Security,
            label = customText(CustomTextKey.HOME_STATS_SUPERUSER),
            value = state.superuserCount?.toString() ?: "—",
            subtitle = stringResource(R.string.kaorios_granted_subtitle),
            onClick = actions.onSuperuserClick,
            modifier = mod,
        )
    }

    val moduleTile: @Composable (Modifier) -> Unit = { mod ->
        KaoriosBentoTile(
            icon = Icons.Rounded.Extension,
            label = customText(CustomTextKey.HOME_STATS_MODULE),
            value = state.moduleCount?.toString() ?: "—",
            subtitle = stringResource(R.string.kaorios_installed_subtitle),
            onClick = actions.onModuleClick,
            modifier = mod,
        )
    }

    val socTile: @Composable (Modifier) -> Unit = { mod ->
        KaoriosBentoTile(
            icon = Icons.Rounded.Speed,
            label = stringResource(R.string.kaorios_hw_processor),
            value = hw.socName.ifBlank { "Unknown" },
            subtitle = cpuSub,
            onClick = { onCopy("${hw.socName} · $cpuSub") },
            modifier = mod,
        )
    }

    val ramTile: @Composable (Modifier) -> Unit = { mod ->
        KaoriosBentoTile(
            icon = Icons.Rounded.Memory,
            label = stringResource(R.string.kaorios_hw_memory),
            value = ramUsedText,
            subtitle = ramSub,
            onClick = { onCopy("$ramUsedText / $ramSub") },
            modifier = mod,
        )
    }

    val density = LocalDensity.current
    val layoutDirection = LocalLayoutDirection.current
    val containerWidthPx = LocalWindowInfo.current.containerSize.width
    val safeHorizontal = miuixSafeInsets().only(WindowInsetsSides.Horizontal)
    val safeHorizontalPx = safeHorizontal.getLeft(density, layoutDirection) +
        safeHorizontal.getRight(density, layoutDirection)
    val railExpanded = LocalKaoriosRailExpanded.current
    val railReservedDp = if (railExpanded) {
        GlassNavigationRailDefaults.Margin + GlassNavigationRailDefaults.ExpandedWidth
    } else {
        0.dp
    }
    val settledContentWidth = with(density) {
        (containerWidthPx - safeHorizontalPx).coerceAtLeast(0).toDp()
    } - railReservedDp - (KaoriosTokens.HorizontalPadding.dp * 2)
    val fontScale = density.fontScale.coerceIn(1f, 1.35f)
    val tileHeight = (96f * fontScale).dp
    val heroRowHeight = tileHeight * 2 + gap

    Column(verticalArrangement = Arrangement.spacedBy(gap)) {
        when {
            settledContentWidth >= 960.dp -> {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(heroRowHeight),
                    horizontalArrangement = Arrangement.spacedBy(gap),
                ) {
                    heroCard(Modifier.weight(1.05f).fillMaxHeight())
                    Column(
                        modifier = Modifier.weight(0.85f).fillMaxHeight(),
                        verticalArrangement = Arrangement.spacedBy(gap),
                    ) {
                        storageCard(Modifier.fillMaxWidth().weight(1f))
                        deviceCard(Modifier.fillMaxWidth().weight(1f))
                    }
                    Column(
                        modifier = Modifier.weight(1.25f).fillMaxHeight(),
                        verticalArrangement = Arrangement.spacedBy(gap),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().weight(1f),
                            horizontalArrangement = Arrangement.spacedBy(gap),
                        ) {
                            superuserTile(Modifier.weight(1f).fillMaxHeight())
                            moduleTile(Modifier.weight(1f).fillMaxHeight())
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth().weight(1f),
                            horizontalArrangement = Arrangement.spacedBy(gap),
                        ) {
                            socTile(Modifier.weight(1f).fillMaxHeight())
                            ramTile(Modifier.weight(1f).fillMaxHeight())
                        }
                    }
                }
            }

            settledContentWidth >= 460.dp -> {
                // Keeps Hero + Storage/Device in the exact same slots across phone-landscape rail
                // expand/collapse (~768dp <-> ~506dp) so the hero card never tears down mid-spring.
                Column(verticalArrangement = Arrangement.spacedBy(gap)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(heroRowHeight),
                        horizontalArrangement = Arrangement.spacedBy(gap),
                    ) {
                        heroCard(Modifier.weight(1.05f).fillMaxHeight())
                        Column(
                            modifier = Modifier.weight(0.95f).fillMaxHeight(),
                            verticalArrangement = Arrangement.spacedBy(gap),
                        ) {
                            storageCard(Modifier.fillMaxWidth().weight(1f))
                            deviceCard(Modifier.fillMaxWidth().weight(1f))
                        }
                    }
                    if (settledContentWidth >= 680.dp) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(tileHeight),
                            horizontalArrangement = Arrangement.spacedBy(gap),
                        ) {
                            superuserTile(Modifier.weight(1f).fillMaxHeight())
                            moduleTile(Modifier.weight(1f).fillMaxHeight())
                            socTile(Modifier.weight(1f).fillMaxHeight())
                            ramTile(Modifier.weight(1f).fillMaxHeight())
                        }
                    } else {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(tileHeight),
                            horizontalArrangement = Arrangement.spacedBy(gap),
                        ) {
                            superuserTile(Modifier.weight(1f).fillMaxHeight())
                            moduleTile(Modifier.weight(1f).fillMaxHeight())
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(tileHeight),
                            horizontalArrangement = Arrangement.spacedBy(gap),
                        ) {
                            socTile(Modifier.weight(1f).fillMaxHeight())
                            ramTile(Modifier.weight(1f).fillMaxHeight())
                        }
                    }
                }
            }

            else -> {
                Column(verticalArrangement = Arrangement.spacedBy(gap)) {
                    heroCard(Modifier.fillMaxWidth())
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(tileHeight),
                        horizontalArrangement = Arrangement.spacedBy(gap),
                    ) {
                        storageCard(Modifier.weight(1f).fillMaxHeight())
                        deviceCard(Modifier.weight(1f).fillMaxHeight())
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(tileHeight),
                        horizontalArrangement = Arrangement.spacedBy(gap),
                    ) {
                        superuserTile(Modifier.weight(1f).fillMaxHeight())
                        moduleTile(Modifier.weight(1f).fillMaxHeight())
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(tileHeight),
                        horizontalArrangement = Arrangement.spacedBy(gap),
                    ) {
                        socTile(Modifier.weight(1f).fillMaxHeight())
                        ramTile(Modifier.weight(1f).fillMaxHeight())
                    }
                }
            }
        }

        state.kpmCount?.let { count ->
            KaoriosCard(
                modifier = Modifier.fillMaxWidth(),
                onClick = actions.onKpmClick,
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Memory,
                            contentDescription = null,
                            tint = kaoriosAccentColor(),
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = stringResource(R.string.kpm_title),
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium,
                            color = colorScheme.onSurface,
                        )
                    }
                    KaoriosStatusPill(
                        text = count.toString(),
                        containerColor = kaoriosAccentColor().copy(alpha = 0.16f),
                        contentColor = kaoriosAccentColor(),
                    )
                }
            }
        }
    }
}

@Composable
private fun KaoriosHeroCard(
    state: HomeUiState,
    actions: HomeActions,
    avatarUpdatedAt: Long,
    avatarHidden: Boolean,
    onAvatarClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val shape = KaoriosTokens.CardShape
    val avatarFile = remember(context, avatarUpdatedAt) { TelegramAvatarFetcher.avatarFile(context) }
    val hasCustomAvatar = avatarFile.isFile && avatarFile.length() > 0L

    var dynamicCardFailed by remember(state.dynamicHomeCardPath, state.dynamicHomeCardUpdatedAt) {
        mutableStateOf(false)
    }
    val dynamicCardPath = state.dynamicHomeCardPath.takeIf { it.isNotEmpty() && !dynamicCardFailed }
    val staticHeroFile = remember(state.homeCardImagePath) {
        state.homeCardImagePath.takeIf { it.isNotEmpty() }?.let(::File)?.takeIf { it.isFile }
    }
    val staticHeroRequest = remember(context, staticHeroFile) {
        staticHeroFile?.let {
            ImageRequest.Builder(context)
                .data(it)
                .crossfade(true)
                .build()
        }
    }
    val avatarRequest = remember(context, avatarFile, avatarUpdatedAt, hasCustomAvatar) {
        if (hasCustomAvatar) {
            ImageRequest.Builder(context)
                .data(avatarFile)
                .memoryCacheKey("home-avatar-$avatarUpdatedAt")
                .diskCacheKey("home-avatar-$avatarUpdatedAt")
                .crossfade(true)
                .build()
        } else {
            null
        }
    }

    val working = state.ksuVersion != null
    val supported = state.kernelVersion.isSupported()
    val badgeText = when {
        state.isLateLoadMode -> stringResource(R.string.jailbreak_mode)
        state.isSafeMode -> customText(CustomTextKey.HOME_TAG_SAFEMODE)
        working -> state.workingModeLabel.ifBlank { "Active" }
        supported -> stringResource(R.string.home_not_installed)
        else -> stringResource(R.string.home_unsupported)
    }
    val statusDotColor = when {
        !working || state.isLateLoadMode -> Color(0xFFFF6B6B)
        state.isSafeMode -> Color(0xFFF5B041)
        else -> Color(0xFF4ADE80)
    }
    val titleText = state.customHomeTitle.ifBlank { stringResource(R.string.app_name) }
    val subtitleText = when {
        working -> customText(CustomTextKey.HOME_STATUS_WORKING)
        supported -> stringResource(R.string.home_not_installed)
        else -> stringResource(R.string.home_unsupported)
    }
    val versionPill = if (working) {
        stringResource(R.string.home_working_version, "${state.ksuVersion}-${state.kernelUAPIVersion}")
    } else {
        "v${state.systemInfo.managerVersion}"
    }
    val metaLine = buildString {
        append("SELinux: ")
        append(state.systemInfo.selinuxStatus.ifBlank { "Unknown" })
        if (state.showCustomLkmBadge) {
            append(" · ")
            append(customText(CustomTextKey.HOME_TAG_LKM))
        }
    }

    val heroClick: () -> Unit = {
        if (!state.isLateLoadMode) actions.onInstallClick()
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = KaoriosTokens.HeroMinHeight.dp)
            .clip(shape)
            .clickable(enabled = !state.isLateLoadMode, onClick = heroClick),
    ) {
        // Background layer: dynamic wallpaper, picked hero image, or Kaorios deep-ocean mesh gradient.
        when {
            dynamicCardPath != null -> {
                key(dynamicCardPath, state.dynamicHomeCardUpdatedAt) {
                    DynamicWallpaperBackground(
                        path = dynamicCardPath,
                        muted = true,
                        transform = state.dynamicHomeCardTransform,
                        fps = state.dynamicPlaybackFps,
                        speed = state.dynamicPlaybackSpeed,
                        modifier = Modifier.matchParentSize(),
                        onError = { dynamicCardFailed = true },
                    )
                }
            }

            staticHeroRequest != null -> {
                AsyncImage(
                    model = staticHeroRequest,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.matchParentSize(),
                )
            }

            else -> {
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .background(KaoriosTokens.HeroDefaultBaseBrush)
                )
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .background(KaoriosTokens.HeroDefaultGlowTopBrush)
                )
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .background(KaoriosTokens.HeroDefaultGlowBottomBrush)
                )
            }
        }

        // Readability scrim + crisp glass outline matching Kaorios `li1.c`.
        Box(
            modifier = Modifier
                .matchParentSize()
                .background(KaoriosTokens.HeroScrimBrush),
        )
        Box(
            modifier = Modifier
                .matchParentSize()
                .border(0.75.dp, KaoriosTokens.HeroBorderBrush, shape),
        )

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = KaoriosTokens.HeroMinHeight.dp)
                .padding(16.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (!avatarHidden) {
                    val avatarShape = KaoriosTokens.AvatarShape
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(avatarShape)
                            .background(Color.White.copy(alpha = 0.14f))
                            .border(0.75.dp, Color.White.copy(alpha = 0.28f), avatarShape)
                            .clickable(onClick = onAvatarClick),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (avatarRequest != null) {
                            AsyncImage(
                                model = avatarRequest,
                                contentDescription = stringResource(R.string.avatar_dialog_title),
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize(),
                            )
                        } else {
                            Image(
                                painter = painterResource(id = R.drawable.ic_launcher_foreground),
                                contentDescription = stringResource(R.string.avatar_dialog_title),
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(2.dp)
                                    .clip(avatarShape),
                            )
                        }
                    }
                } else {
                    Spacer(Modifier.size(1.dp))
                }

                Row(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(KaoriosTokens.BadgeBg.copy(alpha = 0.42f))
                        .border(0.5.dp, KaoriosTokens.IceTint.copy(alpha = 0.28f), CircleShape)
                        .padding(horizontal = 9.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .clip(CircleShape)
                            .background(statusDotColor),
                    )
                    Text(
                        text = badgeText,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = KaoriosTokens.IceTint,
                        maxLines = 1,
                        softWrap = false,
                    )
                }
            }

            Spacer(Modifier.height(14.dp))

            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = titleText,
                    style = TextStyle(
                        brush = KaoriosTokens.HeroTitleBrush,
                        fontSize = 27.sp,
                        lineHeight = 30.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = (-0.6).sp,
                        shadow = Shadow(
                            color = KaoriosTokens.BadgeBg.copy(alpha = 0.65f),
                            offset = Offset(0f, 2f),
                            blurRadius = 10f,
                        ),
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = subtitleText,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = KaoriosTokens.IceTint.copy(alpha = 0.94f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            Spacer(Modifier.height(14.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(KaoriosTokens.BadgeBg.copy(alpha = 0.56f))
                            .border(0.5.dp, KaoriosTokens.IceTint.copy(alpha = 0.30f), CircleShape)
                            .padding(horizontal = 9.dp, vertical = 4.dp),
                    ) {
                        Text(
                            text = versionPill,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            fontFamily = FontFamily.Monospace,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Text(
                        text = metaLine,
                        fontSize = 10.5.sp,
                        color = KaoriosTokens.IceTint.copy(alpha = 0.90f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                if (!working && supported && state.isSELinuxPermissive) {
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.20f))
                            .border(0.75.dp, Color.White.copy(alpha = 0.35f), CircleShape)
                            .clickable(onClick = actions.onJailbreakClick)
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.home_jailbreak),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Color.White,
                        )
                    }
                }
            }

            if (!working && supported) {
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    listOf(
                        R.string.home_ghostlock to actions.onGhostlockClick,
                        R.string.home_dirtyfrag to actions.onDirtyFragClick,
                        R.string.home_dirtywrap to actions.onDirtyWrapClick,
                    ).forEach { (labelRes, onClick) ->
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.16f))
                                .border(0.75.dp, Color.White.copy(alpha = 0.30f), CircleShape)
                                .clickable(onClick = onClick)
                                .padding(horizontal = 10.dp, vertical = 5.dp),
                        ) {
                            Text(
                                text = stringResource(labelRes),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = Color.White,
                                maxLines = 1,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun KaoriosDeviceNameCard(
    deviceName: String,
    androidVersion: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val accent = kaoriosAccentColor()
    KaoriosCard(
        modifier = modifier.heightIn(min = KaoriosTokens.TileMinHeight.dp),
        onClick = onClick,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(14.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Android,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        text = stringResource(R.string.kaorios_hw_device),
                        fontSize = 12.sp,
                        color = colorScheme.onSurfaceVariantSummary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Icon(
                    imageVector = Icons.Rounded.Edit,
                    contentDescription = null,
                    tint = colorScheme.onSurfaceVariantSummary,
                    modifier = Modifier.size(14.dp),
                )
            }
            Spacer(Modifier.height(6.dp))
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = deviceName,
                    fontSize = 14.sp,
                    lineHeight = 18.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (androidVersion.isNotBlank()) {
                    Text(
                        text = "Android $androidVersion",
                        fontSize = 11.sp,
                        color = colorScheme.onSurfaceVariantSummary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
private fun KaoriosStorageCard(
    usedBytes: Long,
    totalBytes: Long,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val accent = kaoriosAccentColor()
    val fraction = if (totalBytes > 0L) (usedBytes.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f) else 0f
    val percent = (fraction * 100f).roundToInt()

    KaoriosCard(
        modifier = modifier.heightIn(min = KaoriosTokens.TileMinHeight.dp),
        onClick = onClick,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(14.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Storage,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        text = stringResource(R.string.kaorios_hw_storage),
                        fontSize = 12.sp,
                        color = colorScheme.onSurfaceVariantSummary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (totalBytes > 0L) {
                    Text(
                        text = "$percent%",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = accent,
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                if (totalBytes > 0L) {
                    Row(
                        verticalAlignment = Alignment.Bottom,
                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                    ) {
                        Text(
                            text = formatKaoriosBytes(usedBytes),
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = colorScheme.onSurface,
                            maxLines = 1,
                        )
                        Text(
                            text = "/ ${formatKaoriosBytes(totalBytes)}",
                            fontSize = 11.sp,
                            color = colorScheme.onSurfaceVariantSummary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                } else {
                    Text(
                        text = "—",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = colorScheme.onSurface,
                    )
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(CircleShape)
                        .background(colorScheme.onSurface.copy(alpha = 0.12f)),
                ) {
                    if (totalBytes > 0L) {
                        Box(
                            modifier = Modifier
                                .fillMaxHeight()
                                .fillMaxWidth(fraction.coerceAtLeast(0.04f))
                                .clip(CircleShape)
                                .background(KaoriosTokens.ProgressBrush),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun KaoriosBentoTile(
    icon: ImageVector,
    label: String,
    value: String,
    subtitle: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val accent = kaoriosAccentColor()
    KaoriosCard(
        modifier = modifier.heightIn(min = KaoriosTokens.TileMinHeight.dp),
        onClick = onClick,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(14.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(16.dp),
                )
                Text(
                    text = label,
                    fontSize = 12.sp,
                    color = colorScheme.onSurfaceVariantSummary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.height(8.dp))
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = value,
                    fontSize = 15.sp,
                    lineHeight = 19.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = subtitle,
                    fontSize = 11.sp,
                    lineHeight = 14.sp,
                    color = colorScheme.onSurfaceVariantSummary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun KaoriosUpdateCard(
    state: HomeUiState,
    actions: HomeActions,
) {
    val ciInfo = state.ciLatestVersionInfo
    val ciDialog = rememberConfirmDialog(onConfirm = actions.onCiUpdateClick)
    val ciTitle = customText(CustomTextKey.HOME_UPDATE_NEW_VERSION, ciInfo.versionCode)
    val ciConfirm = stringResource(R.string.module_update)
    if (state.checkCiUpdateEnabled && ciInfo.versionCode > state.currentManagerVersionCode &&
        state.showCiUpdatePrompt
    ) {
        WarningCard(
            message = customText(CustomTextKey.HOME_CI_UPDATE_AVAILABLE, ciInfo.versionCode),
            level = WarningLevel.Notice,
            onClick = {
                if (state.updateProgress?.isBlocking == true) return@WarningCard
                ciDialog.showConfirm(
                    title = ciTitle,
                    content = ciInfo.changelog,
                    confirm = ciConfirm,
                    markdown = true,
                )
            },
        )
    }

    val newVersion = state.latestVersionInfo
    val title = stringResource(R.string.module_changelog)
    val updateText = stringResource(R.string.module_update)
    val updateDialog = rememberConfirmDialog(onConfirm = actions.onReleaseUpdateClick)
    AnimatedVisibility(
        visible = state.hasUpdate && state.showReleaseUpdatePrompt,
        enter = fadeIn() + expandVertically(),
        exit = shrinkVertically() + fadeOut(),
    ) {
        WarningCard(
            message = customText(CustomTextKey.HOME_UPDATE_NEW_VERSION, newVersion.versionCode),
            level = WarningLevel.Notice,
            onClick = {
                if (state.updateProgress?.isBlocking == true) return@WarningCard
                if (newVersion.changelog.isEmpty()) {
                    actions.onReleaseUpdateClick()
                } else {
                    updateDialog.showConfirm(
                        title = title,
                        content = newVersion.changelog,
                        markdown = true,
                        confirm = updateText,
                    )
                }
            },
        )
    }
}

@Composable
private fun KaoriosUpdateProgressCard(state: HomeUiState) {
    val progress = state.updateProgress ?: return
    val failed = progress.stage == UpdateStage.FAILED
    val settled = progress.stage == UpdateStage.COMPLETED || progress.stage == UpdateStage.AWAITING_USER
    val accent = kaoriosAccentColor()

    KaoriosCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = updateProgressTitle(progress),
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = if (failed) colorScheme.error else colorScheme.onSurface,
                    )
                    updateProgressDetail(progress)?.let { detail ->
                        Text(
                            text = detail,
                            fontSize = 12.sp,
                            fontFamily = FontFamily.Monospace,
                            color = if (failed) colorScheme.error else colorScheme.onSurfaceVariantSummary,
                        )
                    }
                }
                Icon(
                    imageVector = when {
                        failed -> Icons.Default.Error
                        settled -> Icons.Default.CheckCircle
                        else -> Icons.Default.Download
                    },
                    contentDescription = null,
                    tint = if (failed) colorScheme.error else accent,
                )
            }
            when {
                progress.stage == UpdateStage.DOWNLOADING && progress.percent != null -> {
                    val animated by animateFloatAsState(
                        targetValue = (progress.percent ?: 0) / 100f,
                        label = "KaoriosUpdateProgress",
                    )
                    LinearProgressIndicator(progress = animated, modifier = Modifier.fillMaxWidth())
                }

                progress.isRunning -> Box(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = Alignment.Center,
                ) {
                    InfiniteProgressIndicator()
                }
            }
        }
    }
}

@Composable
private fun KaoriosSystemInfoSection(
    systemInfo: SystemInfo,
    showFullStatus: Boolean,
    onCopy: (String) -> Unit,
) {
    val selinuxDisplay = when (systemInfo.selinuxStatus) {
        "Enforcing" -> stringResource(R.string.selinux_status_enforcing)
        "Permissive" -> stringResource(R.string.selinux_status_permissive)
        "Disabled" -> stringResource(R.string.selinux_status_disabled)
        else -> stringResource(R.string.selinux_status_unknown)
    }
    val seccompDisplay = when (systemInfo.seccompStatus) {
        -1 -> stringResource(R.string.seccomp_status_not_supported)
        0 -> stringResource(R.string.seccomp_status_disabled)
        1 -> stringResource(R.string.seccomp_status_strict)
        2 -> stringResource(R.string.seccomp_status_filter)
        else -> stringResource(R.string.seccomp_status_unknown)
    }

    val manualHookText = stringResource(R.string.manual_hook)
    val inlineHookText = stringResource(R.string.inline_hook)
    val tracepointHookText = stringResource(R.string.tracepoint_hook)
    val unknownHookText = stringResource(R.string.selinux_status_unknown)
    val susfsInfo = rememberSusfsInfo(manualHookText, inlineHookText)
    val hookTypeLabel = rememberHookTypeLabel(manualHookText, inlineHookText, tracepointHookText, unknownHookText)

    val rows = buildList {
        add(customText(CustomTextKey.HOME_INFO_MANAGER_VERSION) to systemInfo.managerVersion)
        add(customText(CustomTextKey.HOME_INFO_KERNEL) to systemInfo.kernelVersion)
        if (showFullStatus) {
            if (!systemInfo.kernelFullVersion.isNullOrBlank()) {
                add(customText(CustomTextKey.HOME_INFO_KERNEL_FULL) to systemInfo.kernelFullVersion)
            }
            if (susfsInfo.status == SusfsStatus.Supported) {
                add(stringResource(R.string.home_susfs_version) to susfsInfo.detail)
            } else if (!hookTypeLabel.isNullOrBlank()) {
                add(customText(CustomTextKey.HOME_INFO_HOOK_TYPE) to hookTypeLabel)
            }
            if (!systemInfo.zygiskImplementation.isNullOrBlank()) {
                add(customText(CustomTextKey.HOME_INFO_ZYGISK) to systemInfo.zygiskImplementation)
            }
        }
        add(customText(CustomTextKey.HOME_INFO_SELINUX) to selinuxDisplay)
        add(customText(CustomTextKey.HOME_INFO_SECCOMP) to seccompDisplay)
        add(customText(CustomTextKey.HOME_INFO_FINGERPRINT) to systemInfo.fingerprint)
    }

    Column(modifier = Modifier.fillMaxWidth()) {
        KaoriosSectionTitle(title = stringResource(R.string.kaorios_software_section))
        KaoriosCard(modifier = Modifier.fillMaxWidth()) {
            rows.forEachIndexed { index, (label, value) ->
                if (index > 0) KaoriosDivider()
                KaoriosInfoRow(
                    label = label,
                    value = value,
                    onClick = { onCopy(value) },
                )
            }
        }
    }
}

@Composable
private fun KaoriosSupportSection(onOpenUrl: (String) -> Unit) {
    val learnMoreUrl = stringResource(R.string.home_learn_kernelsu_url)
    Column(modifier = Modifier.fillMaxWidth()) {
        KaoriosSectionTitle(title = stringResource(R.string.kaorios_links_section))
        KaoriosCard(modifier = Modifier.fillMaxWidth()) {
            ArrowPreference(
                title = stringResource(R.string.home_support_title),
                summary = stringResource(R.string.home_support_content),
                startAction = {
                    Icon(
                        imageVector = Icons.Filled.VolunteerActivism,
                        contentDescription = stringResource(R.string.home_support_title),
                        modifier = Modifier.padding(end = 6.dp),
                        tint = kaoriosAccentColor(),
                    )
                },
                onClick = { onOpenUrl("https://opencollective.com/SukiSU-Ultra") },
            )
            KaoriosDivider()
            ArrowPreference(
                title = stringResource(R.string.home_learn_kernelsu),
                summary = stringResource(R.string.home_click_to_learn_kernelsu),
                startAction = {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.MenuBook,
                        contentDescription = stringResource(R.string.home_learn_kernelsu),
                        modifier = Modifier.padding(end = 6.dp),
                        tint = kaoriosAccentColor(),
                    )
                },
                onClick = { onOpenUrl(learnMoreUrl) },
            )
        }
    }
}

private fun formatKaoriosBytes(bytes: Long): String {
    if (bytes <= 0L) return "0 GB"
    val gb = bytes / (1024.0 * 1024.0 * 1024.0)
    return if (gb >= 100.0) {
        String.format(Locale.US, "%.0f GB", gb)
    } else if (gb >= 10.0) {
        String.format(Locale.US, "%.1f GB", gb)
    } else {
        String.format(Locale.US, "%.2f GB", gb)
    }
}
