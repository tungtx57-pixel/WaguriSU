package com.sukisu.nova.ui.component.bottombar

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.captionBar
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.CornerSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Extension
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.changedToUp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.sukisu.nova.Natives
import com.sukisu.nova.ui.LocalMainPagerState
import com.sukisu.nova.ui.theme.ColorMode
import com.sukisu.nova.ui.theme.LocalBackgroundImagePath
import com.sukisu.nova.ui.theme.LocalCardBackgroundAlpha
import com.sukisu.nova.ui.theme.LocalColorMode
import com.sukisu.nova.ui.theme.LocalEnableBlur
import com.sukisu.nova.ui.theme.LocalEnableProgressiveBlur
import com.sukisu.nova.ui.theme.isInDarkTheme
import com.sukisu.nova.ui.util.customText
import com.sukisu.nova.ui.util.rememberBackdropWithAppBackground
import com.sukisu.nova.ui.util.rememberProgressiveBarBlurModifier
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.BadgedBox
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.blur.LayerBackdrop
import top.yukonga.miuix.kmp.blur.ProgressiveBlur
import top.yukonga.miuix.kmp.glass.GlassMotion
import top.yukonga.miuix.kmp.glass.GlassNavigationBarDefaults
import top.yukonga.miuix.kmp.glass.glassPanel
import top.yukonga.miuix.kmp.glass.glassPressScale
import top.yukonga.miuix.kmp.material.GlassDefaults
import top.yukonga.miuix.kmp.material.GlassShape
import top.yukonga.miuix.kmp.material.GlassShadows
import top.yukonga.miuix.kmp.material.isRuntimeShaderSupported
import top.yukonga.miuix.kmp.theme.MiuixTheme
import kotlin.math.abs
import kotlin.math.roundToInt

private val KaoriosBarHeight = 54.dp
private val KaoriosContentPaddingHorizontal = 8.dp
private val KaoriosIndicatorOverhang = 5.dp
private val KaoriosIndicatorPaddingVertical = 3.dp

