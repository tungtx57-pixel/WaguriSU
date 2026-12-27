package com.sukisu.nova.ui.screen.module

import android.annotation.SuppressLint
import android.app.Activity.RESULT_OK
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.DragHandle
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sukisu.nova.R
import com.sukisu.nova.data.model.Module
import com.sukisu.nova.data.model.ModuleUpdateInfo
import com.sukisu.nova.data.repository.isSoftRebootPreferred
import com.sukisu.nova.ui.component.ListPopupDefaults
import com.sukisu.nova.ui.component.ObserveAsEvents
import com.sukisu.nova.ui.component.ScrollToTopOnChange
import com.sukisu.nova.ui.component.SearchStatus
import com.sukisu.nova.ui.component.bottombar.miuixSafeInsets
import com.sukisu.nova.ui.component.dialog.rememberConfirmDialog
import com.sukisu.nova.ui.component.dialog.rememberLoadingDialog
import com.sukisu.nova.ui.component.miuix.AppScaffold
import com.sukisu.nova.ui.component.miuix.SearchBarFake
import com.sukisu.nova.ui.component.miuix.SearchBox
import com.sukisu.nova.ui.component.miuix.SearchPager
import com.sukisu.nova.ui.component.miuix.TopAppBar
import com.sukisu.nova.ui.kaorios.KaoriosCard
import com.sukisu.nova.ui.kaorios.KaoriosDivider
import com.sukisu.nova.ui.kaorios.KaoriosSegmentedTabs
import com.sukisu.nova.ui.kaorios.KaoriosStatusPill
import com.sukisu.nova.ui.kaorios.KaoriosTokens
import com.sukisu.nova.ui.kaorios.kaoriosAccentColor
import com.sukisu.nova.ui.theme.LocalBackgroundImagePath
import com.sukisu.nova.ui.theme.LocalEnableBlur
import com.sukisu.nova.ui.theme.LocalModuleDescriptionMaxLines
import com.sukisu.nova.ui.util.BlurredBar
import com.sukisu.nova.ui.util.CustomTextKey
import com.sukisu.nova.ui.util.customText
import com.sukisu.nova.ui.util.getFileName
import com.sukisu.nova.ui.util.horizontalOnly
import com.sukisu.nova.ui.util.reboot
import com.sukisu.nova.ui.util.rememberBlurBackdrop
import com.sukisu.nova.ui.util.verticalOnly
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch
import sh.calvin.reorderable.ReorderableItem
import sh.calvin.reorderable.rememberReorderableLazyListState
import top.yukonga.miuix.kmp.basic.DropdownImpl
import top.yukonga.miuix.kmp.basic.FloatingActionButton
import top.yukonga.miuix.kmp.basic.FloatingActionButtonDefaults
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.ListPopupColumn
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.PopupPositionProvider
import top.yukonga.miuix.kmp.basic.PullToRefresh
import top.yukonga.miuix.kmp.basic.SnackbarDuration
import top.yukonga.miuix.kmp.basic.SnackbarHost
import top.yukonga.miuix.kmp.basic.SnackbarHostState
import top.yukonga.miuix.kmp.basic.SnackbarResult
import top.yukonga.miuix.kmp.basic.Switch
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.rememberPullToRefreshState
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.glass.GlassIconButton
import top.yukonga.miuix.kmp.glass.glassSearchBarTransition
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Delete
import top.yukonga.miuix.kmp.icon.symbol.Download
import top.yukonga.miuix.kmp.icon.symbol.Sort1
import top.yukonga.miuix.kmp.icon.symbol.Undo
import top.yukonga.miuix.kmp.icon.symbol.UploadCloud
import top.yukonga.miuix.kmp.overlay.OverlayListPopup
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.theme.MiuixTheme.colorScheme
import top.yukonga.miuix.kmp.utils.overScrollVertical
import top.yukonga.miuix.kmp.utils.scrollEndHaptic

