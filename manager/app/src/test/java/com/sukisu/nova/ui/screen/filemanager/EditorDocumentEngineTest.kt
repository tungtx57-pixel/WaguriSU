package com.sukisu.nova.ui.screen.filemanager

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class EditorDocumentEngineTest {

    @Test
    fun largeMultiLineScript_splitsLosslesslyAndSearchesAcrossPages() {
        val sb = StringBuilder(3_800_000)
        var expectedLines = 0
        for (i in 1..40_000) {
            if (i == 25_123) {
                sb.append("echo \"NEEDLE_TARGET_LINE_$i\"\n")
            } else {
                sb.append("# line $i: export SAMPLE_VAR_$i='abcdefghijklmnopqrstuvwxyz012345678901234567890123456789'\n")
            }
            expectedLines++
        }
        val raw = sb.toString()
        val startMs = System.currentTimeMillis()
        val doc = PagedTextDocument.fromRawText(raw, pageSizeChars = 100_000)
        val elapsedMs = System.currentTimeMillis() - startMs

        assertTrue("Expected paging to be fast, took ${elapsedMs}ms", elapsedMs < 5_000L)
        assertTrue("Expected multiple pages", doc.pageCount() > 20)
        assertEquals(raw, doc.reassemble(EditorLineEnding.LF))
        assertEquals(expectedLines + 1, doc.totalLineCount())

        val matches = doc.searchAllPages("NEEDLE_TARGET_LINE_25123", caseSensitive = true, regex = false, wholeWord = false)
        assertEquals(1, matches.size)
        assertEquals(25_123, matches[0].globalLine)

        val (pageIdx, lineInPage) = doc.findPageAndLineForGlobalLine(25_123)
        assertEquals(matches[0].pageIndex, pageIdx)
        val page = doc.pageAt(pageIdx)
        assertEquals(25_123, page.startLineOneBased + lineInPage)
    }

    @Test
    fun largeSingleLineScript_segmentsBoundedAndReassemblesWithoutExtraNewlines() {
        val chunk = "eval 'abc=123;xyz=456;echo ok';"
        val raw = chunk.repeat(120_000) // ~3.72 MB single line with zero '\n'
        val doc = PagedTextDocument.fromRawText(raw, pageSizeChars = 100_000)

        assertTrue(doc.pageCount() > 30)
        assertEquals(1, doc.totalLineCount())
        assertEquals(raw, doc.reassemble(EditorLineEnding.LF))

        val segments = doc.buildDisplaySegments(0, PagedTextDocument.MAX_DISPLAY_SEGMENT_CHARS)
        assertTrue(segments.size >= 40)
        assertTrue(segments.all { it.text.length <= PagedTextDocument.MAX_DISPLAY_SEGMENT_CHARS })
        assertTrue(segments.first().isFirstSegment)
        assertTrue(segments[1].isWrappedContinuation)
        assertEquals(doc.pageAt(0).content, segments.joinToString("") { it.text })
    }

    @Test
    fun deltaUndoRedo_tracksDirtyAndRestoresExactContent() {
        val initial = "line1\nline2\nline3"
        val doc = PagedTextDocument.fromRawText(initial, pageSizeChars = 10_000)
        assertFalse(doc.isDirty)
        assertFalse(doc.canUndo)

        assertTrue(doc.applyPageEdit("line1\nMODIFIED\nline3", cursorBefore = 11, cursorAfter = 14, coalesce = false))
        assertTrue(doc.isDirty)
        assertTrue(doc.canUndo)

        val restoredCursor = doc.undo()
        assertEquals(11, restoredCursor)
        assertFalse(doc.isDirty)
        assertEquals(initial, doc.currentPageText())
        assertTrue(doc.canRedo)

        val redoCursor = doc.redo()
        assertEquals(14, redoCursor)
        assertTrue(doc.isDirty)
        assertEquals("line1\nMODIFIED\nline3", doc.currentPageText())

        doc.markSaved()
        assertFalse(doc.isDirty)
    }

    @Test
    fun searchAndReplaceAll_handlesRegexWholeWordAndCrlfPreservation() {
        val raw = "foo fooBar FOO\r\nfoo end\r\nbar foo"
        val doc = PagedTextDocument.fromRawText(raw, pageSizeChars = 10_000)
        assertEquals(EditorLineEnding.CRLF, doc.originalLineEnding)

        val wholeMatches = doc.searchAllPages("foo", caseSensitive = false, regex = false, wholeWord = true)
        assertEquals(4, wholeMatches.size) // excludes fooBar

        val replaced = doc.replaceAll("foo", "baz", caseSensitive = true, regex = false, wholeWord = true)
        assertEquals(3, replaced)
        assertEquals("baz fooBar FOO\r\nbaz end\r\nbar baz", doc.reassemble(EditorLineEnding.CRLF))
    }

    @Test
    fun replaceAll_handlesRegexCaptureGroupsAndLiteralDollarSafely() {
        val doc = PagedTextDocument.fromRawText("key=123\nkey=456", pageSizeChars = 10_000)
        val count = doc.replaceAll("key=(\\d+)", "val=$1", caseSensitive = true, regex = true, wholeWord = false)
        assertEquals(2, count)
        assertEquals("val=123\nval=456", doc.currentPageText())
    }

    @Test
    fun textTransformsAndAutoIndent_workAccurately() {
        val compact = """{"a":1,"b":[true,false,null]}"""
        val formatted = PagedTextDocument.formatJson(compact, "  ")
        assertTrue(formatted.contains("\n  \"a\": 1"))
        assertEquals(compact, PagedTextDocument.minifyJson(formatted))

        val xml = PagedTextDocument.formatXml("<root><item id=\"1\"/><child>hi</child></root>", "  ")
        assertTrue(xml.contains("  <item id=\"1\"/>"))

        assertEquals("b\na\nc", PagedTextDocument.removeDuplicateLines("b\na\nb\nc\na"))
        assertEquals("a\nb\nc", PagedTextDocument.sortLines("c\na\nb"))
        assertEquals("a\nb", PagedTextDocument.removeEmptyLines("a\n  \nb\n"))
        assertEquals("hi\nthere", PagedTextDocument.trimTrailingSpaces("hi   \nthere\t "))

        assertEquals("    ", PagedTextDocument.autoIndentForNewline("  if true; then", "  "))
        val (commented, _) = PagedTextDocument.toggleLineComment("echo hi", 2, EditorSyntaxMode.SHELL)
        assertEquals("# echo hi", commented)
        val (uncommented, _) = PagedTextDocument.toggleLineComment(commented, 4, EditorSyntaxMode.SHELL)
        assertEquals("echo hi", uncommented)
    }

    @Test
    fun syntaxHighlighter_detectsAndTokenizesMajorLanguages() {
        assertEquals(EditorSyntaxMode.JSON, EditorSyntaxHighlighter.detectSyntax("kaorios-settings.json"))
        assertEquals(EditorSyntaxMode.SHELL, EditorSyntaxHighlighter.detectSyntax("run", "#!/system/bin/sh"))
        assertEquals(EditorSyntaxMode.XML, EditorSyntaxHighlighter.detectSyntax("AndroidManifest.xml"))
        assertEquals(EditorSyntaxMode.KOTLIN_JAVA, EditorSyntaxHighlighter.detectSyntax("Main.kt"))

        val jsonTokens = EditorSyntaxHighlighter.tokenize("""{"enabled": true, "count": 42, "name": "WaguriSU"}""", EditorSyntaxMode.JSON)
        assertTrue(jsonTokens.any { it.type == SyntaxTokenType.KEY_ATTR })
        assertTrue(jsonTokens.any { it.type == SyntaxTokenType.BOOLEAN_NULL })
        assertTrue(jsonTokens.any { it.type == SyntaxTokenType.NUMBER })
        assertTrue(jsonTokens.any { it.type == SyntaxTokenType.STRING })

        val shTokens = EditorSyntaxHighlighter.tokenize("# comment\nif [ -f \"${'$'}HOME/a\" ]; then\n  echo 1\nfi", EditorSyntaxMode.SHELL)
        assertTrue(shTokens.any { it.type == SyntaxTokenType.COMMENT })
        assertTrue(shTokens.any { it.type == SyntaxTokenType.KEYWORD })
        assertTrue(shTokens.any { it.type == SyntaxTokenType.VARIABLE })
        assertNotNull(shTokens.firstOrNull { it.type == SyntaxTokenType.STRING })
    }
}
