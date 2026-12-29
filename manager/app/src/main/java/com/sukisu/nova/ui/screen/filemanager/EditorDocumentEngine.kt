package com.sukisu.nova.ui.screen.filemanager

import java.io.Writer
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.max
import kotlin.math.min

/**
 * Pure-Kotlin paged text document engine used by WaguriSU's MT-style Text Editor.
 *
 * Large scripts and text files (including multi-MB single-line obfuscated `.sh` scripts)
 * are split into bounded pages with exact newline accounting so:
 * - Opening & editing never feeds a multi-MB string to a single Compose TextField layout pass.
 * - Reassembly and streaming save are 100% lossless (no silent truncation, no spurious newlines).
 * - Undo/Redo stores compact prefix/suffix deltas instead of copying the entire document.
 */
data class EditorPage(
    val content: String,
    val startLineOneBased: Int,
    val newlineCount: Int,
) {
    val endsWithNewline: Boolean get() = content.endsWith('\n')
}

data class DisplaySegment(
    val logicalLineInPage: Int,
    val globalLineNumber: Int,
    val isFirstSegment: Boolean,
    val isWrappedContinuation: Boolean,
    val text: String,
    val charStartInPage: Int,
    val charEndInPage: Int,
)

data class EditorSearchMatch(
    val pageIndex: Int,
    val startInPage: Int,
    val endInPage: Int,
    val globalLine: Int,
)

data class EditorUndoDelta(
    val pageIndex: Int,
    val offset: Int,
    val removed: String,
    val inserted: String,
    val cursorBefore: Int,
    val cursorAfter: Int,
    val timestampMs: Long,
    val generationBefore: Long,
    val generationAfter: Long,
)

data class CursorBookmark(
    val pageIndex: Int,
    val offsetInPage: Int,
)

data class DocumentStats(
    val chars: Long,
    val words: Long,
    val lines: Int,
    val pages: Int,
    val bytesEstimate: Long,
)

