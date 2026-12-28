package com.sukisu.nova.ui.screen.filemanager

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.Typeface
import android.view.ActionMode
import android.view.GestureDetector
import android.view.Menu
import android.view.MenuItem
import android.view.MotionEvent
import android.view.ScaleGestureDetector
import android.view.View
import android.widget.OverScroller
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import kotlin.math.abs
import kotlin.math.roundToInt

/** The input connection and the drawn cells occupy the same view, including in freeform windows. */
internal class TerminalGridView(context: Context, font: Typeface) : TerminalInputView(context) {
    private val ink = Paint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG or Paint.LINEAR_TEXT_FLAG).apply { typeface = font }
    private val fill = Paint()
    private val scroller = OverScroller(context)
    private val density = resources.displayMetrics.density
    private var grid = TerminalGrid(8f, 16f, -12f, density * 3)
    private var lines = emptyList<AnnotatedString>()
    private var top = 0
    private var history = 0
    private var bold = false
    private var wasRunning = true
    private var fontPx = 0f
    private var zoom = 1f
    var onResize: (Int, Int) -> Unit = { _, _ -> }
    var onZoom: (Float) -> Unit = {}
    var onShowKeyboard: () -> Unit = {}

    private val resize = Runnable {
        if (width > 0 && height > 0) onResize(grid.columns(width), grid.rows(height))
    }

    fun update(rows: List<AnnotatedString>, scrollback: Int, running: Boolean, size: Float, heavy: Boolean) {
        if (size != fontPx || bold != heavy) {
            fontPx = size
            bold = heavy
            ink.textSize = size
            ink.isFakeBoldText = heavy
            ink.textSkewX = 0f
            // Average the advance over a run to avoid accumulating measureText rounding at the cursor.
            grid = TerminalGrid(ink.measureText("XXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXX") / 32f, ink.fontSpacing, ink.ascent(), density * 3)
            scheduleResize()
        }
        if (selection == null) {
            val follow = top >= history || (wasRunning && !running)
            lines = rows
            history = scrollback
            top = if (follow) history else top.coerceAtMost(history)
            wasRunning = running
        }
        latest = rows
        latestHistory = scrollback
        invalidate()
    }

    private fun scheduleResize() {
        removeCallbacks(resize)
        postOnAnimation(resize)
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        if (w != oldw) selection?.finish()
        scheduleResize()
    }

    fun followOutput() {
        selection?.finish()
        scroller.forceFinished(true)
        top = history
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        val end = minOf(lines.size, top + grid.rows(height))
        for (row in top until end) {
            val line = lines[row]
            val text = line.text
            val y = grid.inset + (row - top) * grid.step.toFloat()
            var x = grid.margin
            var index = 0
            var spanIndex = 0
            val spans = line.spanStyles
            // The emulator emits sorted, non-overlapping ANSI runs. Keep glyphs aligned even
            // when Android uses a proportional fallback for CJK, symbols or emoji.
            while (index < text.length) {
                while (spanIndex < spans.size && spans[spanIndex].end <= index) spanIndex++
                val range = spans.getOrNull(spanIndex)
                val style = range?.takeIf { it.start <= index }?.item
                val cp = text.codePointAt(index)
                var next = index + Character.charCount(cp)
                // Batch ASCII text without crossing a style boundary or a double-width glyph.
                val limit = if (range != null && style != null) range.end else range?.start ?: text.length
                if (cp in 32..126) {
                    while (next < limit && text[next].code in 32..126) next++
                }
                val advance = grid.cell * (if (cp in 32..126) next - index else terminalCellWidth(cp))
                val bg = style?.background ?: Color.Unspecified
                if (bg != Color.Unspecified) {
                    fill.color = bg.toArgb()
                    canvas.drawRect(x, y, x + advance, y + grid.step, fill)
                }
                val fg = style?.color ?: Color.Unspecified
                ink.color = if (fg == Color.Unspecified) 0xfff0f0f0.toInt() else fg.toArgb()
                ink.isFakeBoldText = bold || style?.fontWeight == FontWeight.Bold
                ink.textSkewX = if (style?.fontStyle == FontStyle.Italic) -0.22f else 0f
                ink.isUnderlineText = style?.textDecoration?.contains(TextDecoration.Underline) == true
                ink.isStrikeThruText = style?.textDecoration?.contains(TextDecoration.LineThrough) == true
                canvas.drawText(text, index, next, x, y + grid.step - grid.inset, ink)
                x += advance
                index = next
            }
            if (selection != null && row in start.row..finish.row) {
                val left = if (row == start.row) grid.x(text, start.offset) else grid.margin
                val right = if (row == finish.row) grid.x(text, finish.offset) else width - grid.margin
                fill.color = 0x805591d8.toInt()
                canvas.drawRect(left, y, right, y + grid.step, fill)
                fill.color = 0xff8ab4f8.toInt()
                if (row == start.row) canvas.drawCircle(left, y + grid.step, 6 * density, fill)
                if (row == finish.row) canvas.drawCircle(right, y + grid.step, 6 * density, fill)
            }
        }
        if (top < history) {
            fill.color = 0x99aaaaaa.toInt()
            val thumb = maxOf(12f * density, height.toFloat() * grid.rows(height) / lines.size.coerceAtLeast(1))
            val y = (height - thumb) * top / history
            canvas.drawRect(width - 2 * density, y, width.toFloat(), y + thumb, fill)
        }
    }

    override fun onInitializeAccessibilityNodeInfo(info: android.view.accessibility.AccessibilityNodeInfo) {
        super.onInitializeAccessibilityNodeInfo(info)
        info.text = lines.drop(top).take(grid.rows(height)).joinToString("\n") { it.text }
    }

    private val scale = ScaleGestureDetector(context, object : ScaleGestureDetector.SimpleOnScaleGestureListener() {
        override fun onScaleBegin(detector: ScaleGestureDetector): Boolean {
            selection?.finish()
            zoom = 1f
            return true
        }

        override fun onScale(detector: ScaleGestureDetector): Boolean {
            zoom *= detector.scaleFactor
            if (abs(zoom - 1f) >= 0.04f) {
                onZoom(zoom)
                zoom = 1f
            }
            return true
        }
    }).apply { isQuickScaleEnabled = false }

    private var remainder = 0f
    private val gestures = GestureDetector(context, object : GestureDetector.SimpleOnGestureListener() {
        override fun onDown(e: MotionEvent): Boolean {
            scroller.forceFinished(true)
            remainder = 0f
            return true
        }

        override fun onSingleTapConfirmed(e: MotionEvent): Boolean = performClick()
        override fun onDoubleTap(e: MotionEvent): Boolean {
            selectWord(e)
            return true
        }
        override fun onLongPress(e: MotionEvent) = selectWord(e)

        override fun onScroll(e1: MotionEvent?, e2: MotionEvent, distanceX: Float, distanceY: Float): Boolean {
            if (scale.isInProgress || selection != null) return true
            remainder += distanceY
            val delta = (remainder / grid.step).toInt()
            remainder -= delta * grid.step
            top = (top + delta).coerceIn(0, history)
            invalidate()
            return true
        }

        override fun onFling(e1: MotionEvent?, e2: MotionEvent, velocityX: Float, velocityY: Float): Boolean {
            if (selection != null || scale.isInProgress) return false
            scroller.fling(0, top * grid.step, 0, -velocityY.toInt(), 0, 0, 0, history * grid.step)
            postInvalidateOnAnimation()
            return true
        }
    })

    override fun computeScroll() {
        if (scroller.computeScrollOffset()) {
            top = (scroller.currY.toFloat() / grid.step).roundToInt().coerceIn(0, history)
            postInvalidateOnAnimation()
        }
    }

    override fun performClick(): Boolean {
        super.performClick()
        if (selection != null) selection?.finish() else onShowKeyboard()
        return true
    }

    // Freeze only the displayed snapshot while selecting. The shell keeps processing output.
    private var latest = emptyList<AnnotatedString>()
    private var latestHistory = 0
    private data class Point(val row: Int, val offset: Int)
    private var start = Point(0, 0)
    private var finish = Point(0, 0)
    private var selection: ActionMode? = null
    private var dragStart: Boolean? = null

    private fun point(x: Float, y: Float): Point {
        val row = (top + ((y - grid.inset) / grid.step).toInt()).coerceIn(0, lines.lastIndex)
        return Point(row, grid.offset(lines[row].text, ((x - grid.margin) / grid.cell).toInt()))
    }

    private fun selectWord(event: MotionEvent) {
        if (lines.isEmpty() || scale.isInProgress || selection != null) return
        val at = point(event.x, event.y)
        val text = lines[at.row].text
        if (at.offset >= text.length || text[at.offset].isWhitespace()) return
        var left = at.offset
        var right = at.offset
        while (left > 0 && !text[left - 1].isWhitespace()) left--
        while (right < text.length && !text[right].isWhitespace()) right++
        start = Point(at.row, left)
        finish = Point(at.row, right)
        selection = startActionMode(copyActions, ActionMode.TYPE_FLOATING)
        invalidate()
    }

    private fun near(handle: Point, event: MotionEvent): Boolean {
        val x = grid.x(lines[handle.row].text, handle.offset)
        val y = grid.inset + (handle.row - top + 1) * grid.step
        return abs(x - event.x) < 16 * density && abs(y - event.y) < 16 * density
    }

    override fun onKeyPreIme(keyCode: Int, event: android.view.KeyEvent): Boolean {
        if (keyCode == android.view.KeyEvent.KEYCODE_BACK && selection != null) {
            if (event.action == android.view.KeyEvent.ACTION_UP) selection?.finish()
            return true
        }
        return super.onKeyPreIme(keyCode, event)
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        scale.onTouchEvent(event)
        if (selection != null && event.actionMasked == MotionEvent.ACTION_DOWN) {
            dragStart = when {
                near(start, event) -> true
                near(finish, event) -> false
                else -> null
            }
        }
        val first = dragStart
        if (first != null && selection != null) {
            if (event.actionMasked == MotionEvent.ACTION_MOVE) {
                val p = point(event.x, event.y - grid.step / 2f)
                if (first && (p.row < finish.row || p.row == finish.row && p.offset < finish.offset)) start = p
                if (!first && (p.row > start.row || p.row == start.row && p.offset > start.offset)) finish = p
                invalidate()
                selection?.invalidateContentRect()
            } else if (event.actionMasked != MotionEvent.ACTION_DOWN) dragStart = null
            return true
        }
        gestures.onTouchEvent(event)
        return true
    }

    private val copyActions = object : ActionMode.Callback2() {
        override fun onCreateActionMode(mode: ActionMode, menu: Menu): Boolean {
            menu.add(0, android.R.id.copy, 0, android.R.string.copy)
            menu.add(0, android.R.id.selectAll, 1, android.R.string.selectAll)
            return true
        }

        override fun onGetContentRect(mode: ActionMode, view: View, outRect: Rect) {
            val y = ((start.row - top) * grid.step).coerceAtLeast(0)
            outRect.set(0, y, width, y + grid.step)
        }

        override fun onPrepareActionMode(mode: ActionMode, menu: Menu) = false

        override fun onActionItemClicked(mode: ActionMode, item: MenuItem): Boolean {
            if (item.itemId == android.R.id.selectAll) {
                start = Point(0, 0)
                finish = Point(lines.lastIndex, lines.last().length)
                invalidate()
                return true
            }
            val text = (start.row..finish.row).joinToString("\n") { i ->
                val row = lines[i].text
                row.substring(if (i == start.row) start.offset else 0, if (i == finish.row) finish.offset else row.length)
            }.trimEnd('\n')
            context.getSystemService(ClipboardManager::class.java)?.setPrimaryClip(ClipData.newPlainText("Terminal", text))
            mode.finish()
            return true
        }

        override fun onDestroyActionMode(mode: ActionMode) {
            selection = null
            dragStart = null
            val follow = top >= history
            lines = latest
            history = latestHistory
            top = if (follow) history else top.coerceAtMost(history)
            invalidate()
        }
    }

    override fun onDetachedFromWindow() {
        selection?.finish()
        removeCallbacks(resize)
        super.onDetachedFromWindow()
    }
}
