package com.sukisu.nova.ui.screen.filemanager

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
import androidx.compose.foundation.layout.captionBar
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sukisu.nova.R
import com.sukisu.nova.ui.component.rememberControlledTextFieldState
import java.util.Locale

internal val EditorEncodings = listOf(
    "UTF-8",
    "UTF-16",
    "UTF-16LE",
    "UTF-16BE",
    "ISO-8859-1",
    "US-ASCII",
    "GBK",
    "GB18030",
    "Big5",
    "windows-1258",
)

@Composable
internal fun MtEditorPreferencesScreen(
    prefs: TextEditorPreferences,
    theme: FileManagerTheme,
    topPadding: Dp,
    onUpdatePrefs: ((TextEditorPreferences) -> TextEditorPreferences) -> Unit,
    onClose: () -> Unit,
) {
    var showFontDialog by remember { mutableStateOf(false) }
    var showFontSizeDialog by remember { mutableStateOf(false) }
    var showLineSpacingDialog by remember { mutableStateOf(false) }
    var showTabSizeDialog by remember { mutableStateOf(false) }
    var showFunctionBarDialog by remember { mutableStateOf(false) }
    var showPageSizeDialog by remember { mutableStateOf(false) }
    var showSmoothThresholdDialog by remember { mutableStateOf(false) }

    val bottomInsets = WindowInsets.navigationBars.only(WindowInsetsSides.Bottom)
    val accent = theme.accentColor

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF1E1E1E))
            .padding(top = maxOf(topPadding, WindowInsets.captionBar.asPaddingValues().calculateTopPadding()))
            .windowInsetsPadding(bottomInsets),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color(0xFF262626))
                .padding(horizontal = 8.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                contentDescription = stringResource(R.string.close),
                tint = Color(0xFFE6EDF3),
                modifier = Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(onClick = onClose)
                    .padding(6.dp),
            )
            Text(
                text = stringResource(R.string.fm_editor_prefs),
                color = Color(0xFFE6EDF3),
                fontSize = 18.sp,
                fontWeight = FontWeight.Medium,
            )
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(bottom = 24.dp),
        ) {
            PrefSectionHeader(stringResource(R.string.fm_editor_pref_cat_font), accent)
            PrefClickableRow(
                title = stringResource(R.string.fm_editor_pref_font),
                subtitle = stringResource(
                    if (prefs.fontChoice == EditorFontChoice.MONOSPACE) R.string.fm_editor_font_mono
                    else R.string.fm_editor_font_normal,
                ),
            ) { showFontDialog = true }
            PrefClickableRow(
                title = stringResource(R.string.fm_editor_pref_font_size),
                subtitle = "${String.format(Locale.ROOT, "%.1f", prefs.fontSizeSp)} sp",
            ) { showFontSizeDialog = true }
            PrefClickableRow(
                title = stringResource(R.string.fm_editor_pref_line_spacing),
                subtitle = "${String.format(Locale.ROOT, "%.2f", prefs.lineSpacingMultiplier)}×",
            ) { showLineSpacingDialog = true }
            PrefSwitchRow(
                title = stringResource(R.string.fm_editor_pref_wrap_word),
                subtitle = stringResource(R.string.fm_editor_pref_wrap_word_desc),
                checked = prefs.wrapWithoutSplittingWords,
                accent = accent,
            ) { v -> onUpdatePrefs { it.copy(wrapWithoutSplittingWords = v) } }

            PrefDivider()
            PrefSectionHeader(stringResource(R.string.fm_editor_pref_cat_display), accent)
            PrefSwitchRow(
                title = stringResource(R.string.fm_editor_pref_line_numbers),
                subtitle = stringResource(R.string.fm_editor_pref_line_numbers_desc),
                checked = prefs.showLineNumbers,
                accent = accent,
            ) { v -> onUpdatePrefs { it.copy(showLineNumbers = v) } }
            PrefSwitchRow(
                title = stringResource(R.string.fm_editor_pref_fixed_line_numbers),
                subtitle = stringResource(R.string.fm_editor_pref_fixed_line_numbers_desc),
                checked = prefs.fixedLineNumbers,
                enabled = prefs.showLineNumbers,
                accent = accent,
            ) { v -> onUpdatePrefs { it.copy(fixedLineNumbers = v) } }
            PrefSwitchRow(
                title = stringResource(R.string.fm_editor_pref_wrap_arrows),
                subtitle = stringResource(R.string.fm_editor_pref_wrap_arrows_desc),
                checked = prefs.showSoftWrapArrows,
                accent = accent,
            ) { v -> onUpdatePrefs { it.copy(showSoftWrapArrows = v) } }
            PrefSwitchRow(
                title = stringResource(R.string.fm_editor_pref_blank_symbol),
                subtitle = stringResource(R.string.fm_editor_pref_blank_symbol_desc),
                checked = prefs.showBlankSymbols,
                accent = accent,
            ) { v -> onUpdatePrefs { it.copy(showBlankSymbols = v) } }
            PrefSwitchRow(
                title = stringResource(R.string.fm_editor_pref_hide_single_space),
                subtitle = stringResource(R.string.fm_editor_pref_hide_single_space_desc),
                checked = prefs.hideSingleSpace,
                enabled = prefs.showBlankSymbols,
                accent = accent,
            ) { v -> onUpdatePrefs { it.copy(hideSingleSpace = v) } }
            PrefSwitchRow(
                title = stringResource(R.string.fm_editor_pref_ascii_ctrl),
                subtitle = stringResource(R.string.fm_editor_pref_ascii_ctrl_desc),
                checked = prefs.showAsciiControlChars,
                accent = accent,
            ) { v -> onUpdatePrefs { it.copy(showAsciiControlChars = v) } }
            PrefSwitchRow(
                title = stringResource(R.string.fm_editor_pref_unicode_ctrl),
                subtitle = stringResource(R.string.fm_editor_pref_unicode_ctrl_desc),
                checked = prefs.showUnicodeControlChars,
                accent = accent,
            ) { v -> onUpdatePrefs { it.copy(showUnicodeControlChars = v) } }

            PrefDivider()
            PrefSectionHeader(stringResource(R.string.fm_editor_pref_cat_indent), accent)
            PrefSwitchRow(
                title = stringResource(R.string.fm_editor_pref_auto_indent),
                subtitle = stringResource(R.string.fm_editor_pref_auto_indent_desc),
                checked = prefs.autoIndent,
                accent = accent,
            ) { v -> onUpdatePrefs { it.copy(autoIndent = v) } }
            PrefSwitchRow(
                title = stringResource(R.string.fm_editor_pref_use_tabs),
                subtitle = stringResource(R.string.fm_editor_pref_use_tabs_desc),
                checked = prefs.useTabsForIndent,
                accent = accent,
            ) { v -> onUpdatePrefs { it.copy(useTabsForIndent = v) } }
            PrefClickableRow(
                title = stringResource(R.string.fm_editor_pref_tab_size),
                subtitle = "${prefs.tabSize}",
            ) { showTabSizeDialog = true }
            PrefSwitchRow(
                title = stringResource(R.string.fm_editor_pref_indent_guides),
                subtitle = stringResource(R.string.fm_editor_pref_indent_guides_desc),
                checked = prefs.showIndentGuides,
                accent = accent,
            ) { v -> onUpdatePrefs { it.copy(showIndentGuides = v) } }

            PrefDivider()
            PrefSectionHeader(stringResource(R.string.fm_editor_pref_cat_syntax), accent)
            PrefSwitchRow(
                title = stringResource(R.string.fm_editor_pref_syntax_hl),
                checked = prefs.syntaxHighlight,
                accent = accent,
            ) { v -> onUpdatePrefs { it.copy(syntaxHighlight = v) } }
            PrefSwitchRow(
                title = stringResource(R.string.fm_editor_code_completion),
                checked = prefs.codeCompletion,
                accent = accent,
            ) { v -> onUpdatePrefs { it.copy(codeCompletion = v) } }
            PrefSwitchRow(
                title = stringResource(R.string.fm_editor_pref_completion_enter),
                subtitle = stringResource(R.string.fm_editor_pref_completion_enter_desc),
                checked = prefs.applyCompletionOnEnter,
                enabled = prefs.codeCompletion,
                accent = accent,
            ) { v -> onUpdatePrefs { it.copy(applyCompletionOnEnter = v) } }

            PrefDivider()
            PrefSectionHeader(stringResource(R.string.fm_editor_pref_cat_tools), accent)
            PrefSwitchRow(
                title = stringResource(R.string.fm_editor_pref_function_bar),
                checked = prefs.showFunctionBar,
                accent = accent,
            ) { v -> onUpdatePrefs { it.copy(showFunctionBar = v) } }
            PrefClickableRow(
                title = stringResource(R.string.fm_editor_pref_edit_function_bar),
                subtitle = prefs.functionBarSymbols.take(48),
            ) { showFunctionBarDialog = true }
            PrefSwitchRow(
                title = stringResource(R.string.fm_editor_pref_pinch_zoom),
                checked = prefs.pinchToZoom,
                accent = accent,
            ) { v -> onUpdatePrefs { it.copy(pinchToZoom = v) } }

            PrefDivider()
            PrefSectionHeader(stringResource(R.string.fm_editor_pref_cat_large_file), accent)
            PrefClickableRow(
                title = stringResource(R.string.fm_editor_pref_page_size),
                subtitle = "${formatCountComma(prefs.autoPageSizeChars)} · ${stringResource(R.string.fm_editor_pref_page_size_desc)}",
            ) { showPageSizeDialog = true }
            PrefClickableRow(
                title = stringResource(R.string.fm_editor_pref_smooth_threshold),
                subtitle = "${formatCountComma(prefs.smoothModeThresholdChars)} · ${stringResource(R.string.fm_editor_pref_smooth_threshold_desc)}",
            ) { showSmoothThresholdDialog = true }

            PrefDivider()
            PrefSectionHeader(stringResource(R.string.fm_editor_pref_cat_editing), accent)
            PrefSwitchRow(
                title = stringResource(R.string.fm_editor_pref_check_modified),
                subtitle = stringResource(R.string.fm_editor_pref_check_modified_desc),
                checked = prefs.checkFileModified,
                accent = accent,
            ) { v -> onUpdatePrefs { it.copy(checkFileModified = v) } }
            PrefSwitchRow(
                title = stringResource(R.string.fm_editor_pref_double_exit),
                subtitle = stringResource(R.string.fm_editor_pref_double_exit_desc),
                checked = prefs.doubleConfirmExit,
                accent = accent,
            ) { v -> onUpdatePrefs { it.copy(doubleConfirmExit = v) } }
        }
    }

    if (showFontDialog) {
        var selected by remember { mutableStateOf(prefs.fontChoice) }
        FmAlertDialog(
            theme = theme,
            onDismissRequest = { showFontDialog = false },
            title = { Text(stringResource(R.string.fm_editor_pref_font)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    listOf(
                        EditorFontChoice.NORMAL to R.string.fm_editor_font_normal,
                        EditorFontChoice.MONOSPACE to R.string.fm_editor_font_mono,
                    ).forEach { (choice, res) ->
                        RadioChoiceRow(stringResource(res), selected == choice, accent) { selected = choice }
                    }
                }
            },
            confirmButton = {
                FmDialogTextButton(stringResource(android.R.string.ok), accent) {
                    onUpdatePrefs { it.copy(fontChoice = selected) }
                    showFontDialog = false
                }
            },
            dismissButton = {
                FmDialogTextButton(stringResource(R.string.cancel), theme.onSurfaceVariant) { showFontDialog = false }
            },
        )
    }

    if (showFontSizeDialog) {
        var size by remember { mutableFloatStateOf(prefs.fontSizeSp) }
        FmAlertDialog(
            theme = theme,
            onDismissRequest = { showFontSizeDialog = false },
            title = { Text(stringResource(R.string.fm_editor_pref_font_size)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("${String.format(Locale.ROOT, "%.1f", size)} sp", color = accent, fontWeight = FontWeight.SemiBold)
                    Slider(
                        value = size,
                        onValueChange = { size = (it * 2f).toInt() / 2f },
                        valueRange = 8f..28f,
                        colors = SliderDefaults.colors(thumbColor = accent, activeTrackColor = accent),
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(Color(0xFF232323), RoundedCornerShape(6.dp))
                            .padding(10.dp),
                    ) {
                        Text(
                            text = "if (ready) return true;",
                            color = Color(0xFFD0D5DC),
                            fontSize = size.sp,
                            fontFamily = if (prefs.fontChoice == EditorFontChoice.MONOSPACE) FontFamily.Monospace else FontFamily.Default,
                        )
                    }
                }
            },
            confirmButton = {
                FmDialogTextButton(stringResource(android.R.string.ok), accent) {
                    onUpdatePrefs { it.copy(fontSizeSp = size.coerceIn(6f, 32f)) }
                    showFontSizeDialog = false
                }
            },
            dismissButton = {
                FmDialogTextButton(stringResource(R.string.cancel), theme.onSurfaceVariant) { showFontSizeDialog = false }
            },
        )
    }

    if (showLineSpacingDialog) {
        var multiplier by remember { mutableFloatStateOf(prefs.lineSpacingMultiplier) }
        FmAlertDialog(
            theme = theme,
            onDismissRequest = { showLineSpacingDialog = false },
            title = { Text(stringResource(R.string.fm_editor_pref_line_spacing)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = String.format(Locale.ROOT, "%.2f", multiplier),
                        color = accent,
                        fontSize = 15.sp,
                        fontFamily = FontFamily.Monospace,
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(Color(0xFF232323), RoundedCornerShape(6.dp))
                            .padding(10.dp),
                    ) {
                        Text(
                            text = "Text preview\nAgi Éé 0123456789\nif (ready) return true;",
                            color = Color(0xFFE6EDF3),
                            fontSize = 13.5.sp,
                            lineHeight = (13.5f * multiplier).sp,
                            fontFamily = if (prefs.fontChoice == EditorFontChoice.MONOSPACE) FontFamily.Monospace else FontFamily.Default,
                        )
                    }
                    Slider(
                        value = multiplier,
                        onValueChange = { multiplier = it },
                        valueRange = 1.0f..2.0f,
                        colors = SliderDefaults.colors(thumbColor = accent, activeTrackColor = accent),
                    )
                }
            },
            dismissButton = {
                FmDialogTextButton(stringResource(R.string.fm_editor_reset), theme.onSurfaceVariant) {
                    multiplier = 1.25f
                }
            },
            confirmButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    FmDialogTextButton(stringResource(R.string.cancel), theme.onSurfaceVariant) { showLineSpacingDialog = false }
                    FmDialogTextButton(stringResource(android.R.string.ok), accent) {
                        onUpdatePrefs { it.copy(lineSpacingMultiplier = multiplier.coerceIn(1.0f, 2.0f)) }
                        showLineSpacingDialog = false
                    }
                }
            },
        )
    }

    if (showTabSizeDialog) {
        FmAlertDialog(
            theme = theme,
            onDismissRequest = { showTabSizeDialog = false },
            title = { Text(stringResource(R.string.fm_editor_pref_tab_size)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    listOf(2, 4, 8).forEach { sz ->
                        RadioChoiceRow("$sz spaces", prefs.tabSize == sz, accent) {
                            onUpdatePrefs { it.copy(tabSize = sz) }
                            showTabSizeDialog = false
                        }
                    }
                }
            },
            confirmButton = {
                FmDialogTextButton(stringResource(R.string.close), accent) { showTabSizeDialog = false }
            },
        )
    }

    if (showFunctionBarDialog) {
        var value by remember { mutableStateOf(prefs.functionBarSymbols) }
        val state = rememberControlledTextFieldState(value) { value = it }
        FmAlertDialog(
            theme = theme,
            onDismissRequest = { showFunctionBarDialog = false },
            title = { Text(stringResource(R.string.fm_editor_pref_edit_function_bar)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = stringResource(R.string.fm_editor_pref_edit_function_bar_hint),
                        color = theme.onSurfaceVariant,
                        fontSize = 12.sp,
                    )
                    EditorDialogTextBox(state, theme, singleLine = false)
                }
            },
            dismissButton = {
                FmDialogTextButton(stringResource(R.string.fm_editor_reset), theme.onSurfaceVariant) {
                    value = TextEditorPreferences.DEFAULT_FUNCTION_BAR_SYMBOLS
                }
            },
            confirmButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    FmDialogTextButton(stringResource(R.string.cancel), theme.onSurfaceVariant) { showFunctionBarDialog = false }
                    FmDialogTextButton(stringResource(android.R.string.ok), accent) {
                        val cleaned = value.trim().ifEmpty { TextEditorPreferences.DEFAULT_FUNCTION_BAR_SYMBOLS }
                        onUpdatePrefs { it.copy(functionBarSymbols = cleaned) }
                        showFunctionBarDialog = false
                    }
                }
            },
        )
    }

    if (showPageSizeDialog) {
        NumericPresetDialog(
            title = stringResource(R.string.fm_editor_pref_page_size),
            description = stringResource(R.string.fm_editor_pref_page_size_desc),
            current = prefs.autoPageSizeChars,
            minVal = 20_000,
            maxVal = 10_000_000,
            presets = listOf(50_000 to "50K", 100_000 to "100K", 200_000 to "200K", 500_000 to "500K", 1_000_000 to "1M"),
            theme = theme,
            onDismiss = { showPageSizeDialog = false },
            onConfirm = { v ->
                onUpdatePrefs { it.copy(autoPageSizeChars = v.coerceIn(20_000, 10_000_000)) }
                showPageSizeDialog = false
            },
        )
    }

    if (showSmoothThresholdDialog) {
        NumericPresetDialog(
            title = stringResource(R.string.fm_editor_pref_smooth_threshold),
            description = stringResource(R.string.fm_editor_pref_smooth_threshold_desc),
            current = prefs.smoothModeThresholdChars,
            minVal = 10_000,
            maxVal = 2_000_000,
            presets = listOf(20_000 to "20K", 40_000 to "40K", 100_000 to "100K", 200_000 to "200K"),
            theme = theme,
            onDismiss = { showSmoothThresholdDialog = false },
            onConfirm = { v ->
                onUpdatePrefs { it.copy(smoothModeThresholdChars = v.coerceIn(10_000, 2_000_000)) }
                showSmoothThresholdDialog = false
            },
        )
    }
}

