package com.sukisu.nova.ui.screen.filemanager

// Keep the original preference for the left pane on upgrade.
internal val PaneSide.homeKey: String
    get() = if (this == PaneSide.LEFT) "home_dir" else "home_dir_right"

internal fun PaneSide.defaultHome(root: Boolean): String = when {
    this == PaneSide.LEFT -> "/sdcard"
    root -> "/data/adb"
    else -> "/sdcard/Download"
}

internal fun PaneState.menuEntries(pressed: FileEntry): List<FileEntry> =
    if (pressed.path in selectedPaths) entries.filter { it.path in selectedPaths }
    else listOf(pressed)

internal fun permissionText(mode: Int): String = buildString {
    for (row in 0..2) {
        val bits = mode shr (6 - row * 3)
        val special = mode and (0x800 shr row) != 0
        append(if (bits and 4 != 0) 'r' else '-')
        append(if (bits and 2 != 0) 'w' else '-')
        val exec = if (special) (if (row == 2) 't' else 's') else 'x'
        append(if (bits and 1 != 0) exec else if (special) exec.uppercaseChar() else '-')
    }
}

internal fun parseMode(input: String): Int? =
    input.takeIf { it.length in 3..4 && it.all { digit -> digit in '0'..'7' } }?.toInt(8)
