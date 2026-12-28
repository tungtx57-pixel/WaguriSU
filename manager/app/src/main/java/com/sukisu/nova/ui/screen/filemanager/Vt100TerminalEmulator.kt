package com.sukisu.nova.ui.screen.filemanager

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import java.nio.ByteBuffer
import java.nio.CharBuffer
import java.nio.charset.CodingErrorAction
import java.util.ArrayDeque
import kotlin.math.max
import kotlin.math.min

internal data class TerminalScreenSnapshot(
    val rows: List<AnnotatedString>,
    val version: Long,
    val cols: Int,
    val rowsCount: Int,
    val cursorRow: Int,
    val cursorCol: Int,
    val scrollbackCount: Int,
)

/**
 * Thread-safe VT100 / xterm-256color screen buffer emulator backing WaguriSU's
 * MT-style terminal emulator and script runner.
 */
internal class Vt100TerminalEmulator(
    initialCols: Int = 56,
    initialRows: Int = 32,
    private val maxScrollback: Int = 2000,
    private val reply: (String) -> Unit = {},
) {
    private companion object {
        const val ATTR_BOLD = 1
        const val ATTR_DIM = 2
        const val ATTR_ITALIC = 4
        const val ATTR_UNDERLINE = 8
        const val ATTR_REVERSE = 16
        const val ATTR_STRIKE = 32

        const val COLOR_DEFAULT = 0
        const val COLOR_EXPLICIT_FLAG = 0x01000000
        const val WIDE_CONTINUATION = -1

        const val MAX_OSC_LEN = 512
        const val MAX_CSI_LEN = 128

        // Vivid MT-style 16-color ANSI palette tailored for pure #000000 background.
        val ANSI_16 = intArrayOf(
            0x2E3436, // 0 black
            0xFF5555, // 1 red
            0x9BE693, // 2 green
            0xF1FA8C, // 3 yellow
            0x5EA8FF, // 4 blue
            0xFF79C6, // 5 magenta
            0x2CE6FF, // 6 cyan
            0xDCE3EA, // 7 white
            0x6E7681, // 8 bright black
            0xFF6E6E, // 9 bright red
            0xA6F29B, // 10 bright green
            0xFFFF6E, // 11 bright yellow
            0x79C0FF, // 12 bright blue
            0xFF92DF, // 13 bright magenta
            0x5CF2FF, // 14 bright cyan
            0xFFFFFF, // 15 bright white
        )

        val XTERM_6_LEVELS = intArrayOf(0, 95, 135, 175, 215, 255)
    }

    private enum class ParseState {
        GROUND,
        ESCAPE,
        CSI,
        OSC,
        OSC_ESC,
        CHARSET,
    }

    private class TerminalRow(var cols: Int) {
        var cps = IntArray(cols) { ' '.code }
        var fg = IntArray(cols) { COLOR_DEFAULT }
        var bg = IntArray(cols) { COLOR_DEFAULT }
        var attrs = ByteArray(cols)

        fun clearRange(from: Int, toExclusive: Int, fillFg: Int = COLOR_DEFAULT, fillBg: Int = COLOR_DEFAULT) {
            val start = from.coerceIn(0, cols)
            val end = toExclusive.coerceIn(0, cols)
            for (i in start until end) {
                cps[i] = ' '.code
                fg[i] = fillFg
                bg[i] = fillBg
                attrs[i] = 0
            }
        }

        fun resize(newCols: Int) {
            if (newCols == cols) return
            val nCps = IntArray(newCols) { ' '.code }
            val nFg = IntArray(newCols) { COLOR_DEFAULT }
            val nBg = IntArray(newCols) { COLOR_DEFAULT }
            val nAttrs = ByteArray(newCols)
            val copy = min(cols, newCols)
            System.arraycopy(cps, 0, nCps, 0, copy)
            System.arraycopy(fg, 0, nFg, 0, copy)
            System.arraycopy(bg, 0, nBg, 0, copy)
            System.arraycopy(attrs, 0, nAttrs, 0, copy)
            cps = nCps
            fg = nFg
            bg = nBg
            attrs = nAttrs
            cols = newCols
        }

        fun hasContent(): Boolean {
            for (i in 0 until cols) {
                val c = cps[i]
                if (c != ' '.code && c != 0 && c != WIDE_CONTINUATION) return true
                if (bg[i] != COLOR_DEFAULT) return true
            }
            return false
        }

        fun lastNonBlankCol(): Int {
            for (i in cols - 1 downTo 0) {
                val c = cps[i]
                if (c != ' '.code && c != 0 && c != WIDE_CONTINUATION) return i
                if (bg[i] != COLOR_DEFAULT) return i
            }
            return -1
        }
    }

    private data class SavedCursor(
        val row: Int,
        val col: Int,
        val fg: Int,
        val bg: Int,
        val attrs: Int,
    )

    private val lock = Any()
    private var cols = initialCols.coerceIn(20, 240)
    private var rows = initialRows.coerceIn(8, 120)

    private var mainScreen = Array(rows) { TerminalRow(cols) }
    private var altScreen = Array(rows) { TerminalRow(cols) }
    private var activeScreen = mainScreen
    private var usingAltScreen = false
    private val scrollback = ArrayDeque<TerminalRow>()

    private var cursorRow = 0
    private var cursorCol = 0
    private var applicationCursor = false
    private var bracketedPaste = false

    fun cursorKey(key: Char, modifier: Int = 1): String = synchronized(lock) {
        when {
            modifier > 1 -> "\u001b[1;$modifier$key"
            applicationCursor -> "\u001bO$key"
            else -> "\u001b[$key"
        }
    }

    fun paste(text: String): String {
        val clean = text.filterNot { it == '\u001b' || it in '\u0080'..'\u009f' }
            .replace("\r\n", "\r").replace('\n', '\r')
        return if (clean.isNotEmpty() && synchronized(lock) { bracketedPaste }) {
            "\u001b[200~$clean\u001b[201~"
        } else clean
    }

    private var cursorVisible = true
    private var wrapPending = false
    private var autoWrap = true
    private var scrollTop = 0
    private var scrollBottom = rows - 1

    private var curFg = COLOR_DEFAULT
    private var curBg = COLOR_DEFAULT
    private var curAttrs = 0

    private var savedMainCursor = SavedCursor(0, 0, COLOR_DEFAULT, COLOR_DEFAULT, 0)
    private var savedAltCursor = SavedCursor(0, 0, COLOR_DEFAULT, COLOR_DEFAULT, 0)

    private var parseState = ParseState.GROUND
    private val csiBuffer = StringBuilder(32)
    private val oscBuffer = StringBuilder(64)

    private val utf8Decoder = Charsets.UTF_8.newDecoder()
        .onMalformedInput(CodingErrorAction.REPLACE)
        .onUnmappableCharacter(CodingErrorAction.REPLACE)
    private val pendingBytes = ByteArray(16)
    private var pendingByteLen = 0
    private var pendingHighSurrogate = '\u0000'

    private var version = 0L

    fun getCols(): Int = synchronized(lock) { cols }
    fun getRows(): Int = synchronized(lock) { rows }

    fun reset() = synchronized(lock) {
        mainScreen = Array(rows) { TerminalRow(cols) }
        altScreen = Array(rows) { TerminalRow(cols) }
        activeScreen = mainScreen
        usingAltScreen = false
        scrollback.clear()
        cursorRow = 0
        cursorCol = 0
        cursorVisible = true
        applicationCursor = false
        bracketedPaste = false
        wrapPending = false
        autoWrap = true
        scrollTop = 0
        scrollBottom = rows - 1
        curFg = COLOR_DEFAULT
        curBg = COLOR_DEFAULT
        curAttrs = 0
        savedMainCursor = SavedCursor(0, 0, COLOR_DEFAULT, COLOR_DEFAULT, 0)
        savedAltCursor = SavedCursor(0, 0, COLOR_DEFAULT, COLOR_DEFAULT, 0)
        parseState = ParseState.GROUND
        csiBuffer.clear()
        oscBuffer.clear()
        pendingByteLen = 0
        pendingHighSurrogate = '\u0000'
        utf8Decoder.reset()
        version++
    }

    fun resize(newCols: Int, newRows: Int): Boolean = synchronized(lock) {
        val clampedCols = newCols.coerceIn(20, 240)
        val clampedRows = newRows.coerceIn(8, 120)
        if (clampedCols == cols && clampedRows == rows) return false

        mainScreen.forEach { it.resize(clampedCols) }
        altScreen.forEach { it.resize(clampedCols) }
        scrollback.forEach { it.resize(clampedCols) }

        if (clampedRows != rows) {
            mainScreen = resizeRowArray(mainScreen, clampedRows, clampedCols, saveOverflow = true)
            altScreen = resizeRowArray(altScreen, clampedRows, clampedCols, saveOverflow = false)
            activeScreen = if (usingAltScreen) altScreen else mainScreen
        }

        cols = clampedCols
        rows = clampedRows
        scrollTop = 0
        scrollBottom = rows - 1
        cursorRow = cursorRow.coerceIn(0, rows - 1)
        cursorCol = cursorCol.coerceIn(0, cols - 1)
        wrapPending = false
        version++
        return true
    }

    private fun resizeRowArray(
        oldRows: Array<TerminalRow>,
        newRows: Int,
        newCols: Int,
        saveOverflow: Boolean,
    ): Array<TerminalRow> {
        if (newRows == oldRows.size) return oldRows
        val result = Array(newRows) { TerminalRow(newCols) }
        if (newRows > oldRows.size) {
            var dest = 0
            if (saveOverflow) {
                val restoreCount = min(newRows - oldRows.size, scrollback.size)
                val restored = Array(restoreCount) { TerminalRow(newCols) }
                for (i in restoreCount - 1 downTo 0) {
                    restored[i] = scrollback.removeLast()
                }
                for (i in 0 until restoreCount) {
                    result[dest++] = restored[i]
                }
                if (!usingAltScreen) {
                    cursorRow = (cursorRow + restoreCount).coerceIn(0, newRows - 1)
                }
                savedMainCursor = savedMainCursor.copy(
                    row = (savedMainCursor.row + restoreCount).coerceIn(0, newRows - 1),
                )
            }
            for (r in oldRows) {
                if (dest < newRows) result[dest++] = r
            }
        } else {
            if (saveOverflow) {
                var lastContent = -1
                for (i in oldRows.lastIndex downTo 0) {
                    if (oldRows[i].hasContent()) {
                        lastContent = i
                        break
                    }
                }
                val anchorRow = if (!usingAltScreen) max(cursorRow, lastContent) else lastContent
                val drop = (anchorRow - (newRows - 1)).coerceIn(0, oldRows.size - newRows)
                for (i in 0 until drop) {
                    pushScrollback(oldRows[i])
                }
                for (i in 0 until newRows) {
                    result[i] = oldRows[i + drop]
                }
                if (!usingAltScreen) {
                    cursorRow = (cursorRow - drop).coerceIn(0, newRows - 1)
                }
                savedMainCursor = savedMainCursor.copy(
                    row = (savedMainCursor.row - drop).coerceIn(0, newRows - 1),
                )
            } else {
                for (i in 0 until newRows) {
                    result[i] = oldRows[i]
                }
            }
        }
        return result
    }

    fun processBytes(data: ByteArray, length: Int = data.size, convertLfToCrlf: Boolean = false) {
        if (length <= 0) return
        synchronized(lock) {
            val totalLen = pendingByteLen + length
            val combined = if (pendingByteLen == 0) {
                data
            } else {
                ByteArray(totalLen).also {
                    System.arraycopy(pendingBytes, 0, it, 0, pendingByteLen)
                    System.arraycopy(data, 0, it, pendingByteLen, length)
                }
            }
            val inBuf = ByteBuffer.wrap(combined, 0, totalLen)
            val outBuf = CharBuffer.allocate(totalLen + 8)
            utf8Decoder.decode(inBuf, outBuf, false)
            pendingByteLen = inBuf.remaining().coerceAtMost(pendingBytes.size)
            if (pendingByteLen > 0) {
                inBuf.get(pendingBytes, 0, pendingByteLen)
            }
            outBuf.flip()
            while (outBuf.hasRemaining()) {
                val ch = outBuf.get()
                if (pendingHighSurrogate != '\u0000') {
                    if (Character.isLowSurrogate(ch)) {
                        val cp = Character.toCodePoint(pendingHighSurrogate, ch)
                        pendingHighSurrogate = '\u0000'
                        processCodePoint(cp, convertLfToCrlf)
                        continue
                    } else {
                        processCodePoint(pendingHighSurrogate.code, convertLfToCrlf)
                        pendingHighSurrogate = '\u0000'
                    }
                }
                if (Character.isHighSurrogate(ch)) {
                    pendingHighSurrogate = ch
                } else {
                    processCodePoint(ch.code, convertLfToCrlf)
                }
            }
            version++
        }
    }

    fun appendText(text: String, convertLfToCrlf: Boolean = true) {
        if (text.isEmpty()) return
        val bytes = text.toByteArray(Charsets.UTF_8)
        processBytes(bytes, bytes.size, convertLfToCrlf)
    }

    // The command may leave a hidden cursor, a partial escape or a non-default scroll region.
    fun finishProcess(message: String) = synchronized(lock) {
        parseState = ParseState.GROUND
        pendingByteLen = 0
        pendingHighSurrogate = '\u0000'
        cursorVisible = true
        applicationCursor = false
        bracketedPaste = false
        autoWrap = true
        scrollTop = 0
        scrollBottom = rows - 1
        curFg = COLOR_DEFAULT
        curBg = COLOR_DEFAULT
        curAttrs = 0
        val separator = if (cursorCol == 0 && !activeScreen[cursorRow].hasContent()) "\r\n" else "\r\n\r\n"
        appendText(separator + message, convertLfToCrlf = false)
    }

    private fun processCodePoint(cp: Int, convertLfToCrlf: Boolean) {
        when (parseState) {
            ParseState.GROUND -> handleGround(cp, convertLfToCrlf)
            ParseState.ESCAPE -> handleEscape(cp)
            ParseState.CSI -> handleCsi(cp)
            ParseState.OSC -> handleOsc(cp)
            ParseState.OSC_ESC -> {
                if (cp == '\\'.code) {
                    parseState = ParseState.GROUND
                } else {
                    parseState = ParseState.OSC
                }
            }
            ParseState.CHARSET -> parseState = ParseState.GROUND
        }
    }

    private fun handleGround(cp: Int, convertLfToCrlf: Boolean) {
        when (cp) {
            0x00, 0x07, 0x0E, 0x0F -> Unit
            0x08 -> { // BS
                wrapPending = false
                if (cursorCol > 0) cursorCol--
            }
            0x09 -> { // TAB
                wrapPending = false
                cursorCol = min(cols - 1, ((cursorCol / 8) + 1) * 8)
            }
            0x0A, 0x0B, 0x0C -> { // LF / VT / FF
                if (convertLfToCrlf) cursorCol = 0
                lineFeed()
            }
            0x0D -> { // CR
                cursorCol = 0
                wrapPending = false
            }
            0x1B -> { // ESC
                parseState = ParseState.ESCAPE
            }
            else -> {
                if (cp >= 0x20 && cp != 0x7F) {
                    putCodePoint(cp)
                }
            }
        }
    }

    private fun handleEscape(cp: Int) {
        when (cp) {
            '['.code -> {
                csiBuffer.clear()
                parseState = ParseState.CSI
            }
            ']'.code -> {
                oscBuffer.clear()
                parseState = ParseState.OSC
            }
            '('.code, ')'.code, '*'.code, '+'.code -> {
                parseState = ParseState.CHARSET
            }
            '7'.code -> {
                saveCursor()
                parseState = ParseState.GROUND
            }
            '8'.code -> {
                restoreCursor()
                parseState = ParseState.GROUND
            }
            'D'.code -> {
                lineFeed()
                parseState = ParseState.GROUND
            }
            'E'.code -> {
                cursorCol = 0
                lineFeed()
                parseState = ParseState.GROUND
            }
            'M'.code -> {
                reverseIndex()
                parseState = ParseState.GROUND
            }
            'c'.code -> {
                reset()
                parseState = ParseState.GROUND
            }
            else -> parseState = ParseState.GROUND
        }
    }

    private fun handleOsc(cp: Int) {
        when {
            cp == 0x07 -> parseState = ParseState.GROUND
            cp == 0x1B -> parseState = ParseState.OSC_ESC
            oscBuffer.length < MAX_OSC_LEN -> oscBuffer.appendCodePoint(cp)
            else -> parseState = ParseState.GROUND
        }
    }

    private fun handleCsi(cp: Int) {
        when {
            cp in 0x20..0x3F -> {
                if (csiBuffer.length < MAX_CSI_LEN) {
                    csiBuffer.append(cp.toChar())
                }
            }
            cp in 0x40..0x7E -> {
                dispatchCsi(csiBuffer.toString(), cp.toChar())
                parseState = ParseState.GROUND
            }
            cp == 0x1B -> {
                parseState = ParseState.ESCAPE
            }
            else -> {
                parseState = ParseState.GROUND
            }
        }
    }

    private fun dispatchCsi(rawParams: String, finalChar: Char) {
        // Replies are input to the foreground program, never printable output.
        if (finalChar == 'n') {
            when (rawParams) {
                "5" -> reply("\u001b[0n")
                "6", "?6" -> {
                    val prefix = if (rawParams.startsWith("?")) "?" else ""
                    reply("\u001b[$prefix${cursorRow + 1};${cursorCol + 1}R")
                }
            }
            return
        }
        if (finalChar == 'c') {
            when (rawParams) {
                "", "0" -> reply("\u001b[?1;2c")
                ">", ">0" -> reply("\u001b[>41;320;0c")
            }
            return
        }
        if (finalChar == 't' && rawParams == "18") {
            reply("\u001b[8;${rows};${cols}t")
            return
        }
        if (rawParams.startsWith("?")) {
            val codes = parseParams(rawParams.substring(1))
            if (finalChar == 'h' || finalChar == 'l') {
                val enable = finalChar == 'h'
                for (code in codes) {
                    when (code) {
                        1 -> applicationCursor = enable
                        2004 -> bracketedPaste = enable
                        25 -> cursorVisible = enable
                        7 -> autoWrap = enable
                        47, 1047, 1049 -> switchAltScreen(enable, saveRestore = code == 1049)
                    }
                }
            }
            return
        }

        // Ignore secondary/intermediate modifiers like `>` or `!`
        val cleanParams = rawParams.filter { it.isDigit() || it == ';' || it == ':' }
        when (finalChar) {
            'm' -> handleSgr(cleanParams)
            'H', 'f' -> {
                val params = parseParams(cleanParams)
                val row = (params.getOrElse(0) { 1 }.takeIf { it > 0 } ?: 1) - 1
                val col = (params.getOrElse(1) { 1 }.takeIf { it > 0 } ?: 1) - 1
                cursorRow = row.coerceIn(0, rows - 1)
                cursorCol = col.coerceIn(0, cols - 1)
                wrapPending = false
            }
            'A' -> {
                val n = parseParams(cleanParams).getOrElse(0) { 1 }.coerceAtLeast(1)
                cursorRow = max(if (cursorRow >= scrollTop) scrollTop else 0, cursorRow - n)
                wrapPending = false
            }
            'B' -> {
                val n = parseParams(cleanParams).getOrElse(0) { 1 }.coerceAtLeast(1)
                cursorRow = min(if (cursorRow <= scrollBottom) scrollBottom else rows - 1, cursorRow + n)
                wrapPending = false
            }
            'C' -> {
                val n = parseParams(cleanParams).getOrElse(0) { 1 }.coerceAtLeast(1)
                cursorCol = min(cols - 1, cursorCol + n)
                wrapPending = false
            }
            'D' -> {
                val n = parseParams(cleanParams).getOrElse(0) { 1 }.coerceAtLeast(1)
                cursorCol = max(0, cursorCol - n)
                wrapPending = false
            }
            'E' -> {
                val n = parseParams(cleanParams).getOrElse(0) { 1 }.coerceAtLeast(1)
                cursorCol = 0
                cursorRow = min(rows - 1, cursorRow + n)
                wrapPending = false
            }
            'F' -> {
                val n = parseParams(cleanParams).getOrElse(0) { 1 }.coerceAtLeast(1)
                cursorCol = 0
                cursorRow = max(0, cursorRow - n)
                wrapPending = false
            }
            'G', '`' -> {
                val col = (parseParams(cleanParams).getOrElse(0) { 1 }.takeIf { it > 0 } ?: 1) - 1
                cursorCol = col.coerceIn(0, cols - 1)
                wrapPending = false
            }
            'd' -> {
                val row = (parseParams(cleanParams).getOrElse(0) { 1 }.takeIf { it > 0 } ?: 1) - 1
                cursorRow = row.coerceIn(0, rows - 1)
                wrapPending = false
            }
            'J' -> {
                val mode = parseParams(cleanParams).getOrElse(0) { 0 }
                eraseDisplay(mode)
            }
            'K' -> {
                val mode = parseParams(cleanParams).getOrElse(0) { 0 }
                eraseLine(mode)
            }
            'L' -> {
                val n = parseParams(cleanParams).getOrElse(0) { 1 }.coerceAtLeast(1)
                insertLines(n)
            }
            'M' -> {
                val n = parseParams(cleanParams).getOrElse(0) { 1 }.coerceAtLeast(1)
                deleteLines(n)
            }
            'P' -> {
                val n = parseParams(cleanParams).getOrElse(0) { 1 }.coerceAtLeast(1)
                deleteChars(n)
            }
            '@' -> {
                val n = parseParams(cleanParams).getOrElse(0) { 1 }.coerceAtLeast(1)
                insertChars(n)
            }
            'X' -> {
                val n = parseParams(cleanParams).getOrElse(0) { 1 }.coerceAtLeast(1)
                activeScreen[cursorRow].clearRange(cursorCol, min(cols, cursorCol + n), curFg, curBg)
            }
            'S' -> {
                val n = parseParams(cleanParams).getOrElse(0) { 1 }.coerceAtLeast(1)
                repeat(n) { scrollRegionUp() }
            }
            'T' -> {
                val n = parseParams(cleanParams).getOrElse(0) { 1 }.coerceAtLeast(1)
                repeat(n) { scrollRegionDown() }
            }
            'r' -> {
                val params = parseParams(cleanParams)
                val top = ((params.getOrElse(0) { 1 }.takeIf { it > 0 } ?: 1) - 1).coerceIn(0, rows - 1)
                val bottom = ((params.getOrElse(1) { rows }.takeIf { it > 0 } ?: rows) - 1).coerceIn(0, rows - 1)
                if (top < bottom) {
                    scrollTop = top
                    scrollBottom = bottom
                } else {
                    scrollTop = 0
                    scrollBottom = rows - 1
                }
                cursorRow = 0
                cursorCol = 0
                wrapPending = false
            }
            's' -> saveCursor()
            'u' -> restoreCursor()
        }
    }

    private fun parseParams(raw: String): IntArray {
        if (raw.isEmpty()) return intArrayOf()
        val parts = raw.split(';')
        return IntArray(parts.size) { i -> parts[i].toIntOrNull() ?: 0 }
    }

    private fun handleSgr(raw: String) {
        if (raw.isEmpty()) {
            resetAttrs()
            return
        }
        val tokens = raw.split(';')
        var i = 0
        while (i < tokens.size) {
            val token = tokens[i]
            if (token.contains(':')) {
                val sub = token.split(':').map { it.toIntOrNull() ?: 0 }
                val head = sub.getOrElse(0) { 0 }
                if (head == 38 || head == 48) {
                    val color = parseColonExtendedColor(sub)
                    if (color != null) {
                        if (head == 38) curFg = color else curBg = color
                    }
                }
                i++
                continue
            }
            val code = token.toIntOrNull() ?: 0
            when (code) {
                0 -> resetAttrs()
                1 -> curAttrs = curAttrs or ATTR_BOLD
                2 -> curAttrs = curAttrs or ATTR_DIM
                3 -> curAttrs = curAttrs or ATTR_ITALIC
                4 -> curAttrs = curAttrs or ATTR_UNDERLINE
                7 -> curAttrs = curAttrs or ATTR_REVERSE
                9 -> curAttrs = curAttrs or ATTR_STRIKE
                22 -> curAttrs = curAttrs and (ATTR_BOLD or ATTR_DIM).inv()
                23 -> curAttrs = curAttrs and ATTR_ITALIC.inv()
                24 -> curAttrs = curAttrs and ATTR_UNDERLINE.inv()
                27 -> curAttrs = curAttrs and ATTR_REVERSE.inv()
                29 -> curAttrs = curAttrs and ATTR_STRIKE.inv()
                in 30..37 -> curFg = explicitColor(ANSI_16[code - 30])
                38 -> {
                    val mode = tokens.getOrNull(i + 1)?.toIntOrNull() ?: -1
                    if (mode == 5 && i + 2 < tokens.size) {
                        val idx = tokens[i + 2].toIntOrNull() ?: 0
                        curFg = explicitColor(xterm256ToRgb(idx))
                        i += 2
                    } else if (mode == 2 && i + 4 < tokens.size) {
                        val r = (tokens[i + 2].toIntOrNull() ?: 0).coerceIn(0, 255)
                        val g = (tokens[i + 3].toIntOrNull() ?: 0).coerceIn(0, 255)
                        val b = (tokens[i + 4].toIntOrNull() ?: 0).coerceIn(0, 255)
                        curFg = explicitColor((r shl 16) or (g shl 8) or b)
                        i += 4
                    }
                }
                39 -> curFg = COLOR_DEFAULT
                in 40..47 -> curBg = explicitColor(ANSI_16[code - 40])
                48 -> {
                    val mode = tokens.getOrNull(i + 1)?.toIntOrNull() ?: -1
                    if (mode == 5 && i + 2 < tokens.size) {
                        val idx = tokens[i + 2].toIntOrNull() ?: 0
                        curBg = explicitColor(xterm256ToRgb(idx))
                        i += 2
                    } else if (mode == 2 && i + 4 < tokens.size) {
                        val r = (tokens[i + 2].toIntOrNull() ?: 0).coerceIn(0, 255)
                        val g = (tokens[i + 3].toIntOrNull() ?: 0).coerceIn(0, 255)
                        val b = (tokens[i + 4].toIntOrNull() ?: 0).coerceIn(0, 255)
                        curBg = explicitColor((r shl 16) or (g shl 8) or b)
                        i += 4
                    }
                }
                49 -> curBg = COLOR_DEFAULT
                in 90..97 -> curFg = explicitColor(ANSI_16[8 + (code - 90)])
                in 100..107 -> curBg = explicitColor(ANSI_16[8 + (code - 100)])
            }
            i++
        }
    }

    private fun parseColonExtendedColor(sub: List<Int>): Int? {
        val mode = sub.getOrElse(1) { -1 }
        return when {
            mode == 5 && sub.size >= 3 -> explicitColor(xterm256ToRgb(sub[2]))
            mode == 2 && sub.size >= 6 -> {
                val r = sub[3].coerceIn(0, 255)
                val g = sub[4].coerceIn(0, 255)
                val b = sub[5].coerceIn(0, 255)
                explicitColor((r shl 16) or (g shl 8) or b)
            }
            mode == 2 && sub.size == 5 -> {
                val r = sub[2].coerceIn(0, 255)
                val g = sub[3].coerceIn(0, 255)
                val b = sub[4].coerceIn(0, 255)
                explicitColor((r shl 16) or (g shl 8) or b)
            }
            else -> null
        }
    }

    private fun explicitColor(rgb: Int): Int = COLOR_EXPLICIT_FLAG or (rgb and 0xFFFFFF)

    private fun xterm256ToRgb(idx: Int): Int {
        val i = idx.coerceIn(0, 255)
        return when {
            i < 16 -> ANSI_16[i]
            i < 232 -> {
                val c = i - 16
                val r = XTERM_6_LEVELS[c / 36]
                val g = XTERM_6_LEVELS[(c % 36) / 6]
                val b = XTERM_6_LEVELS[c % 6]
                (r shl 16) or (g shl 8) or b
            }
            else -> {
                val v = 8 + (i - 232) * 10
                (v shl 16) or (v shl 8) or v
            }
        }
    }

    private fun resetAttrs() {
        curFg = COLOR_DEFAULT
        curBg = COLOR_DEFAULT
        curAttrs = 0
    }

    private fun saveCursor() {
        val saved = SavedCursor(cursorRow, cursorCol, curFg, curBg, curAttrs)
        if (usingAltScreen) savedAltCursor = saved else savedMainCursor = saved
    }

    private fun restoreCursor() {
        val saved = if (usingAltScreen) savedAltCursor else savedMainCursor
        cursorRow = saved.row.coerceIn(0, rows - 1)
        cursorCol = saved.col.coerceIn(0, cols - 1)
        curFg = saved.fg
        curBg = saved.bg
        curAttrs = saved.attrs
        wrapPending = false
    }

    private fun switchAltScreen(enable: Boolean, saveRestore: Boolean) {
        if (enable == usingAltScreen) return
        if (enable) {
            if (saveRestore) saveCursor()
            usingAltScreen = true
            activeScreen = altScreen
            activeScreen.forEach { it.clearRange(0, cols) }
            cursorRow = 0
            cursorCol = 0
            wrapPending = false
            scrollTop = 0
            scrollBottom = rows - 1
        } else {
            usingAltScreen = false
            activeScreen = mainScreen
            scrollTop = 0
            scrollBottom = rows - 1
            if (saveRestore) restoreCursor()
            wrapPending = false
        }
    }

    private fun putCodePoint(cp: Int) {
        val width = charDisplayWidth(cp)
        if (width == 0) return

        if (wrapPending && autoWrap) {
            cursorCol = 0
            lineFeed()
            wrapPending = false
        }

        if (width == 2 && cursorCol == cols - 1 && autoWrap) {
            activeScreen[cursorRow].clearRange(cursorCol, cols, curFg, curBg)
            cursorCol = 0
            lineFeed()
        }

        val row = activeScreen[cursorRow]
        val col = cursorCol.coerceIn(0, cols - 1)
        if (row.cps[col] == WIDE_CONTINUATION && col > 0) {
            row.cps[col - 1] = ' '.code
        }
        row.cps[col] = cp
        row.fg[col] = curFg
        row.bg[col] = curBg
        row.attrs[col] = curAttrs.toByte()

        if (width == 2 && col + 1 < cols) {
            row.cps[col + 1] = WIDE_CONTINUATION
            row.fg[col + 1] = curFg
            row.bg[col + 1] = curBg
            row.attrs[col + 1] = curAttrs.toByte()
            if (col + 2 >= cols) {
                cursorCol = cols - 1
                wrapPending = autoWrap
            } else {
                cursorCol = col + 2
            }
        } else {
            if (col + 1 >= cols) {
                cursorCol = cols - 1
                wrapPending = autoWrap
            } else {
                cursorCol = col + 1
            }
        }
    }

    private fun charDisplayWidth(cp: Int): Int {
        // Combining marks
        val type = Character.getType(cp)
        if (type == Character.NON_SPACING_MARK.toInt() ||
            type == Character.ENCLOSING_MARK.toInt() ||
            type == Character.FORMAT.toInt()
        ) {
            return 0
        }
        // Box drawing / geometric symbols / checkmarks remain 1-cell wide.
        if (cp in 0x2500..0x259F || cp in 0x2700..0x27BF || cp in 0x2600..0x26FF) {
            return 1
        }
        return when {
            cp in 0x1100..0x115F -> 2
            cp in 0x2E80..0xA4CF -> 2
            cp in 0xAC00..0xD7A3 -> 2
            cp in 0xF900..0xFAFF -> 2
            cp in 0xFE10..0xFE6F -> 2
            cp in 0xFF00..0xFF60 -> 2
            cp in 0xFFE0..0xFFE6 -> 2
            cp in 0x1F300..0x1FAFF -> 2
            cp in 0x20000..0x3FFFD -> 2
            else -> 1
        }
    }

    private fun lineFeed() {
        wrapPending = false
        if (cursorRow == scrollBottom) {
            scrollRegionUp()
        } else if (cursorRow < rows - 1) {
            cursorRow++
        }
    }

    private fun reverseIndex() {
        wrapPending = false
        if (cursorRow == scrollTop) {
            scrollRegionDown()
        } else if (cursorRow > 0) {
            cursorRow--
        }
    }

    private fun scrollRegionUp() {
        val top = scrollTop.coerceIn(0, rows - 1)
        val bottom = scrollBottom.coerceIn(top, rows - 1)
        if (!usingAltScreen && top == 0) {
            pushScrollback(activeScreen[0])
        }
        for (r in top until bottom) {
            activeScreen[r] = activeScreen[r + 1]
        }
        activeScreen[bottom] = TerminalRow(cols)
    }

    private fun scrollRegionDown() {
        val top = scrollTop.coerceIn(0, rows - 1)
        val bottom = scrollBottom.coerceIn(top, rows - 1)
        for (r in bottom downTo top + 1) {
            activeScreen[r] = activeScreen[r - 1]
        }
        activeScreen[top] = TerminalRow(cols)
    }

    private fun pushScrollback(row: TerminalRow) {
        scrollback.addLast(row)
        while (scrollback.size > maxScrollback) {
            scrollback.removeFirst()
        }
    }

    private fun eraseDisplay(mode: Int) {
        when (mode) {
            0 -> {
                if (!usingAltScreen && cursorRow == 0 && cursorCol == 0) {
                    scrollback.clear()
                }
                activeScreen[cursorRow].clearRange(cursorCol, cols, COLOR_DEFAULT, curBg)
                for (r in cursorRow + 1 until rows) {
                    activeScreen[r].clearRange(0, cols, COLOR_DEFAULT, curBg)
                }
            }
            1 -> {
                for (r in 0 until cursorRow) {
                    activeScreen[r].clearRange(0, cols, COLOR_DEFAULT, curBg)
                }
                activeScreen[cursorRow].clearRange(0, cursorCol + 1, COLOR_DEFAULT, curBg)
            }
            2 -> {
                for (r in 0 until rows) {
                    activeScreen[r].clearRange(0, cols, COLOR_DEFAULT, curBg)
                }
                if (!usingAltScreen) {
                    scrollback.clear()
                }
            }
            3 -> {
                for (r in 0 until rows) {
                    activeScreen[r].clearRange(0, cols, COLOR_DEFAULT, curBg)
                }
                scrollback.clear()
            }
        }
    }

    private fun eraseLine(mode: Int) {
        val row = activeScreen[cursorRow]
        when (mode) {
            0 -> row.clearRange(cursorCol, cols, curFg, curBg)
            1 -> row.clearRange(0, cursorCol + 1, curFg, curBg)
            2 -> row.clearRange(0, cols, curFg, curBg)
        }
    }

    private fun insertLines(n: Int) {
        if (cursorRow < scrollTop || cursorRow > scrollBottom) return
        repeat(min(n, scrollBottom - cursorRow + 1)) {
            for (r in scrollBottom downTo cursorRow + 1) {
                activeScreen[r] = activeScreen[r - 1]
            }
            activeScreen[cursorRow] = TerminalRow(cols)
        }
    }

    private fun deleteLines(n: Int) {
        if (cursorRow < scrollTop || cursorRow > scrollBottom) return
        repeat(min(n, scrollBottom - cursorRow + 1)) {
            for (r in cursorRow until scrollBottom) {
                activeScreen[r] = activeScreen[r + 1]
            }
            activeScreen[scrollBottom] = TerminalRow(cols)
        }
    }

    private fun insertChars(n: Int) {
        val row = activeScreen[cursorRow]
        val shift = min(n, cols - cursorCol)
        for (i in cols - 1 downTo cursorCol + shift) {
            row.cps[i] = row.cps[i - shift]
            row.fg[i] = row.fg[i - shift]
            row.bg[i] = row.bg[i - shift]
            row.attrs[i] = row.attrs[i - shift]
        }
        row.clearRange(cursorCol, cursorCol + shift, curFg, curBg)
    }

    private fun deleteChars(n: Int) {
        val row = activeScreen[cursorRow]
        val shift = min(n, cols - cursorCol)
        for (i in cursorCol until cols - shift) {
            row.cps[i] = row.cps[i + shift]
            row.fg[i] = row.fg[i + shift]
            row.bg[i] = row.bg[i + shift]
            row.attrs[i] = row.attrs[i + shift]
        }
        row.clearRange(cols - shift, cols, curFg, curBg)
    }

    fun snapshot(
        defaultFg: Color,
        defaultBg: Color,
        cursorBg: Color,
        cursorFg: Color,
    ): TerminalScreenSnapshot = synchronized(lock) {
        val sbCount = if (usingAltScreen) 0 else scrollback.size
        val result = ArrayList<AnnotatedString>(sbCount + rows)
        if (!usingAltScreen) {
            for (row in scrollback) {
                result.add(renderRow(row, defaultFg, defaultBg, cursorColIdx = -1, cursorBg, cursorFg))
            }
        }

        for (r in 0 until rows) {
            val cIdx = if (cursorVisible && r == cursorRow) cursorCol else -1
            result.add(renderRow(activeScreen[r], defaultFg, defaultBg, cIdx, cursorBg, cursorFg))
        }

        TerminalScreenSnapshot(
            rows = result,
            version = version,
            cols = cols,
            rowsCount = rows,
            cursorRow = cursorRow,
            cursorCol = cursorCol,
            scrollbackCount = sbCount,
        )
    }

    private fun renderRow(
        row: TerminalRow,
        defaultFg: Color,
        defaultBg: Color,
        cursorColIdx: Int,
        cursorBg: Color,
        cursorFg: Color,
    ): AnnotatedString {
        var endCol = row.lastNonBlankCol()
        if (cursorColIdx > endCol) endCol = cursorColIdx
        if (endCol < 0) return AnnotatedString("")
        endCol = min(endCol, row.cols - 1)

        val builder = AnnotatedString.Builder(endCol + 8)
        var runFg: Color? = null
        var runBg: Color? = null
        var runAttrs = -1
        var runStart = 0

        fun resolveColor(packed: Int, fallback: Color): Color {
            return if (packed == COLOR_DEFAULT) fallback else Color(0xFF000000.toInt() or (packed and 0xFFFFFF))
        }

        fun flushRun() {
            val end = builder.length
            if (end <= runStart) return
            val fg = runFg ?: return
            val bg = runBg ?: return
            val attrs = runAttrs
            val isDefaultFg = fg == defaultFg
            val isDefaultBg = bg == defaultBg
            if (isDefaultFg && isDefaultBg && attrs == 0) return

            val effectiveFg = if ((attrs and ATTR_DIM) != 0) fg.copy(alpha = 0.68f) else fg
            val decoration = when {
                (attrs and ATTR_UNDERLINE) != 0 && (attrs and ATTR_STRIKE) != 0 ->
                    TextDecoration.combine(listOf(TextDecoration.Underline, TextDecoration.LineThrough))
                (attrs and ATTR_UNDERLINE) != 0 -> TextDecoration.Underline
                (attrs and ATTR_STRIKE) != 0 -> TextDecoration.LineThrough
                else -> null
            }
            builder.addStyle(
                SpanStyle(
                    color = effectiveFg,
                    background = if (isDefaultBg) Color.Unspecified else bg,
                    fontWeight = if ((attrs and ATTR_BOLD) != 0) FontWeight.Bold else null,
                    fontStyle = if ((attrs and ATTR_ITALIC) != 0) FontStyle.Italic else null,
                    textDecoration = decoration,
                ),
                runStart,
                end,
            )
        }

        for (c in 0..endCol) {
            val cp = row.cps[c]
            if (cp == WIDE_CONTINUATION) continue

            val rawAttrs = row.attrs[c].toInt() and 0xFF
            var fg = resolveColor(row.fg[c], defaultFg)
            var bg = resolveColor(row.bg[c], defaultBg)
            if ((rawAttrs and ATTR_REVERSE) != 0) {
                val tmp = fg
                fg = bg
                bg = tmp
            }
            var effectiveAttrs = rawAttrs and ATTR_REVERSE.inv()
            if ((effectiveAttrs and ATTR_BOLD) != 0 && row.fg[c] != COLOR_DEFAULT) {
                // Keep vivid bold readability.
                fg = brightenIfStandard(fg)
            }
            if (c == cursorColIdx) {
                fg = cursorFg
                bg = cursorBg
                effectiveAttrs = 0
            }

            if (runFg != fg || runBg != bg || runAttrs != effectiveAttrs) {
                flushRun()
                runFg = fg
                runBg = bg
                runAttrs = effectiveAttrs
                runStart = builder.length
            }
            val safeCp = if (cp == 0) ' '.code else cp
            builder.append(String(Character.toChars(safeCp)))
        }
        flushRun()
        return builder.toAnnotatedString()
    }

    private fun brightenIfStandard(color: Color): Color {
        val r = (color.red * 255).toInt()
        val g = (color.green * 255).toInt()
        val b = (color.blue * 255).toInt()
        return Color(
            red = min(255, r + 16),
            green = min(255, g + 16),
            blue = min(255, b + 16),
        )
    }

    fun plainText(): String = synchronized(lock) {
        val sb = StringBuilder()
        fun appendRow(row: TerminalRow) {
            val end = row.lastNonBlankCol()
            if (end >= 0) {
                for (i in 0..end) {
                    val cp = row.cps[i]
                    if (cp == WIDE_CONTINUATION) continue
                    sb.append(String(Character.toChars(if (cp == 0) ' '.code else cp)))
                }
            }
            sb.append('\n')
        }
        for (row in scrollback) appendRow(row)
        var last = -1
        for (r in rows - 1 downTo 0) {
            if (activeScreen[r].hasContent()) {
                last = r
                break
            }
        }
        for (r in 0..last) appendRow(activeScreen[r])
        sb.toString().trimEnd('\n')
    }
}