@Composable
private fun NumericPresetDialog(
    title: String,
    description: String,
    current: Int,
    minVal: Int,
    maxVal: Int,
    presets: List<Pair<Int, String>>,
    theme: FileManagerTheme,
    onDismiss: () -> Unit,
    onConfirm: (Int) -> Unit,
) {
    var input by remember { mutableStateOf(current.toString()) }
    FmAlertDialog(
        theme = theme,
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(description, color = theme.onSurfaceVariant, fontSize = 12.sp)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(theme.cardHighColor)
                        .border(0.6.dp, theme.borderColor, RoundedCornerShape(8.dp))
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                ) {
                    BasicTextField(
                        value = input,
                        onValueChange = { s -> input = s.filter { it.isDigit() } },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        textStyle = TextStyle(color = theme.onSurface, fontFamily = FontFamily.Monospace, fontSize = 14.sp),
                        cursorBrush = SolidColor(theme.accentColor),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    presets.forEach { (value, label) ->
                        val active = input.toIntOrNull() == value
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(if (active) theme.accentColor.copy(alpha = 0.25f) else theme.cardHighColor)
                                .border(0.5.dp, if (active) theme.accentColor else theme.borderColor, RoundedCornerShape(6.dp))
                                .clickable { input = value.toString() }
                                .padding(horizontal = 8.dp, vertical = 5.dp),
                        ) {
                            Text(label, color = if (active) theme.accentColor else theme.onSurface, fontSize = 11.5.sp)
                        }
                    }
                }
            }
        },
        confirmButton = {
            FmDialogTextButton(stringResource(android.R.string.ok), theme.accentColor) {
                val parsed = input.toIntOrNull() ?: current
                onConfirm(parsed.coerceIn(minVal, maxVal))
            }
        },
        dismissButton = {
            FmDialogTextButton(stringResource(R.string.cancel), theme.onSurfaceVariant, onClick = onDismiss)
        },
    )
}