class PagedTextDocument private constructor(
    private val pages: MutableList<EditorPage>,
    var originalLineEnding: EditorLineEnding,
    val pageSizeChars: Int,
) {
    var currentPageIndex: Int = 0
        private set

    private val undoStack = ArrayDeque<EditorUndoDelta>()
    private val redoStack = ArrayDeque<EditorUndoDelta>()
    private var editGeneration: Long = 0L
    private var savedGeneration: Long = 0L

    private val positionHistory = mutableListOf<CursorBookmark>()
    private var positionHistoryIndex: Int = -1

    val isDirty: Boolean get() = editGeneration != savedGeneration
    val canUndo: Boolean get() = undoStack.isNotEmpty()
    val canRedo: Boolean get() = redoStack.isNotEmpty()
    val canGoPrevPosition: Boolean get() = positionHistoryIndex > 0
    val canGoNextPosition: Boolean get() = positionHistoryIndex >= 0 && positionHistoryIndex < positionHistory.lastIndex

    fun pageCount(): Int = pages.size

    fun pageAt(index: Int): EditorPage = pages[index.coerceIn(0, pages.lastIndex)]

    fun currentPage(): EditorPage = pages[currentPageIndex]

    fun currentPageText(): String = pages[currentPageIndex].content

    fun totalCharCount(): Long = pages.sumOf { it.content.length.toLong() }

    fun totalLineCount(): Int {
        val last = pages.last()
        return (last.startLineOneBased + last.newlineCount).coerceAtLeast(1)
    }

    fun switchPage(index: Int): Boolean {
        val clamped = index.coerceIn(0, pages.lastIndex)
        if (clamped == currentPageIndex) return false
        currentPageIndex = clamped
        return true
    }

    fun markSaved() {
        savedGeneration = editGeneration
    }

    /**
     * Applies an edit to the active page using minimal prefix/suffix diffing so multi-MB files
     * never copy full pages onto the undo stack on every keystroke.
     */
    fun applyPageEdit(
        newPageText: String,
        cursorBefore: Int = 0,
        cursorAfter: Int = 0,
        coalesce: Boolean = true,
        nowMs: Long = System.currentTimeMillis(),
    ): Boolean {
        val idx = currentPageIndex
        val oldText = pages[idx].content
        if (oldText == newPageText) return false

        val (offset, removed, inserted) = computeMinimalDelta(oldText, newPageText)
        val genBefore = editGeneration
        val genAfter = editGeneration + 1L
        editGeneration = genAfter

        replacePageContent(idx, newPageText)
        redoStack.clear()

        val last = undoStack.lastOrNull()
        val canMerge = coalesce &&
            last != null &&
            last.pageIndex == idx &&
            (nowMs - last.timestampMs) in 0L..COALESCE_WINDOW_MS &&
            removed.length <= 1 &&
            inserted.length <= 1 &&
            (removed.isEmpty() != inserted.isEmpty()) &&
            !removed.contains('\n') &&
            !inserted.contains('\n') &&
            (
                (
                    inserted.length == 1 &&
                        last.removed.isEmpty() &&
                        last.inserted.isNotEmpty() &&
                        last.inserted.length < 64 &&
                        offset == last.offset + last.inserted.length
                    ) || (
                    removed.length == 1 &&
                        last.inserted.isEmpty() &&
                        last.removed.isNotEmpty() &&
                        last.removed.length < 64 &&
                        offset + 1 == last.offset
                    )
                )

        if (canMerge && last != null) {
            undoStack.removeLast()
            val merged = if (inserted.isNotEmpty()) {
                last.copy(
                    inserted = last.inserted + inserted,
                    cursorAfter = cursorAfter,
                    timestampMs = nowMs,
                    generationAfter = genAfter,
                )
            } else {
                last.copy(
                    offset = offset,
                    removed = removed + last.removed,
                    cursorAfter = cursorAfter,
                    timestampMs = nowMs,
                    generationAfter = genAfter,
                )
            }
            undoStack.addLast(merged)
        } else {
            undoStack.addLast(
                EditorUndoDelta(
                    pageIndex = idx,
                    offset = offset,
                    removed = removed,
                    inserted = inserted,
                    cursorBefore = cursorBefore.coerceIn(0, oldText.length),
                    cursorAfter = cursorAfter.coerceIn(0, newPageText.length),
                    timestampMs = nowMs,
                    generationBefore = genBefore,
                    generationAfter = genAfter,
                ),
            )
            trimUndoStack()
        }
        return true
    }

    /**
     * Replaces a specific range inside any page (used by Smooth Mode inline editor and search replace).
     */
    fun applyRangeEdit(
        pageIndex: Int,
        start: Int,
        end: Int,
        replacement: String,
        cursorBefore: Int = start,
        cursorAfter: Int = start + replacement.length,
    ): Boolean {
        if (pageIndex !in pages.indices) return false
        val oldText = pages[pageIndex].content
        val safeStart = start.coerceIn(0, oldText.length)
        val safeEnd = end.coerceIn(safeStart, oldText.length)
        val removed = oldText.substring(safeStart, safeEnd)
        if (removed == replacement) return false

        val updated = buildString(oldText.length - removed.length + replacement.length) {
            append(oldText, 0, safeStart)
            append(replacement)
            append(oldText, safeEnd, oldText.length)
        }
        val genBefore = editGeneration
        val genAfter = editGeneration + 1L
        editGeneration = genAfter
        replacePageContent(pageIndex, updated)
        redoStack.clear()
        undoStack.addLast(
            EditorUndoDelta(
                pageIndex = pageIndex,
                offset = safeStart,
                removed = removed,
                inserted = replacement,
                cursorBefore = cursorBefore.coerceIn(0, oldText.length),
                cursorAfter = cursorAfter.coerceIn(0, updated.length),
                timestampMs = System.currentTimeMillis(),
                generationBefore = genBefore,
                generationAfter = genAfter,
            ),
        )
        trimUndoStack()
        return true
    }

    fun undo(): Int? {
        val delta = undoStack.removeLastOrNull() ?: return null
        val page = pages[delta.pageIndex]
        val end = (delta.offset + delta.inserted.length).coerceIn(0, page.content.length)
        val start = delta.offset.coerceIn(0, end)
        val restored = buildString(page.content.length - (end - start) + delta.removed.length) {
            append(page.content, 0, start)
            append(delta.removed)
            append(page.content, end, page.content.length)
        }
        replacePageContent(delta.pageIndex, restored)
        currentPageIndex = delta.pageIndex
        editGeneration = delta.generationBefore
        redoStack.addLast(delta)
        return delta.cursorBefore.coerceIn(0, restored.length)
    }

    fun redo(): Int? {
        val delta = redoStack.removeLastOrNull() ?: return null
        val page = pages[delta.pageIndex]
        val end = (delta.offset + delta.removed.length).coerceIn(0, page.content.length)
        val start = delta.offset.coerceIn(0, end)
        val reapplied = buildString(page.content.length - (end - start) + delta.inserted.length) {
            append(page.content, 0, start)
            append(delta.inserted)
            append(page.content, end, page.content.length)
        }
        replacePageContent(delta.pageIndex, reapplied)
        currentPageIndex = delta.pageIndex
        editGeneration = delta.generationAfter
        undoStack.addLast(delta)
        return delta.cursorAfter.coerceIn(0, reapplied.length)
    }

    private fun replacePageContent(pageIndex: Int, newContent: String) {
        val existing = pages[pageIndex]
        val newCount = countNewlines(newContent)
        pages[pageIndex] = existing.copy(content = newContent, newlineCount = newCount)
        if (newCount != existing.newlineCount) {
            recomputeLineStartsFrom(pageIndex + 1)
        }
    }

    private fun recomputeLineStartsFrom(startIndex: Int) {
        for (i in max(1, startIndex) until pages.size) {
            val prev = pages[i - 1]
            val targetStart = prev.startLineOneBased + prev.newlineCount
            if (pages[i].startLineOneBased != targetStart) {
                pages[i] = pages[i].copy(startLineOneBased = targetStart)
            }
        }
    }

    private fun trimUndoStack() {
        while (undoStack.size > MAX_UNDO_ENTRIES) {
            undoStack.removeFirst()
        }
        var totalUndoChars = undoStack.sumOf { (it.removed.length + it.inserted.length).toLong() }
        while (undoStack.size > MIN_UNDO_ENTRIES && totalUndoChars > MAX_UNDO_TOTAL_CHARS) {
            val dropped = undoStack.removeFirst()
            totalUndoChars -= (dropped.removed.length + dropped.inserted.length)
        }
    }

    fun reassemble(lineEnding: EditorLineEnding = originalLineEnding): String {
        val totalLen = pages.sumOf { it.content.length }
        val sb = StringBuilder(totalLen + if (lineEnding == EditorLineEnding.CRLF) totalLen / 20 else 0)
        val sep = lineEnding.separator
        for (page in pages) {
            val text = page.content
            if (lineEnding == EditorLineEnding.LF) {
                sb.append(text)
            } else {
                var start = 0
                while (start < text.length) {
                    val nl = text.indexOf('\n', start)
                    if (nl < 0) {
                        sb.append(text, start, text.length)
                        break
                    }
                    sb.append(text, start, nl)
                    sb.append(sep)
                    start = nl + 1
                }
            }
        }
        return sb.toString()
    }

    fun writeTo(writer: Writer, lineEnding: EditorLineEnding = originalLineEnding) {
        val sep = lineEnding.separator
        for (page in pages) {
            val text = page.content
            if (lineEnding == EditorLineEnding.LF) {
                writer.write(text)
            } else {
                var start = 0
                while (start < text.length) {
                    val nl = text.indexOf('\n', start)
                    if (nl < 0) {
                        writer.write(text, start, text.length - start)
                        break
                    }
                    if (nl > start) writer.write(text, start, nl - start)
                    writer.write(sep)
                    start = nl + 1
                }
            }
        }
    }

    fun buildDisplaySegments(
        pageIndex: Int = currentPageIndex,
        maxSegmentChars: Int = MAX_DISPLAY_SEGMENT_CHARS,
    ): List<DisplaySegment> {
        val page = pageAt(pageIndex)
        val text = page.content
        val safeChunk = maxSegmentChars.coerceAtLeast(120)
        if (text.isEmpty()) {
            return listOf(
                DisplaySegment(
                    logicalLineInPage = 0,
                    globalLineNumber = page.startLineOneBased,
                    isFirstSegment = true,
                    isWrappedContinuation = false,
                    text = "",
                    charStartInPage = 0,
                    charEndInPage = 0,
                ),
            )
        }
        val segments = ArrayList<DisplaySegment>(page.newlineCount + 16)
        var lineStart = 0
        var logicalLine = 0
        while (true) {
            val nl = text.indexOf('\n', lineStart)
            val lineEnd = if (nl < 0) text.length else nl
            val globalLine = page.startLineOneBased + logicalLine
            val lineLen = lineEnd - lineStart
            if (lineLen <= safeChunk) {
                segments.add(
                    DisplaySegment(
                        logicalLineInPage = logicalLine,
                        globalLineNumber = globalLine,
                        isFirstSegment = true,
                        isWrappedContinuation = false,
                        text = text.substring(lineStart, lineEnd),
                        charStartInPage = lineStart,
                        charEndInPage = lineEnd,
                    ),
                )
            } else {
                var segStart = lineStart
                var first = true
                while (segStart < lineEnd) {
                    var segEnd = min(segStart + safeChunk, lineEnd)
                    if (segEnd < lineEnd && segEnd > segStart + 1 && text[segEnd - 1].isHighSurrogate()) {
                        segEnd--
                    }
                    segments.add(
                        DisplaySegment(
                            logicalLineInPage = logicalLine,
                            globalLineNumber = globalLine,
                            isFirstSegment = first,
                            isWrappedContinuation = !first,
                            text = text.substring(segStart, segEnd),
                            charStartInPage = segStart,
                            charEndInPage = segEnd,
                        ),
                    )
                    segStart = segEnd
                    first = false
                }
            }
            if (nl < 0) break
            lineStart = nl + 1
            logicalLine++
        }
        return segments
    }

    /**
     * Binary searches pages to locate `(pageIndex, zeroBasedLineInPage)` for any 1-based line.
     */
    fun findPageAndLineForGlobalLine(globalLine: Int): Pair<Int, Int> {
        val target = globalLine.coerceIn(1, totalLineCount())
        var lo = 0
        var hi = pages.lastIndex
        var best = 0
        while (lo <= hi) {
            val mid = (lo + hi) ushr 1
            val page = pages[mid]
            if (page.startLineOneBased <= target) {
                best = mid
                lo = mid + 1
            } else {
                hi = mid - 1
            }
        }
        val page = pages[best]
        val lineInPage = (target - page.startLineOneBased).coerceIn(0, page.newlineCount)
        return best to lineInPage
    }

    fun offsetForLineInPage(pageIndex: Int, zeroBasedLine: Int): Int {
        val text = pageAt(pageIndex).content
        if (zeroBasedLine <= 0) return 0
        var line = 0
        var idx = 0
        while (idx < text.length && line < zeroBasedLine) {
            val nl = text.indexOf('\n', idx)
            if (nl < 0) return text.length
            idx = nl + 1
            line++
        }
        return idx
    }

    fun lineAndColumnForOffset(pageIndex: Int, offset: Int): Pair<Int, Int> {
        val page = pageAt(pageIndex)
        val text = page.content
        val end = offset.coerceIn(0, text.length)
        var lineOffset = 0
        var lastNl = -1
        var i = 0
        while (i < end) {
            val nl = text.indexOf('\n', i)
            if (nl < 0 || nl >= end) break
            lineOffset++
            lastNl = nl
            i = nl + 1
        }
        return (page.startLineOneBased + lineOffset) to (end - lastNl)
    }

    fun searchAllPages(
        query: String,
        caseSensitive: Boolean,
        regex: Boolean,
        wholeWord: Boolean,
        maxMatches: Int = MAX_SEARCH_MATCHES,
    ): List<EditorSearchMatch> {
        if (query.isEmpty()) return emptyList()
        val matches = ArrayList<EditorSearchMatch>()
        if (regex || wholeWord) {
            val patternText = when {
                regex && wholeWord -> "\\b(?:$query)\\b"
                regex -> query
                else -> "\\b${Regex.escape(query)}\\b"
            }
            val options = if (caseSensitive) emptySet() else setOf(RegexOption.IGNORE_CASE)
            val compiled = runCatching { Regex(patternText, options) }.getOrNull() ?: return emptyList()
            for (pIdx in pages.indices) {
                val page = pages[pIdx]
                val text = page.content
                var lineNum = page.startLineOneBased
                var countedUpTo = 0
                for (mr in compiled.findAll(text)) {
                    if (mr.range.isEmpty() && mr.range.first >= text.length) break
                    val start = mr.range.first
                    val end = (mr.range.last + 1).coerceAtLeast(start)
                    lineNum += countNewlinesInRange(text, countedUpTo, start)
                    countedUpTo = start
                    matches.add(EditorSearchMatch(pIdx, start, end, lineNum))
                    if (matches.size >= maxMatches) return matches
                    if (mr.range.isEmpty()) continue
                }
            }
        } else {
            for (pIdx in pages.indices) {
                val page = pages[pIdx]
                val text = page.content
                var lineNum = page.startLineOneBased
                var countedUpTo = 0
                var cursor = 0
                while (cursor <= text.length - query.length) {
                    val found = text.indexOf(query, cursor, ignoreCase = !caseSensitive)
                    if (found < 0) break
                    lineNum += countNewlinesInRange(text, countedUpTo, found)
                    countedUpTo = found
                    matches.add(EditorSearchMatch(pIdx, found, found + query.length, lineNum))
                    if (matches.size >= maxMatches) return matches
                    cursor = found + query.length
                }
            }
        }
        return matches
    }

    fun replaceMatch(match: EditorSearchMatch, replacement: String): Int? {
        if (match.pageIndex !in pages.indices) return null
        val pageText = pages[match.pageIndex].content
        if (match.startInPage !in 0..pageText.length || match.endInPage !in match.startInPage..pageText.length) {
            return null
        }
        applyRangeEdit(
            pageIndex = match.pageIndex,
            start = match.startInPage,
            end = match.endInPage,
            replacement = replacement,
            cursorBefore = match.startInPage,
            cursorAfter = match.startInPage + replacement.length,
        )
        currentPageIndex = match.pageIndex
        return match.startInPage + replacement.length
    }

    fun replaceAll(
        query: String,
        replacement: String,
        caseSensitive: Boolean,
        regex: Boolean,
        wholeWord: Boolean,
    ): Int {
        if (query.isEmpty()) return 0
        val compiled = if (regex || wholeWord) {
            val patternText = when {
                regex && wholeWord -> "\\b(?:$query)\\b"
                regex -> query
                else -> "\\b${Regex.escape(query)}\\b"
            }
            val options = if (caseSensitive) emptySet() else setOf(RegexOption.IGNORE_CASE)
            runCatching { Regex(patternText, options) }.getOrNull() ?: return 0
        } else {
            null
        }
        var totalReplaced = 0
        for (pIdx in pages.indices) {
            val oldText = pages[pIdx].content
            val updated: String
            var countInPage = 0
            if (compiled != null) {
                var lambdaCount = 0
                if (regex && replacement.contains('$')) {
                    val withGroups = runCatching {
                        val matches = compiled.findAll(oldText).count()
                        if (matches == 0) 0 to oldText else matches to compiled.replace(oldText, replacement)
                    }.getOrNull()
                    if (withGroups != null) {
                        countInPage = withGroups.first
                        updated = withGroups.second
                    } else {
                        updated = compiled.replace(oldText) {
                            lambdaCount++
                            replacement
                        }
                        countInPage = lambdaCount
                    }
                } else {
                    updated = compiled.replace(oldText) {
                        lambdaCount++
                        replacement
                    }
                    countInPage = lambdaCount
                }
            } else {
                val sb = StringBuilder(oldText.length)
                var cursor = 0
                while (cursor < oldText.length) {
                    val found = oldText.indexOf(query, cursor, ignoreCase = !caseSensitive)
                    if (found < 0) {
                        sb.append(oldText, cursor, oldText.length)
                        break
                    }
                    sb.append(oldText, cursor, found)
                    sb.append(replacement)
                    cursor = found + query.length
                    countInPage++
                }
                updated = if (countInPage == 0) oldText else sb.toString()
            }
            if (countInPage > 0 && updated != oldText) {
                applyRangeEdit(pIdx, 0, oldText.length, updated, 0, 0)
                totalReplaced += countInPage
            }
        }
        return totalReplaced
    }

    fun recordCursorJump(pageIndex: Int, offsetInPage: Int) {
        val bookmark = CursorBookmark(pageIndex.coerceIn(0, pages.lastIndex), offsetInPage.coerceAtLeast(0))
        val cur = positionHistory.getOrNull(positionHistoryIndex)
        if (cur == bookmark) return
        if (cur != null && cur.pageIndex == bookmark.pageIndex && kotlin.math.abs(cur.offsetInPage - bookmark.offsetInPage) < 24) {
            positionHistory[positionHistoryIndex] = bookmark
            return
        }
        while (positionHistory.lastIndex > positionHistoryIndex) {
            positionHistory.removeAt(positionHistory.lastIndex)
        }
        positionHistory.add(bookmark)
        if (positionHistory.size > MAX_POSITION_HISTORY) {
            positionHistory.removeAt(0)
        }
        positionHistoryIndex = positionHistory.lastIndex
    }

    fun goPreviousPosition(): CursorBookmark? {
        if (!canGoPrevPosition) return null
        positionHistoryIndex--
        val bm = positionHistory[positionHistoryIndex]
        switchPage(bm.pageIndex)
        return bm.copy(offsetInPage = bm.offsetInPage.coerceIn(0, pageAt(bm.pageIndex).content.length))
    }

    fun goNextPosition(): CursorBookmark? {
        if (!canGoNextPosition) return null
        positionHistoryIndex++
        val bm = positionHistory[positionHistoryIndex]
        switchPage(bm.pageIndex)
        return bm.copy(offsetInPage = bm.offsetInPage.coerceIn(0, pageAt(bm.pageIndex).content.length))
    }

    fun computeStats(bytesOverride: Long = 0L): DocumentStats {
        var chars = 0L
        var words = 0L
        for (page in pages) {
            val text = page.content
            chars += text.length
            var inWord = false
            for (c in text) {
                val ws = c.isWhitespace()
                if (!ws && !inWord) {
                    words++
                    inWord = true
                } else if (ws) {
                    inWord = false
                }
            }
        }
        val bytesEst = if (bytesOverride > 0L) bytesOverride else chars
        return DocumentStats(
            chars = chars,
            words = words,
            lines = totalLineCount(),
            pages = pages.size,
            bytesEstimate = bytesEst,
        )
    }

    companion object {
        const val DEFAULT_PAGE_SIZE_CHARS = 100_000
        const val MAX_DISPLAY_SEGMENT_CHARS = 2_000
        private const val MAX_UNDO_ENTRIES = 100
        private const val MIN_UNDO_ENTRIES = 10
        private const val MAX_UNDO_TOTAL_CHARS = 4L * 1024L * 1024L
        private const val COALESCE_WINDOW_MS = 700L
        private const val MAX_SEARCH_MATCHES = 5_000
        private const val MAX_POSITION_HISTORY = 40

        fun detectLineEnding(raw: String): EditorLineEnding {
            val sampleLen = min(raw.length, 64 * 1024)
            var crlf = 0
            var lf = 0
            var cr = 0
            var i = 0
            while (i < sampleLen) {
                val c = raw[i]
                if (c == '\r') {
                    if (i + 1 < sampleLen && raw[i + 1] == '\n') {
                        crlf++
                        i += 2
                        continue
                    } else {
                        cr++
                    }
                } else if (c == '\n') {
                    lf++
                }
                i++
            }
            return when {
                crlf > lf && crlf >= cr -> EditorLineEnding.CRLF
                cr > lf && cr > crlf -> EditorLineEnding.CR
                else -> EditorLineEnding.LF
            }
        }

        fun fromRawText(raw: String, pageSizeChars: Int = DEFAULT_PAGE_SIZE_CHARS): PagedTextDocument {
            val detected = detectLineEnding(raw)
            val normalized = if (raw.indexOf('\r') < 0) {
                raw
            } else {
                raw.replace("\r\n", "\n").replace('\r', '\n')
            }
            val safePageSize = pageSizeChars.coerceAtLeast(1_024)
            val pages = mutableListOf<EditorPage>()
            if (normalized.isEmpty()) {
                pages.add(EditorPage(content = "", startLineOneBased = 1, newlineCount = 0))
            } else {
                var pos = 0
                var nextStartLine = 1
                while (pos < normalized.length) {
                    val remaining = normalized.length - pos
                    if (remaining <= safePageSize) {
                        val slice = normalized.substring(pos)
                        val nlCount = countNewlines(slice)
                        pages.add(EditorPage(slice, nextStartLine, nlCount))
                        break
                    }
                    val hardEnd = pos + safePageSize
                    // Prefer splitting right after a newline in the second half of the page window.
                    val searchStart = pos + (safePageSize / 2)
                    val nl = normalized.lastIndexOf('\n', hardEnd - 1)
                    var splitEnd = if (nl >= searchStart) nl + 1 else hardEnd
                    if (splitEnd > pos + 1 && splitEnd < normalized.length && normalized[splitEnd - 1].isHighSurrogate()) {
                        splitEnd--
                    }
                    val slice = normalized.substring(pos, splitEnd)
                    val nlCount = countNewlines(slice)
                    pages.add(EditorPage(slice, nextStartLine, nlCount))
                    nextStartLine += nlCount
                    pos = splitEnd
                }
            }
            val doc = PagedTextDocument(pages, detected, safePageSize)
            doc.recordCursorJump(0, 0)
            return doc
        }

        private data class TextDelta(val offset: Int, val removed: String, val inserted: String)

        private fun computeMinimalDelta(oldText: String, newText: String): TextDelta {
            val minLen = min(oldText.length, newText.length)
            var prefix = 0
            while (prefix < minLen && oldText[prefix] == newText[prefix]) {
                prefix++
            }
            var suffix = 0
            val maxSuffix = minLen - prefix
            while (suffix < maxSuffix && oldText[oldText.length - 1 - suffix] == newText[newText.length - 1 - suffix]) {
                suffix++
            }
            val removed = oldText.substring(prefix, oldText.length - suffix)
            val inserted = newText.substring(prefix, newText.length - suffix)
            return TextDelta(prefix, removed, inserted)
        }

        fun countNewlines(text: String): Int = countNewlinesInRange(text, 0, text.length)

        private fun countNewlinesInRange(text: String, start: Int, end: Int): Int {
            var count = 0
            val s = start.coerceIn(0, text.length)
            val e = end.coerceIn(s, text.length)
            for (i in s until e) {
                if (text[i] == '\n') count++
            }
            return count
        }

        fun autoIndentForNewline(textBeforeCursor: String, tabString: String): String {
            val lastNl = textBeforeCursor.lastIndexOf('\n')
            val lineStart = lastNl + 1
            var i = lineStart
            while (i < textBeforeCursor.length && (textBeforeCursor[i] == ' ' || textBeforeCursor[i] == '\t')) {
                i++
            }
            val baseIndent = textBeforeCursor.substring(lineStart, i)
            val trimmed = textBeforeCursor.substring(lineStart).trimEnd()
            val extra = if (
                trimmed.endsWith('{') ||
                trimmed.endsWith(':') ||
                trimmed.endsWith("then") ||
                trimmed.endsWith("do")
            ) {
                tabString
            } else {
                ""
            }
            return baseIndent + extra
        }

        fun formatJson(text: String, indentUnit: String = "  "): String {
            val out = StringBuilder(text.length + text.length / 4)
            var depth = 0
            var inString = false
            var escaped = false
            var i = 0
            while (i < text.length) {
                val c = text[i]
                if (inString) {
                    out.append(c)
                    if (escaped) {
                        escaped = false
                    } else if (c == '\\') {
                        escaped = true
                    } else if (c == '"') {
                        inString = false
                    }
                } else {
                    when (c) {
                        '"' -> {
                            inString = true
                            out.append(c)
                        }
                        '{', '[' -> {
                            out.append(c)
                            val nextNonWs = peekNextNonWhitespace(text, i + 1)
                            if (nextNonWs != '}' && nextNonWs != ']') {
                                depth++
                                out.append('\n')
                                repeat(depth) { out.append(indentUnit) }
                            }
                        }
                        '}', ']' -> {
                            if (out.isNotEmpty() && out.last() != '[' && out.last() != '{') {
                                depth = (depth - 1).coerceAtLeast(0)
                                out.append('\n')
                                repeat(depth) { out.append(indentUnit) }
                            }
                            out.append(c)
                        }
                        ',' -> {
                            out.append(c)
                            out.append('\n')
                            repeat(depth) { out.append(indentUnit) }
                        }
                        ':' -> out.append(": ")
                        ' ', '\t', '\n', '\r' -> Unit
                        else -> out.append(c)
                    }
                }
                i++
            }
            return out.toString()
        }

        fun minifyJson(text: String): String {
            val out = StringBuilder(text.length)
            var inString = false
            var escaped = false
            for (c in text) {
                if (inString) {
                    out.append(c)
                    if (escaped) {
                        escaped = false
                    } else if (c == '\\') {
                        escaped = true
                    } else if (c == '"') {
                        inString = false
                    }
                } else {
                    if (c == '"') {
                        inString = true
                        out.append(c)
                    } else if (!c.isWhitespace()) {
                        out.append(c)
                    }
                }
            }
            return out.toString()
        }

        fun formatXml(text: String, indentUnit: String = "  "): String {
            val stripped = text.trim()
            if (!stripped.contains('<')) return text
            val tokens = Regex("(<[^>]+>|[^<]+)").findAll(stripped).map { it.value.trim() }.filter { it.isNotEmpty() }
            val out = StringBuilder(text.length + text.length / 4)
            var depth = 0
            for (tok in tokens) {
                when {
                    tok.startsWith("</") -> {
                        depth = (depth - 1).coerceAtLeast(0)
                        repeat(depth) { out.append(indentUnit) }
                        out.append(tok).append('\n')
                    }
                    tok.startsWith("<?") || tok.startsWith("<!") || tok.endsWith("/>") -> {
                        repeat(depth) { out.append(indentUnit) }
                        out.append(tok).append('\n')
                    }
                    tok.startsWith("<") -> {
                        repeat(depth) { out.append(indentUnit) }
                        out.append(tok).append('\n')
                        depth++
                    }
                    else -> {
                        repeat(depth) { out.append(indentUnit) }
                        out.append(tok).append('\n')
                    }
                }
            }
            return out.toString().trimEnd('\n')
        }

        fun sortLines(text: String): String = text.split('\n').sortedWith(String.CASE_INSENSITIVE_ORDER).joinToString("\n")

        fun removeDuplicateLines(text: String): String = text.split('\n').distinct().joinToString("\n")

        fun removeEmptyLines(text: String): String = text.split('\n').filter { it.isNotBlank() }.joinToString("\n")

        fun trimTrailingSpaces(text: String): String = text.split('\n').joinToString("\n") { it.trimEnd(' ', '\t') }

        fun commentPrefixFor(mode: EditorSyntaxMode): String = when (mode) {
            EditorSyntaxMode.SHELL, EditorSyntaxMode.PROPERTIES, EditorSyntaxMode.PYTHON, EditorSyntaxMode.YAML -> "# "
            EditorSyntaxMode.SQL -> "-- "
            EditorSyntaxMode.XML, EditorSyntaxMode.MARKDOWN -> ""
            else -> "// "
        }

        fun toggleLineComment(text: String, cursorOffset: Int, mode: EditorSyntaxMode): Pair<String, Int> {
            val prefix = commentPrefixFor(mode)
            if (prefix.isEmpty()) return text to cursorOffset
            val trimmedPrefix = prefix.trimEnd()
            val safeCursor = cursorOffset.coerceIn(0, text.length)
            val lineStart = text.lastIndexOf('\n', (safeCursor - 1).coerceAtLeast(0))
                .let { if (safeCursor == 0 || it < 0) 0 else it + 1 }
            val lineEnd = text.indexOf('\n', lineStart).let { if (it < 0) text.length else it }
            val line = text.substring(lineStart, lineEnd)
            val indentLen = line.indexOfFirst { it != ' ' && it != '\t' }.let { if (it < 0) line.length else it }
            val afterIndent = line.substring(indentLen)
            val newLine: String
            val delta: Int
            if (afterIndent.startsWith(prefix)) {
                newLine = line.substring(0, indentLen) + afterIndent.removePrefix(prefix)
                delta = -prefix.length
            } else if (afterIndent.startsWith(trimmedPrefix)) {
                newLine = line.substring(0, indentLen) + afterIndent.removePrefix(trimmedPrefix)
                delta = -trimmedPrefix.length
            } else {
                newLine = line.substring(0, indentLen) + prefix + afterIndent
                delta = prefix.length
            }
            val updated = text.replaceRange(lineStart, lineEnd, newLine)
            return updated to (safeCursor + delta).coerceIn(lineStart, updated.length)
        }

        fun duplicateCurrentLine(text: String, cursorOffset: Int): Pair<String, Int> {
            val safeCursor = cursorOffset.coerceIn(0, text.length)
            val lineStart = text.lastIndexOf('\n', (safeCursor - 1).coerceAtLeast(0))
                .let { if (safeCursor == 0 || it < 0) 0 else it + 1 }
            val lineEnd = text.indexOf('\n', lineStart).let { if (it < 0) text.length else it }
            val line = text.substring(lineStart, lineEnd)
            val insertion = "\n$line"
            val updated = text.replaceRange(lineEnd, lineEnd, insertion)
            return updated to (safeCursor + insertion.length).coerceIn(0, updated.length)
        }

        fun deleteCurrentLine(text: String, cursorOffset: Int): Pair<String, Int> {
            val safeCursor = cursorOffset.coerceIn(0, text.length)
            val lineStart = text.lastIndexOf('\n', (safeCursor - 1).coerceAtLeast(0))
                .let { if (safeCursor == 0 || it < 0) 0 else it + 1 }
            val lineEnd = text.indexOf('\n', lineStart)
            return if (lineEnd >= 0) {
                val updated = text.removeRange(lineStart, lineEnd + 1)
                updated to lineStart.coerceIn(0, updated.length)
            } else if (lineStart > 0) {
                val updated = text.removeRange(lineStart - 1, text.length)
                updated to (lineStart - 1).coerceIn(0, updated.length)
            } else {
                "" to 0
            }
        }

        fun formattedTimestamp(): String = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.ROOT).format(Date())

        private fun peekNextNonWhitespace(text: String, from: Int): Char? {
            for (i in from until text.length) {
                val c = text[i]
                if (!c.isWhitespace()) return c
            }
            return null
        }

        fun extractWordPrefix(text: String, cursorOffset: Int): String {
            val end = cursorOffset.coerceIn(0, text.length)
            var start = end
            while (start > 0 && isIdentifierChar(text[start - 1])) {
                start--
            }
            return text.substring(start, end)
        }

        fun extractCompletionCandidates(
            pageText: String,
            prefix: String,
            syntaxMode: EditorSyntaxMode,
            limit: Int = 10,
        ): List<String> {
            if (prefix.length < 2) return emptyList()
            val results = LinkedHashSet<String>()
            val keywords = EditorSyntaxHighlighter.completionKeywords(syntaxMode)
            for (kw in keywords) {
                if (kw.length > prefix.length && kw.startsWith(prefix, ignoreCase = false)) {
                    results.add(kw)
                    if (results.size >= limit) return results.toList()
                }
            }
            // Scan only a bounded window around the document page to keep keystroke cost tiny.
            val scanLen = min(pageText.length, 32_000)
            var i = 0
            while (i < scanLen && results.size < limit) {
                if (isIdentifierStart(pageText[i])) {
                    val start = i
                    i++
                    while (i < scanLen && isIdentifierChar(pageText[i])) i++
                    val wordLen = i - start
                    if (wordLen > prefix.length && wordLen <= 48 && pageText.regionMatches(start, prefix, 0, prefix.length)) {
                        results.add(pageText.substring(start, i))
                    }
                } else {
                    i++
                }
            }
            return results.toList()
        }

        private fun isIdentifierStart(c: Char): Boolean = c == '_' || c in 'a'..'z' || c in 'A'..'Z'
        private fun isIdentifierChar(c: Char): Boolean = isIdentifierStart(c) || c in '0'..'9' || c == '-'
    }
}
