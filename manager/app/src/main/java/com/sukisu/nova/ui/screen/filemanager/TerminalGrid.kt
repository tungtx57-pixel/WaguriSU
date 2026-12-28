package com.sukisu.nova.ui.screen.filemanager

import kotlin.math.ceil
import kotlin.math.max

/** Screen and PTY share one measurement, including the font descent above the first row. */
internal class TerminalGrid(val cell: Float, spacing: Float, ascent: Float, val margin: Float) {
    val step = ceil(spacing).toInt().coerceAtLeast(1)
    val inset = max(0, step + ceil(ascent).toInt())

    fun columns(width: Int) = ((width - 2 * margin) / cell).toInt().coerceIn(20, 240)
    fun rows(height: Int) = ((height - inset) / step).coerceIn(8, 120)

    fun offset(text: String, column: Int): Int {
        var index = 0
        var x = 0
        while (index < text.length) {
            val cp = text.codePointAt(index)
            x += terminalCellWidth(cp)
            if (x > column) break
            index += Character.charCount(cp)
        }
        return index
    }

    fun x(text: String, end: Int): Float {
        var columns = 0
        var i = 0
        while (i < end) {
            val cp = text.codePointAt(i)
            columns += terminalCellWidth(cp)
            i += Character.charCount(cp)
        }
        return margin + columns * cell
    }
}
