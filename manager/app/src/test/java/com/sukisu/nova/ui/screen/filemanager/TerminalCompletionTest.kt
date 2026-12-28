package com.sukisu.nova.ui.screen.filemanager

import androidx.compose.ui.graphics.Color
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TerminalCompletionTest {
    private val message = "[Process completed - press Enter]"

    @Test
    fun completionRestoresBlockAfterColoredOutputWithOrWithoutNewline() {
        for (end in listOf("", "\r\n", "\u001b[3")) {
            val terminal = Vt100TerminalEmulator(52, 16)
            terminal.appendText("\u001b[?25l\u001b[32mĐã xong$end", convertLfToCrlf = false)
            terminal.finishProcess(message)
            val snap = terminal.snapshot(Color.White, Color.Black, Color.Gray, Color.Black)
            assertEquals("Đã xong", snap.rows[0].text)
            assertEquals("", snap.rows[1].text)
            assertEquals(2, snap.cursorRow)
            assertEquals(message.length, snap.cursorCol)
            assertEquals("$message ", snap.rows[2].text)
            assertTrue(snap.rows[2].spanStyles.any { it.start == message.length && it.item.background == Color.Gray })
        }
    }

    @Test
    fun keyboardResizeKeepsCompletionInView() {
        val terminal = Vt100TerminalEmulator(52, 32)
        repeat(50) { terminal.appendText("line $it\n") }
        terminal.finishProcess(message)
        for (height in listOf(12, 32, 8)) {
            terminal.resize(52, height)
            val snap = terminal.snapshot(Color.White, Color.Black, Color.Gray, Color.Black)
            assertEquals(message, snap.rows[snap.scrollbackCount + snap.cursorRow].text.trimEnd())
        }
    }
}
