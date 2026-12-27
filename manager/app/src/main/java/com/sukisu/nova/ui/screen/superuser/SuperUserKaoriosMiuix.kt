package com.sukisu.nova.ui.screen.superuser

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sukisu.nova.R
import com.sukisu.nova.data.model.AppInfo
import com.sukisu.nova.ui.component.AppIconImage
import com.sukisu.nova.ui.component.ListPopupDefaults
import com.sukisu.nova.ui.component.ScrollToTopOnChange
import com.sukisu.nova.ui.component.SearchStatus
import com.sukisu.nova.ui.component.bottombar.miuixSafeInsets
import com.sukisu.nova.ui.component.miuix.AppScaffold
import com.sukisu.nova.ui.component.miuix.SearchBarFake
import com.sukisu.nova.ui.component.miuix.SearchBox
import com.sukisu.nova.ui.component.miuix.SearchPager
import com.sukisu.nova.ui.component.miuix.TopAppBar
import com.sukisu.nova.ui.kaorios.KaoriosCard
import com.sukisu.nova.ui.kaorios.KaoriosSegmentedTabs
import com.sukisu.nova.ui.kaorios.KaoriosStatusPill
import com.sukisu.nova.ui.kaorios.KaoriosTokens
import com.sukisu.nova.ui.kaorios.kaoriosAccentColor
import com.sukisu.nova.ui.kaorios.kaoriosCardBorderColor
import com.sukisu.nova.ui.theme.LocalBackgroundImagePath
import com.sukisu.nova.ui.theme.LocalEnableBlur
import com.sukisu.nova.ui.util.BlurredBar
import com.sukisu.nova.ui.util.CustomTextKey
import com.sukisu.nova.ui.util.customText
import com.sukisu.nova.ui.util.horizontalOnly
import com.sukisu.nova.ui.util.ownerNameForUid
import com.sukisu.nova.ui.util.rememberBlurBackdrop
import com.sukisu.nova.ui.util.verticalOnly
import com.sukisu.nova.ui.viewmodel.AppSortType
import top.yukonga.miuix.kmp.basic.DropdownImpl
import top.yukonga.miuix.kmp.basic.HorizontalDivider
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.ListPopupColumn
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.PopupPositionProvider
import top.yukonga.miuix.kmp.basic.PullToRefresh
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.rememberPullToRefreshState
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.glass.GlassIconButton
import top.yukonga.miuix.kmp.glass.glassSearchBarTransition
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.MoreCircle
import top.yukonga.miuix.kmp.icon.symbol.Next
import top.yukonga.miuix.kmp.icon.symbol.Notes
import top.yukonga.miuix.kmp.icon.symbol.Sort1
import top.yukonga.miuix.kmp.overlay.OverlayListPopup
import top.yukonga.miuix.kmp.symbol.SymbolWeights
import top.yukonga.miuix.kmp.symbol.rememberSymbolPainter
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.theme.MiuixTheme.colorScheme
import top.yukonga.miuix.kmp.utils.overScrollVertical
import top.yukonga.miuix.kmp.utils.scrollEndHaptic

private val KaoriosAppIconShape = RoundedCornerShape(12.dp)

