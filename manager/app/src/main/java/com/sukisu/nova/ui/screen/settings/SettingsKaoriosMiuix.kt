package com.sukisu.nova.ui.screen.settings

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Article
import androidx.compose.material.icons.automirrored.rounded.Rule
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.Adb
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.DeveloperMode
import androidx.compose.material.icons.rounded.DisplaySettings
import androidx.compose.material.icons.rounded.Extension
import androidx.compose.material.icons.rounded.FlashOn
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.LayersClear
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Policy
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.sukisu.nova.R
import com.sukisu.nova.ui.UiMode
import com.sukisu.nova.ui.component.KsuIsValid
import com.sukisu.nova.ui.component.Storefront
import com.sukisu.nova.ui.component.avatar.AvatarPickerDialog
import com.sukisu.nova.ui.component.bottombar.miuixSafeInsets
import com.sukisu.nova.ui.component.dialog.rememberLoadingDialog
import com.sukisu.nova.ui.component.miuix.AppScaffold
import com.sukisu.nova.ui.component.miuix.SendLogDialog
import com.sukisu.nova.ui.component.miuix.TopAppBar
import com.sukisu.nova.ui.component.profile.TemporaryRootPreferences
import com.sukisu.nova.ui.component.rebootlistpopup.rememberRebootAction
import com.sukisu.nova.ui.component.rebootlistpopup.rememberRebootChoices
import com.sukisu.nova.ui.component.uninstalldialog.UninstallDialog
import com.sukisu.nova.ui.kaorios.KaoriosCard
import com.sukisu.nova.ui.kaorios.KaoriosSectionTitle
import com.sukisu.nova.ui.kaorios.KaoriosStatusPill
import com.sukisu.nova.ui.kaorios.KaoriosTokens
import com.sukisu.nova.ui.kaorios.kaoriosAccentColor
import com.sukisu.nova.ui.kaorios.kaoriosCardBorderColor
import com.sukisu.nova.ui.screen.builtinzygisk.problemMessage
import com.sukisu.nova.ui.screen.builtinzygisk.problemTitle
import com.sukisu.nova.ui.theme.LocalBackgroundImagePath
import com.sukisu.nova.ui.theme.LocalEnableBlur
import com.sukisu.nova.ui.util.BlurredBar
import com.sukisu.nova.ui.util.CustomTextKey
import com.sukisu.nova.ui.util.LocaleHelper
import com.sukisu.nova.ui.util.TelegramAvatarFetcher
import com.sukisu.nova.ui.util.customText
import com.sukisu.nova.ui.util.rememberBlurBackdrop
import com.sukisu.nova.ui.viewmodel.MainPageRequest
import kotlinx.coroutines.delay
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.overlay.OverlayDialog
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.preference.OverlayDropdownPreference
import top.yukonga.miuix.kmp.preference.SwitchPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme.colorScheme
import top.yukonga.miuix.kmp.theme.MiuixTheme.textStyles
import top.yukonga.miuix.kmp.utils.overScrollVertical
import top.yukonga.miuix.kmp.utils.scrollEndHaptic
import kotlin.time.Duration.Companion.milliseconds