private enum class KaoriosModuleFilter { All, Enabled, Updates }

@SuppressLint("StringFormatInvalid", "LocalContextGetResourceValueCall")
@Composable
fun ModulePagerKaoriosMiuix(
    uiState: ModuleUiState,
    confirmDialogState: ModuleConfirmDialogState?,
    moduleEvent: Flow<ModuleEffect>,
    actions: ModuleActions,
    bottomInnerPadding: Dp,
) {
    val modules = uiState.moduleList
    val searchStatus = uiState.searchStatus
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    val density = LocalDensity.current
    val enableBlur = LocalEnableBlur.current
    val scrollBehavior = MiuixScrollBehavior()
    val dynamicTopPadding by remember {
        derivedStateOf { 12.dp * (1f - scrollBehavior.state.collapsedFraction) }
    }
    val backdrop = rememberBlurBackdrop(enableBlur)
    val hasCustomBackground = LocalBackgroundImagePath.current.isNotEmpty()
    val barColor = if (backdrop != null || hasCustomBackground) Color.Transparent else colorScheme.surface

    val installPromptWithName = stringResource(R.string.module_install_prompt_with_name, "%s")
    val confirmDialog = rememberConfirmDialog(
        onConfirm = {
            when (val request = confirmDialogState?.request) {
                is ModuleConfirmRequest.Uninstall -> actions.onUninstallModule(request.module)
                is ModuleConfirmRequest.Update -> actions.onConfirmUpdate(request)
                null -> Unit
            }
        },
        onDismiss = actions.onDismissConfirmRequest,
    )

    val shortcutState = rememberModuleShortcutState(context)
    val showShortcutDialog = remember { mutableStateOf(false) }
    var infoModuleId by rememberSaveable { mutableStateOf<String?>(null) }
    val pickShortcutIconLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri -> shortcutState.updateIconUri(uri?.toString()) }

    LaunchedEffect(confirmDialogState) {
        confirmDialogState?.let {
            confirmDialog.showConfirm(
                title = it.title,
                content = it.content,
                markdown = it.markdown,
                html = it.html,
                confirm = it.confirm,
                dismiss = it.dismiss,
                restricted = it.restricted,
            )
        }
    }

    val scope = rememberCoroutineScope()
    val snackbarJob = remember { mutableStateOf<Job?>(null) }
    ObserveAsEvents(moduleEvent) { event ->
        when (event) {
            is ModuleEffect.Toast -> Toast.makeText(context, event.message, Toast.LENGTH_SHORT).show()
            is ModuleEffect.SnackBar -> {
                snackbarJob.value?.cancel()
                snackbarHostState.newestSnackbarData()?.dismiss()
                val softReboot = isSoftRebootPreferred()
                snackbarJob.value = scope.launch {
                    val result = snackbarHostState.showSnackbar(
                        message = event.message,
                        actionLabel = context.getString(if (softReboot) R.string.reboot_soft else R.string.reboot),
                        duration = SnackbarDuration.Long,
                    )
                    if (result == SnackbarResult.ActionPerformed) {
                        reboot(if (softReboot) "soft_reboot" else "")
                    }
                }
            }
        }
    }

    fun onModuleAddShortcut(module: Module, type: ShortcutType) {
        shortcutState.bindModule(module)
        shortcutState.selectType(type)
        showShortcutDialog.value = true
    }

    val listState = rememberLazyListState()
    val refreshTick = remember { mutableIntStateOf(0) }
    var filter by rememberSaveable { mutableStateOf(KaoriosModuleFilter.All) }

    val enabledCount = remember(modules) { modules.count { it.enabled } }
    val updatableCount = remember(modules, uiState.updateInfo) {
        modules.count { (uiState.updateInfo[it.id]?.downloadUrl).orEmpty().isNotBlank() }
    }
    val visibleModules = remember(modules, uiState.updateInfo, filter, uiState.sortManual) {
        if (uiState.sortManual) {
            modules
        } else {
            when (filter) {
                KaoriosModuleFilter.All -> modules
                KaoriosModuleFilter.Enabled -> modules.filter { it.enabled }
                KaoriosModuleFilter.Updates -> modules.filter {
                    (uiState.updateInfo[it.id]?.downloadUrl).orEmpty().isNotBlank()
                }
            }
        }
    }

    AppScaffold(
        containerColor = if (hasCustomBackground) Color.Transparent else colorScheme.surface,
        topBar = {
            BlurredBar(backdrop = backdrop, scrollBehavior = scrollBehavior) {
                TopAppBar(
                    contentModifier = Modifier.glassSearchBarTransition(
                        expanded = searchStatus.shouldExpand(),
                        blurEnabled = enableBlur,
                    ) { 1f },
                    color = barColor,
                    title = customText(CustomTextKey.PAGE_MODULES),
                    navigationIcon = {
                        GlassIconButton(onClick = actions.onOpenRepo) {
                            Icon(
                                imageVector = MiuixIcons.Symbol.Download.toImageVector(),
                                tint = colorScheme.onSurface,
                                contentDescription = null,
                            )
                        }
                    },
                    actions = {
                        GlassIconButton(onClick = actions.onOpenKernelModules) {
                            Icon(
                                imageVector = Icons.Rounded.Memory,
                                tint = colorScheme.onSurface,
                                contentDescription = stringResource(R.string.kmod_title),
                            )
                        }
                        Box {
                            val showTopPopup = remember { mutableStateOf(false) }
                            IconButton(
                                onClick = { showTopPopup.value = true },
                                holdDownState = showTopPopup.value,
                            ) {
                                Icon(
                                    imageVector = MiuixIcons.Symbol.Sort1.toImageVector(),
                                    tint = colorScheme.onSurface,
                                    contentDescription = null,
                                )
                            }
                            OverlayListPopup(
                                show = showTopPopup.value,
                                popupPositionProvider = ListPopupDefaults.MenuPositionProvider,
                                alignment = PopupPositionProvider.Align.TopEnd,
                                onDismissRequest = { showTopPopup.value = false },
                                content = {
                                    ListPopupColumn {
                                        DropdownImpl(
                                            text = stringResource(R.string.module_sort_enabled_first),
                                            optionSize = 8,
                                            isSelected = uiState.sortEnabledFirst,
                                            onSelectedIndexChange = {
                                                actions.onToggleSortEnabledFirst()
                                                showTopPopup.value = false
                                            },
                                            index = 0,
                                        )
                                        DropdownImpl(
                                            text = stringResource(R.string.module_sort_metamodule_first),
                                            optionSize = 8,
                                            isSelected = uiState.sortMetamoduleFirst,
                                            onSelectedIndexChange = {
                                                actions.onToggleSortMetamoduleFirst()
                                                showTopPopup.value = false
                                            },
                                            index = 1,
                                        )
                                        DropdownImpl(
                                            text = stringResource(R.string.module_sort_zygisk_first),
                                            optionSize = 8,
                                            isSelected = uiState.sortZygiskFirst,
                                            onSelectedIndexChange = {
                                                actions.onToggleSortZygiskFirst()
                                                showTopPopup.value = false
                                            },
                                            index = 2,
                                        )
                                        DropdownImpl(
                                            text = stringResource(R.string.module_sort_webui_first),
                                            optionSize = 8,
                                            isSelected = uiState.sortWebUiFirst,
                                            onSelectedIndexChange = {
                                                actions.onToggleSortWebUiFirst()
                                                showTopPopup.value = false
                                            },
                                            index = 3,
                                        )
                                        DropdownImpl(
                                            text = stringResource(R.string.module_sort_action_first),
                                            optionSize = 8,
                                            isSelected = uiState.sortActionFirst,
                                            onSelectedIndexChange = {
                                                actions.onToggleSortActionFirst()
                                                showTopPopup.value = false
                                            },
                                            index = 4,
                                        )
                                        DropdownImpl(
                                            text = stringResource(R.string.module_sort_name_asc),
                                            optionSize = 8,
                                            isSelected = uiState.sortNameOrder == ModuleNameSort.ASCENDING,
                                            onSelectedIndexChange = {
                                                actions.onSetSortNameOrder(ModuleNameSort.ASCENDING)
                                                showTopPopup.value = false
                                            },
                                            index = 5,
                                        )
                                        DropdownImpl(
                                            text = stringResource(R.string.module_sort_name_desc),
                                            optionSize = 8,
                                            isSelected = uiState.sortNameOrder == ModuleNameSort.DESCENDING,
                                            onSelectedIndexChange = {
                                                actions.onSetSortNameOrder(ModuleNameSort.DESCENDING)
                                                showTopPopup.value = false
                                            },
                                            index = 6,
                                        )
                                        DropdownImpl(
                                            text = stringResource(R.string.module_sort_manual),
                                            optionSize = 8,
                                            isSelected = uiState.sortManual,
                                            onSelectedIndexChange = {
                                                actions.onToggleSortManual()
                                                showTopPopup.value = false
                                            },
                                            index = 7,
                                        )
                                    }
                                },
                            )
                        }
                    },
                    scrollBehavior = scrollBehavior,
                    bottomContent = {
                        Box(
                            modifier = Modifier
                                .alpha(if (searchStatus.isCollapsed()) 1f else 0f)
                                .onGloballyPositioned { coordinates ->
                                    with(density) {
                                        val newOffsetY = coordinates.positionInWindow().y.toDp()
                                        if (searchStatus.offsetY != newOffsetY) {
                                            actions.onSearchStatusChange(searchStatus.copy(offsetY = newOffsetY))
                                        }
                                    }
                                }
                                .then(
                                    if (searchStatus.isCollapsed()) {
                                        Modifier.pointerInput(Unit) {
                                            detectTapGestures {
                                                actions.onSearchStatusChange(
                                                    searchStatus.copy(current = SearchStatus.Status.EXPANDING)
                                                )
                                            }
                                        }
                                    } else Modifier,
                                ),
                        ) {
                            SearchBarFake(searchStatus.label, dynamicTopPadding)
                        }
                    },
                )
            }
        },
        floatingActionButton = {
            if (uiState.installButtonVisible) {
                val moduleInstall = stringResource(R.string.module_install)
                val confirmTitle = stringResource(R.string.module)
                var zipUris by remember { mutableStateOf<List<Uri>>(emptyList()) }
                val installConfirmDialog = rememberConfirmDialog(
                    onConfirm = { actions.onOpenFlash(zipUris) }
                )
                val selectZipLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.StartActivityForResult()
                ) { activityResult ->
                    if (activityResult.resultCode != RESULT_OK) return@rememberLauncherForActivityResult
                    val data = activityResult.data ?: return@rememberLauncherForActivityResult
                    val uris = mutableListOf<Uri>()
                    val clipData = data.clipData
                    if (clipData != null) {
                        for (i in 0 until clipData.itemCount) {
                            clipData.getItemAt(i)?.uri?.let { uris.add(it) }
                        }
                    } else {
                        data.data?.let { uris.add(it) }
                    }
                    if (uris.size == 1) {
                        actions.onOpenFlash(listOf(uris.first()))
                    } else if (uris.size > 1) {
                        zipUris = uris
                        val names = uris.mapIndexed { idx, uri -> "\n${idx + 1}. ${uri.getFileName(context)}" }
                            .joinToString("")
                        installConfirmDialog.showConfirm(
                            title = confirmTitle,
                            content = installPromptWithName.format(names),
                        )
                    }
                }
                FloatingActionButton(
                    modifier = Modifier
                        .windowInsetsPadding(miuixSafeInsets().only(WindowInsetsSides.End))
                        .padding(bottom = bottomInnerPadding + 20.dp, end = 20.dp)
                        .border(0.5.dp, Color.White.copy(alpha = 0.25f), CircleShape),
                    shadowElevation = 0.dp,
                    onClick = {
                        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
                            addCategory(Intent.CATEGORY_OPENABLE)
                            type = "application/zip"
                            putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true)
                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
                        }
                        selectZipLauncher.launch(intent)
                    },
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = moduleInstall,
                        modifier = Modifier.size(34.dp),
                        tint = colorScheme.onPrimary,
                    )
                }
            }
        },
        popupHost = {
            if (uiState.magiskInstalled) return@AppScaffold
            searchStatus.SearchPager(
                onSearchStatusChange = actions.onSearchStatusChange,
                defaultResult = {},
                searchBarTopPadding = dynamicTopPadding,
            ) {
                val imeBottom = WindowInsets.ime.asPaddingValues().calculateBottomPadding()
                KaoriosModuleList(
                    modifier = Modifier
                        .fillMaxSize()
                        .overScrollVertical(),
                    modules = uiState.searchResults,
                    updateInfoMap = uiState.updateInfo,
                    actions = actions,
                    onModuleAddShortcut = ::onModuleAddShortcut,
                    onShowInfo = { infoModuleId = it.id },
                    contentPadding = PaddingValues(
                        start = KaoriosTokens.HorizontalPadding.dp,
                        end = KaoriosTokens.HorizontalPadding.dp,
                        top = 8.dp,
                        bottom = maxOf(bottomInnerPadding, imeBottom),
                    ),
                )
            }
        },
        snackbarHost = {
            SnackbarHost(
                state = snackbarHostState,
                modifier = if (uiState.installButtonVisible) Modifier
                else Modifier.padding(bottom = bottomInnerPadding + 20.dp),
            )
        },
        contentWindowInsets = miuixSafeInsets().only(WindowInsetsSides.Horizontal),
    ) { innerPadding ->
        if (uiState.magiskInstalled) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    stringResource(R.string.module_magisk_conflict),
                    textAlign = TextAlign.Center,
                )
            }
            return@AppScaffold
        }
        val verticalPadding = innerPadding.verticalOnly()
        searchStatus.SearchBox {
            val pullToRefreshState = rememberPullToRefreshState()
            val refreshTexts = listOf(
                stringResource(R.string.refresh_pulling),
                stringResource(R.string.refresh_release),
                stringResource(R.string.refresh_refresh),
                stringResource(R.string.refresh_complete),
            )
            val contentPadding = PaddingValues(
                start = KaoriosTokens.HorizontalPadding.dp,
                end = KaoriosTokens.HorizontalPadding.dp,
                top = verticalPadding.calculateTopPadding() + 8.dp,
                bottom = bottomInnerPadding + FloatingActionButtonDefaults.MinHeight + 28.dp,
            )
            PullToRefresh(
                modifier = Modifier.padding(innerPadding.horizontalOnly()),
                isRefreshing = uiState.isRefreshing,
                pullToRefreshState = pullToRefreshState,
                onRefresh = {
                    actions.onRefresh()
                    refreshTick.intValue++
                },
                refreshTexts = refreshTexts,
                contentPadding = PaddingValues(top = verticalPadding.calculateTopPadding() + 6.dp),
            ) {
                if (modules.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(
                                top = verticalPadding.calculateTopPadding(),
                                bottom = bottomInnerPadding,
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (uiState.hasLoaded) {
                            Text(
                                stringResource(R.string.module_empty),
                                textAlign = TextAlign.Center,
                                color = colorScheme.onSurfaceVariantSummary,
                            )
                        }
                    }
                } else {
                    val latestModules = rememberUpdatedState(visibleModules)
                    val latestRefreshing = rememberUpdatedState(uiState.isRefreshing)
                    ScrollToTopOnChange(
                        listState,
                        uiState.sortEnabledFirst,
                        uiState.sortActionFirst,
                        uiState.sortWebUiFirst,
                        uiState.sortZygiskFirst,
                        uiState.sortMetamoduleFirst,
                        uiState.sortNameOrder,
                        uiState.sortManual,
                        filter,
                        refreshTick.intValue,
                        isBusy = { latestRefreshing.value },
                    ) { latestModules.value }

                    Box(modifier = if (backdrop != null) Modifier.layerBackdrop(backdrop) else Modifier) {
                        KaoriosModuleList(
                            modifier = Modifier
                                .fillMaxHeight()
                                .scrollEndHaptic()
                                .overScrollVertical()
                                .nestedScroll(scrollBehavior.nestedScrollConnection),
                            modules = visibleModules,
                            updateInfoMap = uiState.updateInfo,
                            actions = actions,
                            onModuleAddShortcut = ::onModuleAddShortcut,
                            onShowInfo = { infoModuleId = it.id },
                            contentPadding = contentPadding,
                            listState = listState,
                            reorderEnabled = uiState.sortManual,
                            header = {
                                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Text(
                                        text = stringResource(
                                            R.string.module_summary,
                                            enabledCount,
                                            updatableCount,
                                        ),
                                        modifier = Modifier.padding(horizontal = 4.dp),
                                        fontSize = 13.sp,
                                        color = colorScheme.onSurfaceVariantSummary,
                                    )
                                    if (!uiState.sortManual) {
                                        KaoriosSegmentedTabs(
                                            options = listOf(
                                                "${stringResource(R.string.kaorios_filter_all)} (${modules.size})",
                                                "${stringResource(R.string.kaorios_filter_enabled)} ($enabledCount)",
                                                "${stringResource(R.string.kaorios_filter_updates)} ($updatableCount)",
                                            ),
                                            selectedIndex = filter.ordinal,
                                            onSelect = { idx ->
                                                filter = KaoriosModuleFilter.entries.getOrElse(idx) {
                                                    KaoriosModuleFilter.All
                                                }
                                            },
                                        )
                                    }
                                }
                            },
                        )
                    }
                }
            }
        }
    }

    ModuleShortcutDialog(
        show = showShortcutDialog.value,
        onDismissRequest = { showShortcutDialog.value = false },
        shortcutState = shortcutState,
        onPickShortcutIcon = { pickShortcutIconLauncher.launch("image/*") },
        onDeleteShortcut = {
            shortcutState.deleteShortcut(context)
            showShortcutDialog.value = false
        },
        onConfirmShortcut = {
            shortcutState.createShortcut(context)
            showShortcutDialog.value = false
        },
    )

    val infoModule = infoModuleId?.let { id -> uiState.modules.firstOrNull { it.id == id } }
    if (infoModule != null) {
        ModuleInfoDialogMiuix(
            module = infoModule,
            updateInfo = uiState.updateInfo[infoModule.id],
            onDismiss = { infoModuleId = null },
            onBannerChanged = actions.onReloadModules,
        )
    }
}