@Composable
fun SuperUserPagerKaoriosMiuix(
    uiState: SuperUserUiState,
    actions: SuperUserActions,
    bottomInnerPadding: Dp,
) {
    val searchStatus = uiState.searchStatus
    val enableBlur = LocalEnableBlur.current
    val density = LocalDensity.current
    val scrollBehavior = MiuixScrollBehavior()
    val dynamicTopPadding by remember {
        derivedStateOf { 12.dp * (1f - scrollBehavior.state.collapsedFraction) }
    }
    val backdrop = rememberBlurBackdrop(enableBlur)
    val hasCustomBackground = LocalBackgroundImagePath.current.isNotEmpty()
    val barColor = if (backdrop != null || hasCustomBackground) Color.Transparent else colorScheme.surface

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
                    title = customText(CustomTextKey.PAGE_SUPERUSER),
                    navigationIcon = {
                        GlassIconButton(onClick = actions.onOpenSulog) {
                            Icon(
                                imageVector = MiuixIcons.Symbol.Notes.toImageVector(),
                                tint = colorScheme.onSurface,
                                contentDescription = stringResource(R.string.settings_sulog),
                            )
                        }
                    },
                    actions = {
                        Box {
                            val showSortPopup = remember { mutableStateOf(false) }
                            OverlayListPopup(
                                show = showSortPopup.value,
                                popupPositionProvider = ListPopupDefaults.MenuPositionProvider,
                                alignment = PopupPositionProvider.Align.TopEnd,
                                onDismissRequest = { showSortPopup.value = false },
                                content = {
                                    ListPopupColumn {
                                        val sortEntries = listOf(
                                            AppSortType.NAME to R.string.sort_by_name,
                                            AppSortType.PACKAGE_NAME to R.string.sort_by_package_name,
                                            AppSortType.INSTALL_TIME to R.string.sort_by_install_time,
                                            AppSortType.UPDATE_TIME to R.string.sort_by_update_time,
                                        )
                                        val sortConfig = uiState.sortConfig
                                        val sortGroupSize = sortEntries.size + 1
                                        sortEntries.forEachIndexed { index, (type, resId) ->
                                            DropdownImpl(
                                                text = stringResource(resId),
                                                optionSize = sortGroupSize,
                                                isSelected = sortConfig.sortType == type,
                                                index = index,
                                                onSelectedIndexChange = {
                                                    actions.onUpdateSortConfig(sortConfig.withType(type))
                                                    showSortPopup.value = false
                                                },
                                            )
                                        }
                                        HorizontalDivider(
                                            modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp),
                                            thickness = 1.dp,
                                        )
                                        DropdownImpl(
                                            text = stringResource(R.string.sort_reverse),
                                            optionSize = sortGroupSize,
                                            isSelected = sortConfig.reversed,
                                            index = sortEntries.size,
                                            onSelectedIndexChange = {
                                                actions.onUpdateSortConfig(sortConfig.toggleReversed())
                                                showSortPopup.value = false
                                            },
                                        )
                                    }
                                },
                            )
                            IconButton(
                                onClick = { showSortPopup.value = true },
                                holdDownState = showSortPopup.value,
                            ) {
                                Icon(
                                    imageVector = MiuixIcons.Symbol.Sort1.toImageVector(),
                                    tint = colorScheme.onSurface,
                                    contentDescription = stringResource(R.string.menu_sort),
                                )
                            }
                        }

                        Box {
                            val showTopPopup = remember { mutableStateOf(false) }
                            OverlayListPopup(
                                show = showTopPopup.value,
                                popupPositionProvider = ListPopupDefaults.MenuPositionProvider,
                                alignment = PopupPositionProvider.Align.TopEnd,
                                onDismissRequest = { showTopPopup.value = false },
                                content = {
                                    val isMultiUser = uiState.userIds.size > 1
                                    val size = if (isMultiUser) 2 else 1
                                    ListPopupColumn {
                                        DropdownImpl(
                                            text = stringResource(R.string.show_system_apps),
                                            isSelected = uiState.showSystemApps,
                                            optionSize = size,
                                            onSelectedIndexChange = {
                                                actions.onToggleShowSystemApps()
                                                showTopPopup.value = false
                                            },
                                            index = 0,
                                        )
                                        if (isMultiUser) {
                                            DropdownImpl(
                                                text = stringResource(R.string.show_only_primary_user_apps),
                                                isSelected = uiState.showOnlyPrimaryUserApps,
                                                optionSize = size,
                                                onSelectedIndexChange = {
                                                    actions.onToggleShowOnlyPrimaryUserApps()
                                                    showTopPopup.value = false
                                                },
                                                index = 1,
                                            )
                                        }
                                    }
                                },
                            )
                            IconButton(
                                onClick = { showTopPopup.value = true },
                                holdDownState = showTopPopup.value,
                            ) {
                                Icon(
                                    imageVector = MiuixIcons.Symbol.MoreCircle.toImageVector(),
                                    tint = colorScheme.onSurface,
                                    contentDescription = null,
                                )
                            }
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
        popupHost = {
            val expandedSearchUids = remember { mutableStateOf(setOf<Int>()) }
            LaunchedEffect(uiState.searchResults) {
                expandedSearchUids.value = uiState.searchResults
                    .filter { it.apps.size > 1 }
                    .map { it.uid }
                    .toSet()
            }
            searchStatus.SearchPager(
                onSearchStatusChange = actions.onSearchStatusChange,
                defaultResult = {
                    val imeBottom = WindowInsets.ime.asPaddingValues().calculateBottomPadding()
                    if (uiState.recentlyInstalledResults.isNotEmpty()) {
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxSize()
                                .overScrollVertical(),
                            contentPadding = PaddingValues(horizontal = KaoriosTokens.HorizontalPadding.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            item {
                                Text(
                                    text = stringResource(R.string.recently_installed),
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = colorScheme.onSurfaceVariantSummary,
                                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 6.dp),
                                )
                            }
                            items(uiState.recentlyInstalledResults, key = { it.uid }) { group ->
                                KaoriosSuperUserRow(
                                    group = group,
                                    onToggleExpand = {},
                                    onClick = { actions.onOpenProfile(group) },
                                )
                            }
                            item { Spacer(Modifier.height(maxOf(bottomInnerPadding, imeBottom))) }
                        }
                    }
                },
                searchBarTopPadding = dynamicTopPadding,
            ) {
                val imeBottom = WindowInsets.ime.asPaddingValues().calculateBottomPadding()
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .overScrollVertical(),
                    contentPadding = PaddingValues(
                        start = KaoriosTokens.HorizontalPadding.dp,
                        end = KaoriosTokens.HorizontalPadding.dp,
                        top = 8.dp,
                    ),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(uiState.searchResults, key = { it.uid }) { group ->
                        val expanded = expandedSearchUids.value.contains(group.uid)
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            KaoriosSuperUserRow(
                                group = group,
                                onToggleExpand = {
                                    if (group.apps.size > 1) {
                                        expandedSearchUids.value =
                                            if (expanded) expandedSearchUids.value - group.uid
                                            else expandedSearchUids.value + group.uid
                                    }
                                },
                                onClick = { actions.onOpenProfile(group) },
                            )
                            AnimatedVisibility(
                                visible = expanded && group.apps.size > 1,
                                enter = expandVertically() + fadeIn(),
                                exit = shrinkVertically() + fadeOut(),
                            ) {
                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    group.apps.forEach { app ->
                                        KaoriosSimpleAppRow(
                                            app = app,
                                            matched = group.matchedIdentifiers.contains(app.displayIdentifier),
                                        )
                                    }
                                }
                            }
                        }
                    }
                    item { Spacer(Modifier.height(maxOf(bottomInnerPadding, imeBottom))) }
                }
            }
        },
        contentWindowInsets = miuixSafeInsets().only(WindowInsetsSides.Horizontal),
    ) { innerPadding ->
        val verticalPadding = innerPadding.verticalOnly()
        val lazyListState = rememberLazyListState()
        searchStatus.SearchBox {
            val refreshTick = remember { mutableIntStateOf(0) }
            var filter by rememberSaveable { mutableStateOf(AppFilter.All) }
            val visibleApps = remember(uiState.groupedApps, filter) {
                when (filter) {
                    AppFilter.All -> uiState.groupedApps
                    AppFilter.Root -> uiState.groupedApps.filter { it.anyAllowSu }
                    AppFilter.Custom -> uiState.groupedApps.filter { it.anyCustom }
                }
            }
            val latestApps = rememberUpdatedState(visibleApps)
            val latestRefreshing = rememberUpdatedState(uiState.isRefreshing)
            ScrollToTopOnChange(
                lazyListState,
                uiState.sortConfig,
                uiState.showSystemApps,
                uiState.showOnlyPrimaryUserApps,
                filter,
                refreshTick.intValue,
                isBusy = { latestRefreshing.value },
            ) { latestApps.value }

            val pullToRefreshState = rememberPullToRefreshState()
            val refreshTexts = listOf(
                stringResource(R.string.refresh_pulling),
                stringResource(R.string.refresh_release),
                stringResource(R.string.refresh_refresh),
                stringResource(R.string.refresh_complete),
            )
            val expandedUids = remember { mutableStateOf(setOf<Int>()) }
            val grantedCount = remember(uiState.groupedApps) { uiState.groupedApps.count { it.anyAllowSu } }
            val customCount = remember(uiState.groupedApps) { uiState.groupedApps.count { it.anyCustom } }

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
                Box(modifier = if (backdrop != null) Modifier.layerBackdrop(backdrop) else Modifier) {
                    LazyColumn(
                        state = lazyListState,
                        modifier = Modifier
                            .fillMaxHeight()
                            .scrollEndHaptic()
                            .overScrollVertical()
                            .nestedScroll(scrollBehavior.nestedScrollConnection),
                        contentPadding = PaddingValues(
                            start = KaoriosTokens.HorizontalPadding.dp,
                            end = KaoriosTokens.HorizontalPadding.dp,
                            top = verticalPadding.calculateTopPadding() + 8.dp,
                        ),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        overscrollEffect = null,
                    ) {
                        item(key = "kaorios_su_header") {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Text(
                                        text = stringResource(
                                            R.string.superuser_granted_summary,
                                            grantedCount,
                                            uiState.groupedApps.size,
                                        ),
                                        fontSize = 13.sp,
                                        color = colorScheme.onSurfaceVariantSummary,
                                        modifier = Modifier.weight(1f),
                                    )
                                    val accent = kaoriosAccentColor()
                                    Box(
                                        modifier = Modifier
                                            .clip(CircleShape)
                                            .background(
                                                if (uiState.showSystemApps) accent.copy(alpha = 0.16f)
                                                else colorScheme.surfaceContainerHigh
                                            )
                                            .border(
                                                0.5.dp,
                                                if (uiState.showSystemApps) accent.copy(alpha = 0.45f)
                                                else kaoriosCardBorderColor(),
                                                CircleShape,
                                            )
                                            .clickable(onClick = actions.onToggleShowSystemApps)
                                            .padding(horizontal = 10.dp, vertical = 5.dp),
                                    ) {
                                        Text(
                                            text = stringResource(R.string.superuser_filter_system),
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = if (uiState.showSystemApps) accent else colorScheme.onSurfaceVariantSummary,
                                        )
                                    }
                                }
                                KaoriosSegmentedTabs(
                                    options = listOf(
                                        "${stringResource(R.string.superuser_filter_all)} (${uiState.groupedApps.size})",
                                        "ROOT ($grantedCount)",
                                        "${stringResource(R.string.profile_custom)} ($customCount)",
                                    ),
                                    selectedIndex = filter.ordinal,
                                    onSelect = { index -> filter = AppFilter.entries.getOrElse(index) { AppFilter.All } },
                                )
                            }
                        }

                        items(visibleApps, key = { it.uid }, contentType = { "group" }) { group ->
                            val expanded = expandedUids.value.contains(group.uid)
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                KaoriosSuperUserRow(
                                    group = group,
                                    onToggleExpand = {
                                        if (group.apps.size > 1) {
                                            expandedUids.value =
                                                if (expanded) expandedUids.value - group.uid
                                                else expandedUids.value + group.uid
                                        }
                                    },
                                    onClick = { actions.onOpenProfile(group) },
                                )
                                AnimatedVisibility(
                                    visible = expanded && group.apps.size > 1,
                                    enter = expandVertically() + fadeIn(),
                                    exit = shrinkVertically() + fadeOut(),
                                ) {
                                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        group.apps.forEach { app ->
                                            KaoriosSimpleAppRow(app = app)
                                        }
                                    }
                                }
                            }
                        }

                        item { Spacer(Modifier.height(bottomInnerPadding + 12.dp)) }
                    }
                }
            }
        }
    }
}

