package com.sukisu.nova.ui.kaorios

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sukisu.nova.ui.theme.LocalBackgroundImagePath
import com.sukisu.nova.ui.theme.LocalCardBackgroundAlpha
import com.sukisu.nova.ui.theme.isInDarkTheme
import top.yukonga.miuix.kmp.basic.HorizontalDivider
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme.colorScheme

@Composable
fun kaoriosAccentColor(): Color =
    if (isInDarkTheme()) KaoriosTokens.AccentDark else KaoriosTokens.AccentLight

@Composable
fun kaoriosCardBorderColor(): Color =
    if (isInDarkTheme()) Color.White.copy(alpha = 0.14f) else Color.Black.copy(alpha = 0.08f)

@Composable
fun kaoriosCardContainerColor(
    baseColor: Color = colorScheme.surfaceContainer,
): Color {
    val hasCustomBackground = LocalBackgroundImagePath.current.isNotEmpty()
    return if (hasCustomBackground) {
        val alpha = LocalCardBackgroundAlpha.current.coerceAtLeast(if (isInDarkTheme()) 0.48f else 0.62f)
        baseColor.copy(alpha = alpha)
    } else {
        baseColor
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun KaoriosCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = KaoriosTokens.CardRadius.dp,
    containerColor: Color = kaoriosCardContainerColor(),
    borderColor: Color = kaoriosCardBorderColor(),
    onClick: (() -> Unit)? = null,
    onLongClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val shape = remember(cornerRadius) {
        if (cornerRadius == KaoriosTokens.CardRadius.dp) KaoriosTokens.CardShape
        else RoundedCornerShape(cornerRadius)
    }
    val clickModifier = if (onClick != null || onLongClick != null) {
        Modifier.combinedClickable(
            onClick = { onClick?.invoke() },
            onLongClick = onLongClick,
        )
    } else {
        Modifier
    }
    Column(
        modifier = modifier
            .clip(shape)
            .background(containerColor)
            .border(width = 0.5.dp, color = borderColor, shape = shape)
            .then(clickModifier),
        content = content,
    )
}

@Composable
fun KaoriosSectionTitle(
    title: String,
    modifier: Modifier = Modifier,
) {
    Text(
        text = title,
        modifier = modifier.padding(start = 10.dp, end = 10.dp, top = 6.dp, bottom = 6.dp),
        fontSize = 13.sp,
        fontWeight = FontWeight.SemiBold,
        color = colorScheme.onSurfaceVariantSummary,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
}

@Composable
fun KaoriosStatusPill(
    text: String,
    containerColor: Color,
    contentColor: Color,
    modifier: Modifier = Modifier,
    borderColor: Color? = null,
) {
    val borderMod = if (borderColor != null) {
        Modifier.border(0.5.dp, borderColor, CircleShape)
    } else {
        Modifier
    }
    Box(
        modifier = modifier
            .clip(CircleShape)
            .background(containerColor)
            .then(borderMod)
            .padding(horizontal = 9.dp, vertical = 4.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            color = contentColor,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
fun KaoriosSegmentedTabs(
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (options.isEmpty()) return
    val trackShape = RoundedCornerShape(KaoriosTokens.TabTrackRadius.dp)
    val itemShape = RoundedCornerShape((KaoriosTokens.TabTrackRadius - 3).dp)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(trackShape)
            .background(kaoriosCardContainerColor(colorScheme.surfaceContainerHigh))
            .border(0.5.dp, kaoriosCardBorderColor(), trackShape)
            .padding(3.dp),
        horizontalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        options.forEachIndexed { index, label ->
            val selected = index == selectedIndex
            Box(
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 34.dp)
                    .clip(itemShape)
                    .background(
                        if (selected) colorScheme.surfaceContainer else Color.Transparent
                    )
                    .then(
                        if (selected) {
                            Modifier.border(0.5.dp, kaoriosCardBorderColor(), itemShape)
                        } else {
                            Modifier
                        }
                    )
                    .clickable { onSelect(index) }
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = label,
                    fontSize = 12.sp,
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                    color = if (selected) colorScheme.onSurface else colorScheme.onSurfaceVariantSummary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
fun KaoriosDivider(
    modifier: Modifier = Modifier,
) {
    HorizontalDivider(
        modifier = modifier.padding(horizontal = 16.dp),
        thickness = 0.5.dp,
        color = colorScheme.dividerLine.copy(alpha = 0.7f),
    )
}

@Composable
fun KaoriosInfoRow(
    label: String,
    value: String,
    onClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .heightIn(min = 48.dp)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(
            text = label,
            fontSize = 14.sp,
            fontWeight = FontWeight.Medium,
            color = colorScheme.onSurface,
        )
        Text(
            text = value,
            modifier = Modifier.weight(1f),
            fontSize = 12.sp,
            fontFamily = FontFamily.Monospace,
            color = colorScheme.onSurfaceVariantSummary,
            textAlign = TextAlign.End,
            maxLines = 3,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