/**
 * Floating glass capsule navigation dock matched to Kaorios Toolbox's `GlassNavigationBar`
 * (`tq.java`, `hn.java`, `aq.java`, `k91.java`), kept separate from WaguriSU's [GlassDockMiuix].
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
        val outlinedIcon = when (destination) {
            BottomBarDestination.Home -> Icons.Outlined.Home
            BottomBarDestination.SuperUser -> Icons.Outlined.Shield
            BottomBarDestination.Module -> Icons.Outlined.Extension
            BottomBarDestination.Setting -> Icons.Outlined.Settings
        }
        GlassDockItem(
            icon = outlinedIcon,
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
    val tintAlpha = if (hasCustomBackground) {
        LocalCardBackgroundAlpha.current.coerceAtMost(0.32f)
    } else {
        0.45f
    }

    val edgeBlurModifier = if (progressiveActive) {
        rememberProgressiveBarBlurModifier(
            backdrop = blurBackdrop ?: backdrop,
            gradient = ProgressiveBlur.Bottom.copy(curve = 0.65f),
            tint = surfaceTint,
            tintAlpha = tintAlpha,
            blurRadius = 16f,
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
        KaoriosGlassDock(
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

@Composable
private fun KaoriosGlassDock(
    items: List<GlassDockItem>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    backdrop: Backdrop?,
    modifier: Modifier = Modifier,
) {
    if (items.isEmpty()) return
    val index = selectedIndex.coerceIn(0, items.lastIndex)
    val density = LocalDensity.current
    val layoutDirection = LocalLayoutDirection.current
    val scope = rememberCoroutineScope()
    val dark = isInDarkTheme()
    val isMonet = ColorMode.fromValue(LocalColorMode.current).isMonet
    val surfaceContainer = MiuixTheme.colorScheme.surfaceContainer

    // Matches Kaorios (`tq.java:979-990`, `aq.java:1116-1143`): crisp onBackground inside a
    // frosted translucent pill in non-Monet themes; primary tint when Monet is enabled.
    val selectedColor = if (isMonet) MiuixTheme.colorScheme.primary else MiuixTheme.colorScheme.onBackground
    val unselectedColor = MiuixTheme.colorScheme.onBackground.copy(alpha = if (dark) 0.80f else 0.72f)
    val indicatorBase = if (isMonet) MiuixTheme.colorScheme.primary else if (dark) Color.White else Color.Black
    val indicatorRest = indicatorBase.copy(alpha = if (dark) 0.16f else 0.08f)
    val indicatorPressed = indicatorBase.copy(alpha = if (dark) 0.28f else 0.18f)
    val indicatorBorder = (if (dark) Color.White else Color.Black).copy(alpha = if (dark) 0.14f else 0.06f)

    val shape = remember {
        GlassShape(CornerSize(50), CornerSize(50), CornerSize(50), CornerSize(50))
    }
    val contentInset = with(density) { KaoriosContentPaddingHorizontal.toPx() }
    val overhang = with(density) { KaoriosIndicatorOverhang.toPx() }
    val indicatorHeight = KaoriosBarHeight - KaoriosIndicatorPaddingVertical * 2

    var barWidthPx by remember { mutableIntStateOf(0) }
    var pressedIndex by remember { mutableIntStateOf(-1) }
    var dragging by remember { mutableStateOf(false) }
    var settleGeneration by remember { mutableIntStateOf(0) }
    val left = remember { Animatable(0f) }
    val right = remember { Animatable(0f) }

    val slotWidth = if (barWidthPx > 0) {
        ((barWidthPx - contentInset * 2f) / items.size).coerceAtLeast(0f)
    } else {
        0f
    }

    fun animateIndicator(
        newLeft: Float,
        newRight: Float,
        leftSpring: SpringSpec<Float> = GlassMotion.edgeSpring(newLeft <= left.value),
        rightSpring: SpringSpec<Float> = GlassMotion.edgeSpring(newLeft > left.value),
    ) {
        if (left.targetValue == newLeft && right.targetValue == newRight) return
        scope.launch { left.animateTo(newLeft, leftSpring) }
        scope.launch { right.animateTo(newRight, rightSpring) }
    }

    LaunchedEffect(index, settleGeneration, items.size, contentInset, overhang, barWidthPx) {
        if (dragging || slotWidth <= 0f) return@LaunchedEffect
        val targetLeft = contentInset - overhang + index * slotWidth
        val targetRight = contentInset + overhang + (index + 1) * slotWidth
        if (right.value <= left.value) {
            left.snapTo(targetLeft)
            right.snapTo(targetRight)
        } else {
            animateIndicator(targetLeft, targetRight)
        }
    }

    val onSelectState by rememberUpdatedState(onSelect)
    val pressedIndicator = pressedIndex >= 0
    val indicatorFill by animateColorAsState(
        targetValue = if (pressedIndicator) indicatorPressed else indicatorRest,
        animationSpec = if (pressedIndicator) {
            GlassMotion.navPressEnter()
        } else {
            GlassMotion.navPressExit()
        },
        label = "kaoriosDockIndicator",
    )
    val indicatorScale by animateFloatAsState(
        targetValue = if (pressedIndicator) {
            glassPressScale(with(density) { indicatorHeight.toPx() }, density.density)
        } else {
            1f
        },
        animationSpec = if (pressedIndicator) GlassMotion.pressDown() else GlassMotion.pressUp(),
        label = "kaoriosDockIndicatorPress",
    )

    // Matches Kaorios (`k91.java:24-28`) bottom inset calculation.
    val navBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val captionBarBottom = WindowInsets.captionBar.asPaddingValues().calculateBottomPadding()
    val systemBottom = maxOf(navBarBottom, captionBarBottom)
    val bottomPadding = when {
        systemBottom <= 16.dp -> 20.dp
        systemBottom < 28.dp -> systemBottom + 12.dp
        else -> systemBottom
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(bottom = bottomPadding)
            .heightIn(min = KaoriosBarHeight)
            .glassPanel(
                backdrop = backdrop,
                shape = shape,
                style = GlassDefaults.Style,
                material = GlassNavigationBarDefaults.material(),
                stroke = GlassNavigationBarDefaults.stroke(),
                shadow = GlassShadows.Float,
                shading = false,
                fallback = if (backdrop == null || !isRuntimeShaderSupported()) {
                    Modifier
                        .clip(shape)
                        .background(surfaceContainer.copy(alpha = if (dark) 0.88f else 0.92f))
                        .border(0.5.dp, indicatorBorder, shape)
                } else {
                    null
                },
            )
            .onSizeChanged { barWidthPx = it.width }
            .pointerInput(
                items.size,
                contentInset,
                slotWidth,
                overhang,
                layoutDirection,
            ) {
                if (slotWidth <= 0f) return@pointerInput
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val selectionWidth = size.width.toFloat()
                    val travelStart = contentInset - overhang
                    if (selectionWidth <= contentInset * 2f) return@awaitEachGesture
                    val chipWidth = slotWidth + overhang * 2f
                    val maxLeft = (selectionWidth - chipWidth).coerceAtLeast(travelStart)

                    fun logical(x: Float) =
                        if (layoutDirection == LayoutDirection.Rtl) selectionWidth - x else x

                    fun indexAt(x: Float): Int =
                        ((logical(x) - contentInset) / slotWidth)
                            .toInt()
                            .coerceIn(0, items.lastIndex)

                    val downX = logical(down.position.x)
                    var selectionX = downX
                    var current = indexAt(down.position.x)
                    pressedIndex = current
                    dragging = true
                    val pressedLeft = travelStart + current * slotWidth
                    animateIndicator(
                        pressedLeft,
                        pressedLeft + chipWidth,
                        GlassMotion.edgeSpring(true),
                        GlassMotion.edgeSpring(false),
                    )
                    var grabOffset = Float.NaN
                    try {
                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                            if (change.isConsumed) break
                            if (!change.pressed) {
                                if (change.changedToUp()) {
                                    change.consume()
                                    onSelectState(current)
                                }
                                break
                            }
                            val pointerDelta = change.position.x - change.previousPosition.x
                            val delta = if (layoutDirection == LayoutDirection.Rtl) {
                                -pointerDelta
                            } else {
                                pointerDelta
                            }
                            selectionX += delta
                            if (grabOffset.isNaN()) {
                                if (abs(selectionX - downX) < viewConfiguration.touchSlop) {
                                    pressedIndex = indexAt(change.position.x)
                                    continue
                                }
                                grabOffset = downX - pressedLeft
                            }
                            val x = logical(change.position.x)
                            val chipLeft = (x - grabOffset).coerceIn(travelStart, maxLeft)
                            val next = indexAt(change.position.x)
                            val target = kaoriosDockDragTarget(
                                left = chipLeft,
                                width = chipWidth,
                                minLeft = travelStart,
                                maxRight = selectionWidth,
                                delta = delta,
                                changedItem = next != current,
                            )
                            animateIndicator(
                                target.left,
                                target.right,
                                target.leftSpring,
                                target.rightSpring,
                            )
                            current = next
                            pressedIndex = next
                            change.consume()
                        }
                    } finally {
                        pressedIndex = -1
                        dragging = false
                        settleGeneration++
                    }
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        // Active sliding capsule pill: matchParentSize() gives it the full capsule height minus
        // the 3dp vertical inset (48dp inside 54dp), matching Kaorios (`tq.java:1399`).
        Box(
            modifier = Modifier
                .matchParentSize()
                .padding(vertical = KaoriosIndicatorPaddingVertical)
                .layout { measurable, constraints ->
                    val containerWidth = constraints.maxWidth.toFloat()
                    val rawBounds = if (right.value <= left.value && containerWidth > contentInset * 2f) {
                        val fallbackSlot = ((containerWidth - contentInset * 2f) / items.size).coerceAtLeast(0f)
                        val start = contentInset - overhang + index * fallbackSlot
                        val end = contentInset + overhang + (index + 1) * fallbackSlot
                        kaoriosDockIndicatorBounds(start, end, containerWidth, contentInset - overhang)
                    } else {
                        kaoriosDockIndicatorBounds(left.value, right.value, containerWidth, contentInset - overhang)
                    }
                    val start = rawBounds.first.roundToInt()
                    val width = (rawBounds.second.roundToInt() - start).coerceAtLeast(0)
                    val placeable = measurable.measure(
                        constraints.copy(minWidth = width, maxWidth = width),
                    )
                    layout(constraints.maxWidth, placeable.height) {
                        placeable.placeRelative(IntOffset(start, 0))
                    }
                }
                .graphicsLayer {
                    scaleX = indicatorScale
                    scaleY = indicatorScale
                }
                .clip(CircleShape)
                .drawBehind { drawRect(indicatorFill) }
                .border(0.5.dp, indicatorBorder, CircleShape),
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .selectableGroup()
                .padding(horizontal = KaoriosContentPaddingHorizontal),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            items.forEachIndexed { position, item ->
                val selected = position == index
                val tint by animateColorAsState(
                    targetValue = if (selected) selectedColor else unselectedColor,
                    animationSpec = GlassMotion.navContent(),
                    label = "kaoriosDockTint",
                )
                val pressAlpha by animateFloatAsState(
                    targetValue = if (pressedIndex == position) {
                        GlassNavigationBarDefaults.PressedAlpha
                    } else {
                        1f
                    },
                    animationSpec = GlassMotion.navContentFloat(),
                    label = "kaoriosDockPress",
                )
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = KaoriosBarHeight)
                        .graphicsLayer { alpha = pressAlpha }
                        .semantics(mergeDescendants = true) {
                            role = Role.Tab
                            this.selected = selected
                            (item.contentDescription ?: item.label).let {
                                contentDescription = it
                            }
                            onClick {
                                onSelectState(position)
                                true
                            }
                        }
                        .onKeyEvent { event ->
                            val activationKey = event.key == Key.Enter ||
                                event.key == Key.NumPadEnter ||
                                event.key == Key.Spacebar
                            if (activationKey) {
                                if (event.type == KeyEventType.KeyUp) {
                                    onSelectState(position)
                                }
                                true
                            } else {
                                false
                            }
                        }
                        .focusable()
                        .padding(horizontal = KaoriosIndicatorOverhang, vertical = 5.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(1.dp, Alignment.CenterVertically),
                ) {
                    val icon: @Composable () -> Unit = {
                        BottomBarIconContent(
                            icon = item.icon,
                            iconPath = item.iconPath,
                            contentDescription = item.contentDescription,
                            tint = tint,
                            size = GlassNavigationBarDefaults.IconSize,
                        )
                    }
                    if (item.badge != null) {
                        BadgedBox(badge = { item.badge.invoke() }) { icon() }
                    } else {
                        icon()
                    }
                    Text(
                        text = item.label,
                        color = tint,
                        fontSize = with(density) { GlassNavigationBarDefaults.LabelSize.toSp() },
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

private class KaoriosDockDragTarget(
    val left: Float,
    val right: Float,
    val leftSpring: SpringSpec<Float>,
    val rightSpring: SpringSpec<Float>,
)

private fun kaoriosDockDragTarget(
    left: Float,
    width: Float,
    minLeft: Float,
    maxRight: Float,
    delta: Float,
    changedItem: Boolean,
): KaoriosDockDragTarget {
    val start = left.coerceIn(minLeft, (maxRight - width).coerceAtLeast(minLeft))
    val end = start + width
    val trail = if (changedItem) 0f else (abs(delta) * 4f).coerceAtMost(60f)
    return KaoriosDockDragTarget(
        left = if (delta > 0f && end < maxRight) start - trail else start,
        right = if (delta < 0f && start > minLeft) end + trail else end,
        leftSpring = if (changedItem) {
            GlassMotion.edgeSpring(delta < 0f)
        } else {
            GlassMotion.navDragFollow()
        },
        rightSpring = if (changedItem) {
            GlassMotion.edgeSpring(delta > 0f)
        } else {
            GlassMotion.navDragFollow()
        },
    )
}

private fun kaoriosDockIndicatorBounds(
    left: Float,
    right: Float,
    containerWidth: Float,
    inset: Float,
): Pair<Float, Float> {
    val min = inset.coerceIn(0f, containerWidth.coerceAtLeast(0f) / 2f)
    val max = (containerWidth - inset.coerceAtLeast(0f)).coerceAtLeast(min)
    val start = left.coerceIn(min, max)
    return start to right.coerceIn(start, max)
}