@Composable
private fun KaoriosSuperUserRow(
    group: GroupedApps,
    onToggleExpand: () -> Unit,
    onClick: () -> Unit,
) {
    val accent = kaoriosAccentColor()
    val userId = group.uid / 100000
    val umountBg = colorScheme.surfaceContainerHighest
    val umountFg = colorScheme.onSurfaceVariantSummary
    val customBg = colorScheme.secondaryContainer
    val customFg = colorScheme.onSecondaryContainer
    val tags = remember(
        group.anyAllowSu, group.shouldUmount, group.anyCustom, userId, accent,
        umountBg, umountFg, customBg, customFg,
    ) {
        buildList {
            if (group.anyAllowSu) add(StatusMeta("ROOT", accent.copy(alpha = 0.16f), accent))
            if (group.shouldUmount) add(StatusMeta("UMOUNT", umountBg, umountFg))
            if (group.anyCustom) add(StatusMeta("CUSTOM", customBg, customFg))
            if (userId != 0) add(StatusMeta("USER $userId", customBg, customFg))
        }
    }

    KaoriosCard(
        modifier = Modifier.fillMaxWidth(),
        onClick = onClick,
        onLongClick = if (group.apps.size > 1) onToggleExpand else null,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            AppIconImage(
                packageInfo = group.primary.packageInfo,
                label = group.primary.label,
                modifier = Modifier
                    .size(40.dp)
                    .clip(KaoriosAppIconShape),
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (group.apps.size > 1) ownerNameForUid(group.uid) else group.primary.label,
                    modifier = Modifier.basicMarquee(),
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = colorScheme.onSurface,
                    maxLines = 1,
                    softWrap = false,
                )
                Text(
                    text = if (group.apps.size > 1) {
                        "${stringResource(R.string.group_contains_apps, group.apps.size)} · UID ${group.uid}"
                    } else {
                        "${group.primary.displayIdentifier} · UID ${group.uid}"
                    },
                    modifier = Modifier.basicMarquee(),
                    fontSize = 11.5.sp,
                    fontFamily = FontFamily.Monospace,
                    color = colorScheme.onSurfaceVariantSummary,
                    maxLines = 1,
                    softWrap = false,
                )
            }
            if (tags.isNotEmpty()) {
                Column(
                    horizontalAlignment = Alignment.End,
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    tags.forEach { tag ->
                        KaoriosStatusPill(
                            text = tag.label,
                            containerColor = tag.bg,
                            contentColor = tag.fg,
                        )
                    }
                }
            }
            val layoutDirection = LocalLayoutDirection.current
            Image(
                modifier = Modifier
                    .padding(start = 8.dp)
                    .size(width = 10.dp, height = 16.dp)
                    .wrapContentSize(unbounded = true)
                    .size(width = 12.dp, height = 32.dp)
                    .graphicsLayer {
                        if (layoutDirection == LayoutDirection.Rtl) scaleX = -1f
                    },
                painter = rememberSymbolPainter(
                    MiuixIcons.Symbol.Next,
                    weight = SymbolWeights.Light,
                ),
                contentDescription = null,
                colorFilter = ColorFilter.tint(colorScheme.onSurfaceVariantActions),
            )
        }
    }
}

@Composable
private fun KaoriosSimpleAppRow(
    app: AppInfo,
    matched: Boolean = false,
) {
    val accent = kaoriosAccentColor()
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .padding(start = 10.dp)
                .width(4.dp)
                .height(22.dp)
                .clip(CircleShape)
                .background(if (matched) accent else accent.copy(alpha = 0.35f)),
        )
        KaoriosCard(
            modifier = Modifier
                .weight(1f)
                .padding(start = 8.dp),
            cornerRadius = 16.dp,
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                AppIconImage(
                    packageInfo = app.packageInfo,
                    label = app.label,
                    modifier = Modifier
                        .size(34.dp)
                        .clip(RoundedCornerShape(10.dp)),
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = app.label,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium,
                        color = colorScheme.onSurface,
                        maxLines = 1,
                    )
                    Text(
                        text = app.displayIdentifier,
                        fontSize = 11.sp,
                        fontFamily = FontFamily.Monospace,
                        color = colorScheme.onSurfaceVariantSummary,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}