@Composable
fun SettingPagerKaoriosMiuix(
    uiState: SettingsUiState,
    actions: SettingsScreenActions,
    bottomInnerPadding: Dp,
    sectionRequest: MainPageRequest? = null,
    onSectionConsumed: (Long) -> Unit = {},
) {
    val context = LocalContext.current
    val scrollBehavior = MiuixScrollBehavior()
    val anchorRequesters = remember { mutableMapOf<String, BringIntoViewRequester>() }
    fun requester(anchor: String): BringIntoViewRequester =
        anchorRequesters.getOrPut(anchor) { BringIntoViewRequester() }

    LaunchedEffect(sectionRequest?.token) {
        val request = sectionRequest ?: return@LaunchedEffect
        delay(120.milliseconds)
        val anchor = SettingsSection.normalize(request.section)
        val target = anchorRequesters[SettingsSection.cardFor(anchor)]
            ?: anchorRequesters[SettingsSection.GENERAL]
        target?.bringIntoView()
        onSectionConsumed(request.token)
    }

    val enableBlur = LocalEnableBlur.current
    val backdrop = rememberBlurBackdrop(enableBlur)
    val hasCustomBackground = LocalBackgroundImagePath.current.isNotEmpty()
    val barColor = if (backdrop != null || hasCustomBackground) Color.Transparent else colorScheme.surface
    val loadingDialog = rememberLoadingDialog()
    val showUninstallDialog = rememberSaveable { mutableStateOf(false) }
    val showSendLogDialog = rememberSaveable { mutableStateOf(false) }
    var showAvatarDialog by rememberSaveable { mutableStateOf(false) }

    val rebootAction = rememberRebootAction()
    val rebootChoices = rememberRebootChoices()
    uiState.builtinZygiskProblem?.let { problem ->
        OverlayDialog(
            show = true,
            onDismissRequest = actions.onDismissBuiltinZygiskFailure,
            content = {
                Text(
                    text = stringResource(problemTitle(problem)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 24.dp, bottom = 8.dp),
                    style = textStyles.title4,
                    textAlign = TextAlign.Center,
                    color = colorScheme.onSurface,
                )
                Text(
                    text = stringResource(problemMessage(problem)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp, vertical = 8.dp),
                    style = textStyles.body2,
                    textAlign = TextAlign.Center,
                    color = colorScheme.onSurfaceVariantSummary,
                )
                Row(
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 24.dp, end = 24.dp, top = 8.dp, bottom = 24.dp),
                ) {
                    TextButton(
                        text = stringResource(R.string.close),
                        onClick = actions.onDismissBuiltinZygiskFailure,
                        modifier = Modifier.weight(1f),
                    )
                    rebootChoices.forEach { choice ->
                        Spacer(Modifier.width(20.dp))
                        TextButton(
                            text = stringResource(choice.labelRes),
                            onClick = {
                                rebootAction(choice.reason)
                                actions.onDismissBuiltinZygiskFailure()
                            },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            },
        )
    }

    AvatarPickerDialog(
        show = showAvatarDialog,
        avatarUpdatedAt = uiState.customAvatarUpdatedAt,
        avatarIconHidden = uiState.avatarIconHidden,
        initialTelegramUsername = uiState.telegramAvatarUsername,
        onDismiss = { showAvatarDialog = false },
        onAvatarChanged = actions.onAvatarChanged,
        onAvatarIconHiddenChange = actions.onSetAvatarIconHidden,
        onTelegramUsernameSaved = actions.onSetTelegramAvatarUsername,
    )

    val avatarFile = remember(context, uiState.customAvatarUpdatedAt) {
        TelegramAvatarFetcher.avatarFile(context)
    }
    val hasCustomAvatar = avatarFile.isFile && avatarFile.length() > 0L
    val accent = kaoriosAccentColor()

    AppScaffold(
        containerColor = if (hasCustomBackground) Color.Transparent else colorScheme.surface,
        topBar = {
            BlurredBar(backdrop = backdrop, scrollBehavior = scrollBehavior) {
                TopAppBar(
                    color = barColor,
                    title = customText(CustomTextKey.PAGE_SETTINGS),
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
                verticalArrangement = Arrangement.spacedBy(KaoriosTokens.GridSpacing.dp),
                overscrollEffect = null,
            ) {
                item(key = "kaorios_profile_card") {
                    Spacer(Modifier.height(4.dp))
                    KaoriosCard(
                        modifier = Modifier.fillMaxWidth(),
                        onClick = { showAvatarDialog = true },
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            val avatarShape = RoundedCornerShape(14.dp)
                            Box(
                                modifier = Modifier
                                    .size(54.dp)
                                    .clip(avatarShape)
                                    .background(colorScheme.surfaceContainerHigh)
                                    .border(0.75.dp, kaoriosCardBorderColor(), avatarShape),
                                contentAlignment = Alignment.Center,
                            ) {
                                if (hasCustomAvatar) {
                                    AsyncImage(
                                        model = ImageRequest.Builder(context)
                                            .data(avatarFile)
                                            .memoryCacheKey("home-avatar-${uiState.customAvatarUpdatedAt}")
                                            .diskCacheKey("home-avatar-${uiState.customAvatarUpdatedAt}")
                                            .crossfade(true)
                                            .build(),
                                        contentDescription = stringResource(R.string.avatar_dialog_title),
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize(),
                                    )
                                } else {
                                    Image(
                                        painter = painterResource(id = R.drawable.ic_launcher_foreground),
                                        contentDescription = stringResource(R.string.avatar_dialog_title),
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize(),
                                    )
                                }
                            }
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(3.dp),
                            ) {
                                Text(
                                    text = uiState.customHomeTitle.ifBlank { stringResource(R.string.app_name) },
                                    fontSize = 17.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = colorScheme.onSurface,
                                    maxLines = 1,
                                )
                                Text(
                                    text = if (uiState.telegramAvatarUsername.isNotBlank()) {
                                        uiState.telegramAvatarUsername
                                    } else {
                                        stringResource(R.string.avatar_settings_summary)
                                    },
                                    fontSize = 12.sp,
                                    color = colorScheme.onSurfaceVariantSummary,
                                    maxLines = 1,
                                )
                            }
                            KaoriosStatusPill(
                                text = UiMode.KaoriosMiuix.displayName,
                                containerColor = accent.copy(alpha = 0.16f),
                                contentColor = accent,
                            )
                        }
                    }
                }

                item(key = "kaorios_general_section") {
                    Column(
                        modifier = Modifier.bringIntoViewRequester(requester(SettingsSection.GENERAL)),
                    ) {
                        KaoriosSectionTitle(stringResource(R.string.kaorios_settings_appearance))
                        KaoriosCard(modifier = Modifier.fillMaxWidth()) {
                            OverlayDropdownPreference(
                                title = customText(CustomTextKey.SETTING_UI_MODE),
                                summary = stringResource(id = R.string.settings_ui_mode_summary),
                                items = UiMode.entries.map { it.displayName },
                                startAction = {
                                    Icon(
                                        Icons.Rounded.DisplaySettings,
                                        modifier = Modifier.padding(end = 6.dp),
                                        contentDescription = customText(CustomTextKey.SETTING_UI_MODE),
                                        tint = accent,
                                    )
                                },
                                selectedIndex = UiMode.entries.indexOf(UiMode.fromValue(uiState.uiMode)).coerceAtLeast(0),
                                onSelectedIndexChange = actions.onSetUiModeIndex,
                            )
                            ArrowPreference(
                                title = stringResource(R.string.avatar_settings_title),
                                summary = stringResource(R.string.avatar_settings_summary),
                                startAction = {
                                    Icon(
                                        Icons.Rounded.AccountCircle,
                                        modifier = Modifier.padding(end = 6.dp),
                                        contentDescription = stringResource(R.string.avatar_settings_title),
                                        tint = accent,
                                    )
                                },
                                onClick = { showAvatarDialog = true },
                            )
                            val languageSystemLabel = stringResource(id = R.string.settings_language_system)
                            val languageTags = remember { listOf(LocaleHelper.SYSTEM) + LocaleHelper.SUPPORTED_TAGS }
                            val languageNames = remember(languageSystemLabel) {
                                languageTags.map {
                                    if (it.isEmpty()) languageSystemLabel else LocaleHelper.displayName(it)
                                }
                            }
                            OverlayDropdownPreference(
                                title = customText(CustomTextKey.SETTING_LANGUAGE),
                                summary = stringResource(id = R.string.settings_language_summary),
                                items = languageNames,
                                startAction = {
                                    Icon(
                                        Icons.Rounded.Language,
                                        modifier = Modifier.padding(end = 6.dp),
                                        contentDescription = customText(CustomTextKey.SETTING_LANGUAGE),
                                        tint = accent,
                                    )
                                },
                                selectedIndex = languageTags.indexOf(uiState.appLanguage).coerceAtLeast(0),
                                onSelectedIndexChange = { index -> actions.onSetLanguage(languageTags[index]) },
                            )
                            val themeTitle = customText(CustomTextKey.PAGE_APPEARANCE)
                            ArrowPreference(
                                title = themeTitle,
                                summary = stringResource(id = R.string.settings_theme_summary),
                                startAction = {
                                    Icon(
                                        Icons.Rounded.Palette,
                                        modifier = Modifier.padding(end = 6.dp),
                                        contentDescription = themeTitle,
                                        tint = accent,
                                    )
                                },
                                onClick = actions.onOpenTheme,
                            )
                            val themeStoreTitle = customText(CustomTextKey.PAGE_THEME_STORE)
                            ArrowPreference(
                                title = themeStoreTitle,
                                summary = stringResource(id = R.string.theme_store_summary),
                                startAction = {
                                    Icon(
                                        Icons.Rounded.Storefront,
                                        modifier = Modifier.padding(end = 6.dp),
                                        contentDescription = themeStoreTitle,
                                        tint = accent,
                                    )
                                },
                                onClick = actions.onOpenThemeStore,
                            )
                        }
                    }
                }

                item(key = "kaorios_kernel_tools") {
                    KsuIsValid {
                        Column(verticalArrangement = Arrangement.spacedBy(KaoriosTokens.GridSpacing.dp)) {
                            Column {
                                KaoriosSectionTitle(stringResource(R.string.kaorios_settings_kernel))
                                KaoriosCard(modifier = Modifier.fillMaxWidth()) {
                                    val profileTemplate = customText(CustomTextKey.PAGE_TEMPLATE)
                                    ArrowPreference(
                                        modifier = Modifier.bringIntoViewRequester(requester(SettingsSection.PROFILE_TEMPLATES)),
                                        title = profileTemplate,
                                        summary = stringResource(id = R.string.settings_profile_template_summary),
                                        startAction = {
                                            Icon(
                                                Icons.Rounded.Description,
                                                modifier = Modifier.padding(end = 6.dp),
                                                contentDescription = profileTemplate,
                                                tint = accent,
                                            )
                                        },
                                        onClick = actions.onOpenProfileTemplate,
                                    )
                                    val extensionsTitle = customText(CustomTextKey.PAGE_EXTENSIONS)
                                    ArrowPreference(
                                        modifier = Modifier.bringIntoViewRequester(requester(SettingsSection.EXTENSIONS)),
                                        title = extensionsTitle,
                                        summary = stringResource(R.string.extension_section_summary),
                                        startAction = {
                                            Icon(
                                                Icons.Rounded.Memory,
                                                modifier = Modifier.padding(end = 6.dp),
                                                contentDescription = extensionsTitle,
                                                tint = accent,
                                            )
                                        },
                                        onClick = actions.onOpenExtensions,
                                    )
                                    val toolsTitle = customText(CustomTextKey.PAGE_TOOLS)
                                    ArrowPreference(
                                        modifier = Modifier.bringIntoViewRequester(requester(SettingsSection.TOOLS)),
                                        title = toolsTitle,
                                        summary = stringResource(id = R.string.settings_tools_summary),
                                        startAction = {
                                            Icon(
                                                Icons.Rounded.DeveloperMode,
                                                modifier = Modifier.padding(end = 6.dp),
                                                contentDescription = toolsTitle,
                                                tint = accent,
                                            )
                                        },
                                        onClick = actions.onOpenTools,
                                    )
                                }
                            }
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .bringIntoViewRequester(requester(SettingsSection.TEMPORARY_ROOT)),
                            ) {
                                TemporaryRootPreferences()
                            }
                        }
                    }
                }

                item(key = "kaorios_security_section") {
                    KsuIsValid {
                        val suCompatModeItems = listOf(
                            stringResource(id = R.string.settings_mode_enable_by_default),
                            stringResource(id = R.string.settings_mode_disable_until_reboot),
                            stringResource(id = R.string.settings_mode_disable_always),
                        )
                        Column(
                            modifier = Modifier.bringIntoViewRequester(requester(SettingsSection.SECURITY)),
                        ) {
                            KaoriosSectionTitle(stringResource(R.string.kaorios_settings_security))
                            KaoriosCard(modifier = Modifier.fillMaxWidth()) {
                                OverlayDropdownPreference(
                                    title = customText(CustomTextKey.SETTING_SUCOMPAT),
                                    summary = featureSummary(uiState.suCompatStatus, R.string.settings_sucompat_summary),
                                    items = suCompatModeItems,
                                    startAction = {
                                        Icon(
                                            Icons.Rounded.AdminPanelSettings,
                                            modifier = Modifier.padding(end = 6.dp),
                                            contentDescription = customText(CustomTextKey.SETTING_SUCOMPAT),
                                            tint = accent,
                                        )
                                    },
                                    enabled = uiState.suCompatStatus == "supported",
                                    selectedIndex = uiState.suCompatMode,
                                    onSelectedIndexChange = actions.onSetSuCompatMode,
                                )
                                SwitchPreference(
                                    title = customText(CustomTextKey.SETTING_KERNEL_UMOUNT),
                                    summary = featureSummary(uiState.kernelUmountStatus, R.string.settings_kernel_umount_summary),
                                    startAction = {
                                        Icon(
                                            Icons.Rounded.LayersClear,
                                            modifier = Modifier.padding(end = 6.dp),
                                            contentDescription = customText(CustomTextKey.SETTING_KERNEL_UMOUNT),
                                            tint = accent,
                                        )
                                    },
                                    enabled = uiState.kernelUmountStatus == "supported",
                                    checked = uiState.isKernelUmountEnabled,
                                    onCheckedChange = actions.onSetKernelUmountEnabled,
                                )
                                SwitchPreference(
                                    title = customText(CustomTextKey.SETTING_SELINUX_HIDE),
                                    summary = featureSummary(uiState.selinuxHideStatus, R.string.settings_selinux_hide_summary),
                                    startAction = {
                                        Icon(
                                            Icons.Rounded.Security,
                                            modifier = Modifier.padding(end = 6.dp),
                                            contentDescription = customText(CustomTextKey.SETTING_SELINUX_HIDE),
                                            tint = accent,
                                        )
                                    },
                                    enabled = uiState.selinuxHideStatus == "supported",
                                    checked = uiState.isSelinuxHideEnabled,
                                    onCheckedChange = actions.onSetSelinuxHideEnabled,
                                )
                                SwitchPreference(
                                    title = stringResource(id = R.string.settings_selinux_guard),
                                    summary = when (uiState.selinuxGuardStatus) {
                                        "unsupported" -> stringResource(id = R.string.settings_selinux_guard_unsupported)
                                        else -> stringResource(id = R.string.settings_selinux_guard_summary)
                                    },
                                    startAction = {
                                        Icon(
                                            Icons.Rounded.Policy,
                                            modifier = Modifier.padding(end = 6.dp),
                                            contentDescription = stringResource(id = R.string.settings_selinux_guard),
                                            tint = accent,
                                        )
                                    },
                                    enabled = uiState.selinuxGuardStatus == "supported",
                                    checked = uiState.isSelinuxGuardEnabled,
                                    onCheckedChange = actions.onSetSelinuxGuardEnabled,
                                )
                                SwitchPreference(
                                    title = customText(CustomTextKey.SETTING_AVC_SPOOF),
                                    summary = featureSummary(uiState.avcSpoofStatus, R.string.settings_avc_spoof_summary),
                                    startAction = {
                                        Icon(
                                            Icons.Rounded.Security,
                                            modifier = Modifier.padding(end = 6.dp),
                                            contentDescription = customText(CustomTextKey.SETTING_AVC_SPOOF),
                                            tint = accent,
                                        )
                                    },
                                    enabled = uiState.avcSpoofStatus == "supported",
                                    checked = uiState.isAvcSpoofEnabled,
                                    onCheckedChange = actions.onSetAvcSpoofEnabled,
                                )
                                SwitchPreference(
                                    title = customText(CustomTextKey.SETTING_MOUNT_HIDE),
                                    summary = featureSummary(uiState.mountHideStatus, R.string.settings_mount_hide_summary),
                                    startAction = {
                                        Icon(
                                            Icons.Rounded.Policy,
                                            modifier = Modifier.padding(end = 6.dp),
                                            contentDescription = customText(CustomTextKey.SETTING_MOUNT_HIDE),
                                            tint = accent,
                                        )
                                    },
                                    enabled = uiState.mountHideStatus == "supported",
                                    checked = uiState.isMountHideEnabled,
                                    onCheckedChange = actions.onSetMountHideEnabled,
                                )
                                SwitchPreference(
                                    title = customText(CustomTextKey.SETTING_SULOG),
                                    summary = featureSummary(uiState.sulogStatus, R.string.settings_sulog_summary),
                                    startAction = {
                                        Icon(
                                            Icons.AutoMirrored.Rounded.Article,
                                            modifier = Modifier.padding(end = 6.dp),
                                            contentDescription = customText(CustomTextKey.SETTING_SULOG),
                                            tint = if (uiState.sulogStatus == "supported") accent else colorScheme.disabledOnSecondaryVariant,
                                        )
                                    },
                                    enabled = uiState.sulogStatus == "supported",
                                    checked = uiState.isSulogEnabled,
                                    onCheckedChange = actions.onSetSulogEnabled,
                                )
                                SwitchPreference(
                                    title = customText(CustomTextKey.SETTING_ADB_ROOT),
                                    summary = featureSummary(uiState.adbRootStatus, R.string.settings_adb_root_summary),
                                    startAction = {
                                        Icon(
                                            Icons.Rounded.Adb,
                                            modifier = Modifier.padding(end = 6.dp),
                                            contentDescription = customText(CustomTextKey.SETTING_ADB_ROOT),
                                            tint = accent,
                                        )
                                    },
                                    enabled = uiState.adbRootStatus == "supported",
                                    checked = uiState.isAdbRootEnabled,
                                    onCheckedChange = actions.onSetAdbRootEnabled,
                                )
                                SwitchPreference(
                                    title = customText(CustomTextKey.SETTING_SHELL_SU),
                                    summary = featureSummary(uiState.shellSuAdbOnlyStatus, R.string.settings_shell_su_adb_only_summary),
                                    startAction = {
                                        Icon(
                                            Icons.Rounded.VerifiedUser,
                                            modifier = Modifier.padding(end = 6.dp),
                                            contentDescription = customText(CustomTextKey.SETTING_SHELL_SU),
                                            tint = if (uiState.shellSuAdbOnlyStatus == "supported") accent else colorScheme.disabledOnSecondaryVariant,
                                        )
                                    },
                                    enabled = uiState.shellSuAdbOnlyStatus == "supported",
                                    checked = uiState.isShellSuAdbOnlyEnabled,
                                    onCheckedChange = actions.onSetShellSuAdbOnlyEnabled,
                                )
                                SwitchPreference(
                                    title = customText(CustomTextKey.SETTING_SOFT_REBOOT),
                                    summary = stringResource(id = R.string.settings_soft_reboot_summary),
                                    startAction = {
                                        Icon(
                                            Icons.Rounded.RestartAlt,
                                            modifier = Modifier.padding(end = 6.dp),
                                            contentDescription = customText(CustomTextKey.SETTING_SOFT_REBOOT),
                                            tint = if (uiState.isLateLoadMode) colorScheme.disabledOnSecondaryVariant else accent,
                                        )
                                    },
                                    enabled = !uiState.isLateLoadMode,
                                    checked = uiState.isLateLoadMode || uiState.useSoftReboot,
                                    onCheckedChange = actions.onSetUseSoftReboot,
                                )
                            }
                        }
                    }
                }

                item(key = "kaorios_module_behavior") {
                    KsuIsValid {
                        Column(
                            modifier = Modifier.bringIntoViewRequester(requester(SettingsSection.MODULE_BEHAVIOUR)),
                        ) {
                            KaoriosSectionTitle(stringResource(R.string.kaorios_settings_modules))
                            KaoriosCard(modifier = Modifier.fillMaxWidth()) {
                                SwitchPreference(
                                    title = customText(CustomTextKey.SETTING_UMOUNT_MODULES_DEFAULT),
                                    summary = stringResource(id = R.string.settings_umount_modules_default_summary),
                                    startAction = {
                                        Icon(
                                            Icons.AutoMirrored.Rounded.Rule,
                                            modifier = Modifier.padding(end = 6.dp),
                                            contentDescription = customText(CustomTextKey.SETTING_UMOUNT_MODULES_DEFAULT),
                                            tint = accent,
                                        )
                                    },
                                    checked = uiState.isDefaultUmountModules,
                                    onCheckedChange = actions.onSetDefaultUmountModules,
                                )
                                SwitchPreference(
                                    title = customText(CustomTextKey.SETTING_AUTO_DELETE_MODULE_ZIP),
                                    summary = stringResource(id = R.string.settings_auto_delete_module_zip_summary),
                                    startAction = {
                                        Icon(
                                            Icons.Rounded.Delete,
                                            modifier = Modifier.padding(end = 6.dp),
                                            contentDescription = customText(CustomTextKey.SETTING_AUTO_DELETE_MODULE_ZIP),
                                            tint = accent,
                                        )
                                    },
                                    checked = uiState.autoDeleteModuleZip,
                                    onCheckedChange = actions.onSetAutoDeleteModuleZip,
                                )
                                SwitchPreference(
                                    title = customText(CustomTextKey.SETTING_AUTO_DELETE_UPDATE_APK),
                                    summary = stringResource(id = R.string.settings_auto_delete_update_apk_summary),
                                    startAction = {
                                        Icon(
                                            Icons.Rounded.Delete,
                                            modifier = Modifier.padding(end = 6.dp),
                                            contentDescription = customText(CustomTextKey.SETTING_AUTO_DELETE_UPDATE_APK),
                                            tint = accent,
                                        )
                                    },
                                    checked = uiState.autoDeleteUpdateApk,
                                    onCheckedChange = actions.onSetAutoDeleteUpdateApk,
                                )
                                SwitchPreference(
                                    title = customText(CustomTextKey.SETTING_WEB_DEBUGGING),
                                    summary = stringResource(id = R.string.enable_web_debugging_summary),
                                    startAction = {
                                        Icon(
                                            Icons.Rounded.DeveloperMode,
                                            modifier = Modifier.padding(end = 6.dp),
                                            contentDescription = customText(CustomTextKey.SETTING_WEB_DEBUGGING),
                                            tint = accent,
                                        )
                                    },
                                    checked = uiState.enableWebDebugging,
                                    onCheckedChange = actions.onSetEnableWebDebugging,
                                )
                                SwitchPreference(
                                    title = customText(CustomTextKey.SETTING_AUTO_JAILBREAK),
                                    summary = stringResource(id = R.string.settings_auto_jailbreak_summary),
                                    startAction = {
                                        Icon(
                                            Icons.Rounded.FlashOn,
                                            modifier = Modifier.padding(end = 6.dp),
                                            contentDescription = customText(CustomTextKey.SETTING_AUTO_JAILBREAK),
                                            tint = if (uiState.isLateLoadMode) accent else colorScheme.disabledOnSecondaryVariant,
                                        )
                                    },
                                    enabled = uiState.isLateLoadMode,
                                    checked = uiState.autoJailbreak,
                                    onCheckedChange = actions.onSetAutoJailbreak,
                                )
                                SwitchPreference(
                                    title = customText(CustomTextKey.ZYGISK_SETTINGS_TITLE),
                                    summary = stringResource(id = R.string.settings_builtin_zygisk_summary),
                                    startAction = {
                                        Icon(
                                            Icons.Rounded.Extension,
                                            modifier = Modifier.padding(end = 6.dp),
                                            contentDescription = stringResource(id = R.string.settings_builtin_zygisk),
                                            tint = accent,
                                        )
                                    },
                                    checked = uiState.builtinZygisk,
                                    onCheckedChange = actions.onSetBuiltinZygisk,
                                )
                                if (uiState.builtinZygisk) {
                                    ArrowPreference(
                                        title = customText(CustomTextKey.ZYGISK_DASHBOARD_TITLE),
                                        summary = stringResource(id = R.string.settings_builtin_zygisk_dashboard_summary),
                                        startAction = {
                                            Icon(
                                                Icons.Rounded.Settings,
                                                modifier = Modifier.padding(end = 6.dp),
                                                contentDescription = stringResource(id = R.string.settings_builtin_zygisk_dashboard),
                                                tint = accent,
                                            )
                                        },
                                        onClick = actions.onOpenBuiltinZygisk,
                                    )
                                }
                            }
                        }
                    }
                }

                if (uiState.isLkmMode) {
                    item(key = "kaorios_uninstall") {
                        KaoriosCard(
                            modifier = Modifier
                                .bringIntoViewRequester(requester(SettingsSection.UNINSTALL))
                                .fillMaxWidth(),
                        ) {
                            val uninstall = customText(CustomTextKey.SETTING_UNINSTALL)
                            ArrowPreference(
                                title = uninstall,
                                enabled = !uiState.isLateLoadMode,
                                startAction = {
                                    Icon(
                                        Icons.Rounded.Delete,
                                        modifier = Modifier.padding(end = 6.dp),
                                        contentDescription = uninstall,
                                        tint = colorScheme.error,
                                    )
                                },
                                onClick = { showUninstallDialog.value = true },
                            )
                            UninstallDialog(
                                show = showUninstallDialog.value,
                                onDismissRequest = { showUninstallDialog.value = false },
                            )
                        }
                    }
                }

                item(key = "kaorios_diagnostics") {
                    Column(
                        modifier = Modifier.bringIntoViewRequester(requester(SettingsSection.DIAGNOSTICS)),
                    ) {
                        KaoriosSectionTitle(stringResource(R.string.kaorios_settings_about))
                        KaoriosCard(modifier = Modifier.fillMaxWidth()) {
                            val terminalTitle = stringResource(R.string.terminal_title)
                            ArrowPreference(
                                title = terminalTitle,
                                summary = stringResource(R.string.terminal_summary),
                                startAction = {
                                    Icon(
                                        Icons.Rounded.Terminal,
                                        modifier = Modifier.padding(end = 6.dp),
                                        contentDescription = terminalTitle,
                                        tint = accent,
                                    )
                                },
                                onClick = actions.onOpenTerminal,
                            )
                            val fmTitle = stringResource(R.string.fm_title)
                            ArrowPreference(
                                title = fmTitle,
                                summary = stringResource(R.string.fm_summary),
                                startAction = {
                                    Icon(
                                        Icons.Rounded.FolderOpen,
                                        modifier = Modifier.padding(end = 6.dp),
                                        contentDescription = fmTitle,
                                        tint = accent,
                                    )
                                },
                                onClick = actions.onOpenFileManager,
                            )
                            ArrowPreference(
                                title = customText(CustomTextKey.SETTING_SEND_LOG),
                                startAction = {
                                    Icon(
                                        Icons.Rounded.BugReport,
                                        modifier = Modifier.padding(end = 6.dp),
                                        contentDescription = customText(CustomTextKey.SETTING_SEND_LOG),
                                        tint = accent,
                                    )
                                },
                                onClick = { showSendLogDialog.value = true },
                            )
                            SendLogDialog(
                                show = showSendLogDialog.value,
                                onDismissRequest = { showSendLogDialog.value = false },
                                loadingDialog = loadingDialog,
                            )
                            val about = customText(CustomTextKey.PAGE_ABOUT)
                            ArrowPreference(
                                title = about,
                                startAction = {
                                    Icon(
                                        Icons.Rounded.Info,
                                        modifier = Modifier.padding(end = 6.dp),
                                        contentDescription = about,
                                        tint = accent,
                                    )
                                },
                                onClick = actions.onOpenAbout,
                            )
                        }
                    }
                }

                item(key = "bottom_spacer") {
                    Spacer(Modifier.height(bottomInnerPadding + 12.dp))
                }
            }
        }
    }
}

@Composable
private fun featureSummary(status: String, defaultRes: Int): String = when (status) {
    "unsupported" -> stringResource(id = R.string.feature_status_unsupported_summary)
    "managed" -> stringResource(id = R.string.feature_status_managed_summary)
    "forced" -> stringResource(id = R.string.feature_status_forced_summary)
    else -> stringResource(id = defaultRes)
}
