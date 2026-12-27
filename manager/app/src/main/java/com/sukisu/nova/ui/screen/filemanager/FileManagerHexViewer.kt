package com.sukisu.nova.ui.screen.filemanager

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.captionBar
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sukisu.nova.R
import com.sukisu.nova.ui.component.rememberControlledTextFieldState
import java.util.Locale

@Composable
internal fun FileManagerHexViewerOverlay(
    hex: HexViewerState,
    theme: FileManagerTheme,
    topPadding: Dp,
    onLoadPage: (Long) -> Unit,
    onSearch: (String, Boolean) -> Unit,
    onPatchByte: (Long, String) -> Unit,
    onClose: () -> Unit,
) {
    var offsetInput by remember { mutableStateOf("") }
    var searchInput by remember { mutableStateOf("") }
    var hexSearchMode by remember { mutableStateOf(true) }
    var editingByte by remember { mutableStateOf<Pair<Long, Byte>?>(null) }
    val bottomInsets = WindowInsets.ime.union(WindowInsets.navigationBars).union(WindowInsets.captionBar)

    val rowCount = remember(hex.bytes.size) {
        (hex.bytes.size + 15) / 16
    }
    val rowIndices = remember(rowCount) { (0 until rowCount).toList() }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF0E1116))
            .padding(top = topPadding)
            .windowInsetsPadding(bottomInsets),
    ) {
        // Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color(0xFF161B22))
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                contentDescription = null,
                tint = Color(0xFFE6EDF3),
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(onClick = onClose)
                    .padding(6.dp),
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = hex.title,
                    color = Color(0xFFE6EDF3),
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                val endOffset = (hex.pageOffset + hex.bytes.size).coerceAtMost(hex.totalSize)
                Text(
                    text = stringResource(
                        R.string.fm_hex_page_info,
                        String.format(Locale.ROOT, "0x%X", hex.pageOffset),
                        String.format(Locale.ROOT, "0x%X", endOffset),
                        FileSystemEngine.formatFileSize(hex.totalSize),
                    ),
                    color = Color(0xFF8B949E),
                    fontSize = 10.5.sp,
                    fontFamily = FontFamily.Monospace,
                )
            }
            if (hex.isLoading) {
                CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = theme.accentColor)
            }
        }

        // Jump + Search controls
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color(0xFF1C2128))
                .padding(horizontal = 10.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val offsetState = rememberControlledTextFieldState(offsetInput) { offsetInput = it }
            Box(
                modifier = Modifier
                    .weight(0.45f)
                    .clip(RoundedCornerShape(7.dp))
                    .background(Color(0xFF0E1116))
                    .border(0.5.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(7.dp))
                    .padding(horizontal = 8.dp, vertical = 5.dp),
            ) {
                BasicTextField(
                    state = offsetState,
                    lineLimits = TextFieldLineLimits.SingleLine,
                    textStyle = TextStyle(color = Color(0xFFE6EDF3), fontSize = 11.5.sp, fontFamily = FontFamily.Monospace),
                    cursorBrush = SolidColor(theme.accentColor),
                    modifier = Modifier.fillMaxWidth(),
                    decorator = { inner ->
                        if (offsetInput.isEmpty()) {
                            Text(stringResource(R.string.fm_hex_offset_hint), color = Color(0xFF6E7681), fontSize = 10.5.sp, maxLines = 1)
                        }
                        inner()
                    },
                )
            }
            HexPill(stringResource(R.string.fm_hex_jump), theme.accentColor) {
                val parsed = offsetInput.trim().removePrefix("0x").removePrefix("0X").toLongOrNull(16)
                if (parsed != null) onLoadPage(parsed)
            }

            val searchState = rememberControlledTextFieldState(searchInput) { searchInput = it }
            Box(
                modifier = Modifier
                    .weight(0.55f)
                    .clip(RoundedCornerShape(7.dp))
                    .background(Color(0xFF0E1116))
                    .border(0.5.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(7.dp))
                    .padding(horizontal = 8.dp, vertical = 5.dp),
            ) {
                BasicTextField(
                    state = searchState,
                    lineLimits = TextFieldLineLimits.SingleLine,
                    textStyle = TextStyle(color = Color(0xFFE6EDF3), fontSize = 11.5.sp, fontFamily = FontFamily.Monospace),
                    cursorBrush = SolidColor(theme.accentColor),
                    modifier = Modifier.fillMaxWidth(),
                    decorator = { inner ->
                        if (searchInput.isEmpty()) {
                            Text(stringResource(R.string.fm_hex_search_hint), color = Color(0xFF6E7681), fontSize = 10.5.sp, maxLines = 1)
                        }
                        inner()
                    },
                )
            }
            HexPill(if (hexSearchMode) "HEX" else "TXT", Color(0xFFD29922)) {
                hexSearchMode = !hexSearchMode
            }
            Icon(
                imageVector = Icons.Rounded.Search,
                contentDescription = null,
                tint = theme.accentColor,
                modifier = Modifier
                    .size(26.dp)
                    .clickable { if (searchInput.isNotBlank()) onSearch(searchInput, hexSearchMode) }
                    .padding(3.dp),
            )
        }

        Box(modifier = Modifier.fillMaxWidth().height(0.5.dp).background(Color.White.copy(alpha = 0.1f)))

        // Hex Grid
        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            items(items = rowIndices, key = { it }) { row ->
                val baseIdx = row * 16
                val absRowOffset = hex.pageOffset + baseIdx
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    Text(
                        text = String.format(Locale.ROOT, "%08X", absRowOffset),
                        color = Color(0xFF79C0FF),
                        fontSize = 10.5.sp,
                        fontFamily = FontFamily.Monospace,
                        modifier = Modifier.width(62.dp),
                    )
                    for (col in 0 until 16) {
                        val idx = baseIdx + col
                        if (idx < hex.bytes.size) {
                            val b = hex.bytes[idx]
                            val absOffset = hex.pageOffset + idx
                            val isHighlight = hex.highlightOffset == absOffset
                            Box(
                                modifier = Modifier
                                    .width(20.dp)
                                    .clip(RoundedCornerShape(3.dp))
                                    .background(if (isHighlight) theme.accentColor.copy(alpha = 0.45f) else Color.Transparent)
                                    .clickable(enabled = !hex.isArchiveReadOnly) {
                                        editingByte = absOffset to b
                                    },
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = String.format(Locale.ROOT, "%02X", b.toInt() and 0xFF),
                                    color = if (b == 0.toByte()) Color(0xFF484F58) else Color(0xFFE6EDF3),
                                    fontSize = 10.5.sp,
                                    fontFamily = FontFamily.Monospace,
                                )
                            }
                        } else {
                            Box(modifier = Modifier.width(20.dp))
                        }
                    }
                    val ascii = buildString(16) {
                        for (col in 0 until 16) {
                            val idx = baseIdx + col
                            if (idx < hex.bytes.size) {
                                val v = hex.bytes[idx].toInt() and 0xFF
                                append(if (v in 32..126) v.toChar() else '.')
                            }
                        }
                    }
                    Text(
                        text = ascii,
                        color = Color(0xFF3FB950),
                        fontSize = 10.5.sp,
                        fontFamily = FontFamily.Monospace,
                        modifier = Modifier.padding(start = 6.dp),
                    )
                }
            }
        }

        // Bottom paging controls
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color(0xFF161B22))
                .padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            HexPill(stringResource(R.string.fm_hex_prev_page), theme.accentColor) {
                onLoadPage((hex.pageOffset - hex.pageSize).coerceAtLeast(0L))
            }
            Text(
                text = if (hex.isArchiveReadOnly) "READ-ONLY" else "Tap any byte to patch",
                color = Color(0xFF8B949E),
                fontSize = 10.5.sp,
                fontFamily = FontFamily.Monospace,
            )
            HexPill(stringResource(R.string.fm_hex_next_page), theme.accentColor) {
                if (hex.pageOffset + hex.pageSize < hex.totalSize) {
                    onLoadPage(hex.pageOffset + hex.pageSize)
                }
            }
        }
    }

    editingByte?.let { (offset, curByte) ->
        var valueText by remember(offset) { mutableStateOf(String.format(Locale.ROOT, "%02X", curByte.toInt() and 0xFF)) }
        val inputState = rememberControlledTextFieldState(valueText) { valueText = it }
        FmAlertDialog(
            theme = theme,
            onDismissRequest = { editingByte = null },
            title = { Text(stringResource(R.string.fm_hex_edit_byte, String.format(Locale.ROOT, "0x%X", offset))) },
            text = {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(theme.cardHighColor)
                        .border(0.6.dp, theme.borderColor, RoundedCornerShape(8.dp))
                        .padding(10.dp),
                ) {
                    BasicTextField(
                        state = inputState,
                        lineLimits = TextFieldLineLimits.SingleLine,
                        textStyle = TextStyle(color = theme.onSurface, fontFamily = FontFamily.Monospace, fontSize = 16.sp),
                        cursorBrush = SolidColor(theme.accentColor),
                        modifier = Modifier.fillMaxWidth(),
                        decorator = { inner ->
                            if (valueText.isEmpty()) Text(stringResource(R.string.fm_hex_byte_hint), color = theme.onSurfaceVariant)
                            inner()
                        },
                    )
                }
            },
            confirmButton = {
                FmDialogTextButton(
                    label = stringResource(R.string.fm_editor_save),
                    color = theme.accentColor,
                ) {
                    onPatchByte(offset, valueText)
                    editingByte = null
                }
            },
            dismissButton = {
                FmDialogTextButton(
                    label = stringResource(R.string.cancel),
                    color = theme.accentColor,
                ) {
                    editingByte = null
                }
            },
        )
    }
}

@Composable
private fun HexPill(
    label: String,
    accent: Color,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(7.dp))
            .background(accent.copy(alpha = 0.2f))
            .clickable(onClick = onClick)
            .padding(horizontal = 9.dp, vertical = 5.dp),
    ) {
        Text(text = label, color = accent, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, fontFamily = FontFamily.Monospace)
    }
}
