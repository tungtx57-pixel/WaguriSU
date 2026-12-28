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

    @Test
    fun cursorAndPasteModesSwitchAtRuntime() {
        val term = Vt100TerminalEmulator()
        assertEquals("\u001b[A", term.cursorKey('A'))
        term.appendText("\u001b[?1;2004h")
        assertEquals("\u001bOA", term.cursorKey('A'))
        assertEquals("\u001b[1;5C", term.cursorKey('C', 5))
        assertEquals("\u001b[200~a\rb\rc\u001b[201~", term.paste("a\r\nb\nc\u001b\u009b"))
        term.appendText("\u001b[?1;2004l")
        assertEquals("\u001b[D", term.cursorKey('D'))
        assertEquals("A\rB", term.paste("A\nB"))
    }

    @Test
    fun reportsPositionAndDimensionsAcrossReads() {
        val replies = mutableListOf<String>()
        val term = Vt100TerminalEmulator(80, 24, reply = { replies.add(it) })
        term.appendText("\u001b[3;7H\u001b[")
        term.appendText("6n\u001b[5n\u001b[18t")
        assertEquals(listOf("\u001b[3;7R", "\u001b[0n", "\u001b[8;24;80t"), replies)
    }

    @Test
    fun distinguishesSignalsFromShellExitCodes() {
        assertEquals(message, terminalCompletion(0))
        assertEquals("[Process completed (signal 2) - press Enter]", terminalCompletion(-2))
        assertEquals("[Process completed (error 130) - press Enter]", terminalCompletion(130))
    }

    @Test
    fun preservesExitCodeAndRefusesMissingDirectory() {
        fun run(dir: String, command: String): Int =
            ProcessBuilder("sh", "-c", foregroundCommand(dir, command)).start().waitFor()
        assertEquals(37, run("'.'", "exec sh -c 'exit 37'"))
        assertTrue(run("'/does-not-exist-wagurisu-test'", "exit 0") != 0)
    }
}