@Composable
internal fun EditorDialogTextBox(
    state: androidx.compose.foundation.text.input.TextFieldState,
    theme: FileManagerTheme,
    singleLine: Boolean = true,
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(theme.cardHighColor)
            .border(0.6.dp, theme.borderColor, RoundedCornerShape(8.dp))
            .padding(horizontal = 10.dp, vertical = 8.dp),
    ) {
        BasicTextField(
            state = state,
            lineLimits = if (singleLine) TextFieldLineLimits.SingleLine else TextFieldLineLimits.MultiLine(minHeightInLines = 2, maxHeightInLines = 5),
            textStyle = TextStyle(color = theme.onSurface, fontFamily = FontFamily.Monospace, fontSize = 13.5.sp),
            cursorBrush = SolidColor(theme.accentColor),
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
internal fun RadioChoiceRow(
    label: String,
    selected: Boolean,
    accent: Color,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(6.dp))
            .background(if (selected) accent.copy(alpha = 0.14f) else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            color = if (selected) accent else Color(0xFFE6EDF3),
            fontSize = 14.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            modifier = Modifier.weight(1f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (selected) {
            Icon(Icons.Rounded.Check, contentDescription = null, tint = accent, modifier = Modifier.size(18.dp))
        }
    }
}

@Composable
private fun PrefSectionHeader(title: String, accent: Color) {
    Text(
        text = title,
        color = accent,
        fontSize = 13.sp,
        fontWeight = FontWeight.Medium,
        modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 6.dp),
    )
}

@Composable
private fun PrefDivider() {
    HorizontalDivider(thickness = 0.5.dp, color = Color.White.copy(alpha = 0.08f), modifier = Modifier.padding(top = 6.dp))
}

@Composable
private fun PrefClickableRow(
    title: String,
    subtitle: String,
    onClick: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(title, color = Color(0xFFE6EDF3), fontSize = 15.sp)
        Text(subtitle, color = Color(0xFF9EA4AE), fontSize = 12.5.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun PrefSwitchRow(
    title: String,
    subtitle: String? = null,
    checked: Boolean,
    enabled: Boolean = true,
    accent: Color,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .alpha(if (enabled) 1f else 0.45f)
            .clickable(enabled = enabled) { onCheckedChange(!checked) }
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, color = Color(0xFFE6EDF3), fontSize = 15.sp)
            if (!subtitle.isNullOrEmpty()) {
                Text(subtitle, color = Color(0xFF9EA4AE), fontSize = 12.sp, lineHeight = 16.sp)
            }
        }
        Spacer(Modifier.width(12.dp))
        Switch(
            checked = checked,
            onCheckedChange = if (enabled) onCheckedChange else null,
            enabled = enabled,
            colors = SwitchDefaults.colors(
                checkedThumbColor = accent,
                checkedTrackColor = accent.copy(alpha = 0.4f),
                uncheckedThumbColor = Color(0xFFBDBDBD),
                uncheckedTrackColor = Color(0xFF424242),
            ),
        )
    }
}

private fun formatCountComma(value: Int): String = String.format(Locale.US, "%,d", value)