@Composable
private fun KaoriosModuleList(
    modifier: Modifier = Modifier,
    modules: List<Module>,
    updateInfoMap: Map<String, ModuleUpdateInfo>,
    actions: ModuleActions,
    onModuleAddShortcut: (Module, ShortcutType) -> Unit,
    onShowInfo: (Module) -> Unit,
    contentPadding: PaddingValues,
    listState: LazyListState = rememberLazyListState(),
    reorderEnabled: Boolean = false,
    header: (@Composable () -> Unit)? = null,
) {
    val loadingDialog = rememberLoadingDialog()
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    val reorderableState = rememberReorderableLazyListState(listState) { from, to ->
        val fromModule = modules.firstOrNull { it.id == from.key }
        val toModule = modules.firstOrNull { it.id == to.key }
        if (fromModule != null && toModule != null) {
            actions.onMoveModule(fromModule, toModule)
        }
    }

    LazyColumn(
        state = listState,
        modifier = modifier.fillMaxHeight(),
        contentPadding = contentPadding,
        verticalArrangement = Arrangement.spacedBy(12.dp),
        overscrollEffect = null,
    ) {
        if (header != null) {
            item(key = "kaorios_module_header", contentType = "header") {
                header()
            }
        }
        items(items = modules, key = { it.id }, contentType = { "module" }) { module ->
            val currentModule = rememberUpdatedState(module)
            val updateInfo = updateInfoMap[module.id] ?: ModuleUpdateInfo.Empty
            ReorderableItem(
                state = reorderableState,
                key = module.id,
                enabled = reorderEnabled,
            ) { _ ->
                KaoriosModuleCard(
                    module = module,
                    updateUrl = updateInfo.downloadUrl,
                    onUninstall = { actions.onRequestUninstallConfirmation(currentModule.value) },
                    onUndoUninstall = {
                        scope.launch {
                            loadingDialog.withLoading { actions.onUndoUninstallModule(module) }
                        }
                    },
                    onCheckChanged = {
                        scope.launch {
                            loadingDialog.withLoading { actions.onToggleModule(module) }
                        }
                    },
                    onUpdate = {
                        scope.launch {
                            loadingDialog.withLoading {
                                actions.onRequestUpdateConfirmation(currentModule.value, updateInfo)
                            }
                        }
                    },
                    onExecuteAction = { actions.onExecuteModuleAction(currentModule.value) },
                    onAddActionShortcut = { type -> onModuleAddShortcut(currentModule.value, type) },
                    onOpenWebUi = { if (module.hasWebUi) actions.onOpenWebUi(module) },
                    onShowInfo = { onShowInfo(currentModule.value) },
                    dragHandleModifier = if (reorderEnabled) {
                        Modifier.draggableHandle(
                            onDragStarted = { haptic.performHapticFeedback(HapticFeedbackType.VirtualKey) },
                            onDragStopped = { actions.onCommitManualOrder() },
                        )
                    } else {
                        null
                    },
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Suppress("ModifierParameter")
@Composable
private fun KaoriosModuleCard(
    module: Module,
    updateUrl: String,
    onUndoUninstall: () -> Unit,
    onUninstall: () -> Unit,
    onCheckChanged: (Boolean) -> Unit,
    onUpdate: () -> Unit,
    onExecuteAction: () -> Unit,
    onAddActionShortcut: (ShortcutType) -> Unit,
    onOpenWebUi: () -> Unit,
    onShowInfo: () -> Unit,
    dragHandleModifier: Modifier? = null,
) {
    val accent = kaoriosAccentColor()
    val hasUpdate = updateUrl.isNotEmpty()
    val textDecoration = if (module.remove) TextDecoration.LineThrough else null
    val hasDescription = module.description.isNotBlank()
    val maxLinesLimit = LocalModuleDescriptionMaxLines.current
    var expanded by rememberSaveable(module.id) { mutableStateOf(false) }
    val banner = rememberModuleBanner(module.id, module.bannerPath)
    val dragInteraction = remember { MutableInteractionSource() }

    KaoriosCard(
        modifier = Modifier.fillMaxWidth(),
        onClick = { if (hasDescription) expanded = !expanded },
        onLongClick = onShowInfo,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .alpha(if (module.enabled || module.remove) 1f else 0.62f)
                .moduleBanner(banner, colorScheme.surfaceContainer)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = module.name,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = colorScheme.onSurface,
                        textDecoration = textDecoration,
                    )
                    Text(
                        text = "${module.version} · ${module.author}",
                        fontSize = 11.5.sp,
                        fontFamily = FontFamily.Monospace,
                        color = colorScheme.onSurfaceVariantSummary,
                        textDecoration = textDecoration,
                    )
                    if (module.metamodule || module.zygisk || module.suppressedByBuiltin) {
                        Row(
                            modifier = Modifier.padding(top = 4.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            if (module.metamodule) {
                                KaoriosStatusPill("META", accent.copy(alpha = 0.16f), accent)
                            }
                            if (module.zygisk) {
                                KaoriosStatusPill("ZYGISK", accent.copy(alpha = 0.16f), accent)
                            }
                            if (module.suppressedByBuiltin) {
                                KaoriosStatusPill(
                                    stringResource(R.string.module_suppressed_by_builtin),
                                    colorScheme.errorContainer,
                                    colorScheme.onErrorContainer,
                                )
                            }
                        }
                    }
                    module.preinitWarning()?.let {
                        Text(
                            text = stringResource(it),
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Medium,
                            color = colorScheme.error,
                        )
                    }
                }
                Switch(
                    enabled = !module.update,
                    checked = module.enabled,
                    onCheckedChange = { if (it != module.enabled) onCheckChanged(it) },
                )
                if (dragHandleModifier != null) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .then(dragHandleModifier)
                            .clickable(
                                interactionSource = dragInteraction,
                                indication = null,
                                onClick = {},
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DragHandle,
                            tint = colorScheme.onSurfaceVariantSummary,
                            contentDescription = stringResource(R.string.module_sort_manual_drag),
                        )
                    }
                }
            }

            if (hasDescription) {
                ExpandableDescriptionText(
                    text = module.description,
                    expanded = expanded,
                    maxLinesLimit = maxLinesLimit,
                    modifier = Modifier.fillMaxWidth(),
                    fontSize = 13.sp,
                    color = colorScheme.onSurfaceVariantSummary,
                    textDecoration = textDecoration,
                )
            }

            KaoriosDivider(modifier = Modifier.padding(horizontal = 0.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                AnimatedVisibility(
                    visible = module.enabled && !module.remove && !module.update,
                    enter = fadeIn(),
                    exit = fadeOut(),
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (module.hasActionScript) {
                            KaoriosActionPill(
                                icon = Icons.Rounded.PlayArrow,
                                label = stringResource(R.string.action),
                                containerColor = colorScheme.surfaceContainerHigh,
                                contentColor = colorScheme.onSurface,
                                onClick = onExecuteAction,
                                onLongClick = { onAddActionShortcut(ShortcutType.Action) },
                            )
                        }
                        if (module.hasWebUi) {
                            KaoriosActionPill(
                                icon = Icons.Rounded.Code,
                                label = stringResource(R.string.open),
                                containerColor = colorScheme.surfaceContainerHigh,
                                contentColor = colorScheme.onSurface,
                                onClick = onOpenWebUi,
                                onLongClick = { onAddActionShortcut(ShortcutType.WebUI) },
                            )
                        }
                    }
                }

                Spacer(Modifier.weight(1f))

                if (hasUpdate && !module.remove) {
                    KaoriosActionPill(
                        icon = MiuixIcons.Symbol.UploadCloud.toImageVector(),
                        label = stringResource(R.string.module_update),
                        containerColor = accent.copy(alpha = 0.16f),
                        contentColor = accent,
                        onClick = onUpdate,
                    )
                }

                KaoriosActionPill(
                    icon = if (module.remove) MiuixIcons.Symbol.Undo.toImageVector()
                    else MiuixIcons.Symbol.Delete.toImageVector(),
                    label = stringResource(if (module.remove) R.string.undo else R.string.uninstall),
                    containerColor = colorScheme.surfaceContainerHigh,
                    contentColor = if (module.remove) accent else colorScheme.onSurface,
                    onClick = if (module.remove) onUndoUninstall else onUninstall,
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun KaoriosActionPill(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    containerColor: Color,
    contentColor: Color,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null,
) {
    Row(
        modifier = Modifier
            .heightIn(min = 34.dp)
            .widthIn(min = 34.dp)
            .clip(CircleShape)
            .background(containerColor)
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick,
            )
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = contentColor,
            modifier = Modifier.size(16.dp),
        )
        Text(
            text = label,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            color = contentColor,
            maxLines = 1,
            softWrap = false,
        )
    }
}
