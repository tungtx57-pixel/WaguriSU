package com.sukisu.nova.ui.screen.filemanager

import android.content.Context
import android.text.InputType
import android.view.KeyEvent
import android.view.View
import android.view.inputmethod.BaseInputConnection
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputConnection

internal open class TerminalInputView(context: Context) : View(context) {
    var onTextInput: (String) -> Unit = {}
    var onBytesInput: (ByteArray) -> Unit = {}
    var onCursorKey: (Char, Int) -> Unit = { _, _ -> }
    var onEnterPressed: () -> Unit = {}
    var onBackspacePressed: () -> Unit = {}
    var onEscapePressed: () -> Unit = {}
    var onTabPressed: () -> Unit = {}

    init {
        isFocusable = true
        isFocusableInTouchMode = true
    }

    override fun onCheckIsTextEditor(): Boolean = true

    override fun onCreateInputConnection(outAttrs: EditorInfo): InputConnection {
        outAttrs.inputType = InputType.TYPE_NULL
        outAttrs.imeOptions = EditorInfo.IME_FLAG_NO_FULLSCREEN or
            EditorInfo.IME_FLAG_NO_EXTRACT_UI or
            EditorInfo.IME_ACTION_NONE
        return object : BaseInputConnection(this, false) {
            private var lastComposing = ""

            private fun applyComposingDelta(next: String, keepAsComposing: Boolean) {
                var prefix = 0
                val maxPrefix = minOf(lastComposing.length, next.length)
                while (prefix < maxPrefix && lastComposing[prefix] == next[prefix]) {
                    prefix++
                }
                val deletions = lastComposing.length - prefix
                repeat(deletions) { onBackspacePressed() }
                if (prefix < next.length) {
                    onTextInput(next.substring(prefix))
                }
                lastComposing = if (keepAsComposing) next else ""
            }

            override fun setComposingText(text: CharSequence?, newCursorPosition: Int): Boolean {
                applyComposingDelta(text?.toString().orEmpty(), keepAsComposing = true)
                return true
            }

            override fun commitText(text: CharSequence?, newCursorPosition: Int): Boolean {
                val next = text?.toString().orEmpty()
                if (lastComposing.isNotEmpty()) {
                    applyComposingDelta(next, keepAsComposing = false)
                } else if (next.isNotEmpty()) {
                    onTextInput(next)
                }
                return true
            }

            override fun finishComposingText(): Boolean {
                lastComposing = ""
                return super.finishComposingText()
            }

            override fun deleteSurroundingText(beforeLength: Int, afterLength: Int): Boolean {
                val delCount = beforeLength.coerceAtLeast(0)
                if (lastComposing.isNotEmpty()) {
                    val drop = minOf(delCount, lastComposing.length)
                    lastComposing = lastComposing.dropLast(drop)
                }
                repeat(delCount) { onBackspacePressed() }
                return true
            }

            override fun deleteSurroundingTextInCodePoints(beforeLength: Int, afterLength: Int): Boolean {
                return deleteSurroundingText(beforeLength, afterLength)
            }

            override fun performEditorAction(actionCode: Int): Boolean {
                lastComposing = ""
                onEnterPressed()
                return true
            }

            override fun sendKeyEvent(event: KeyEvent?): Boolean {
                if (event != null && event.action == KeyEvent.ACTION_DOWN) {
                    if (onKeyDown(event.keyCode, event)) return true
                }
                return super.sendKeyEvent(event)
            }
        }
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent): Boolean {
        val modifier = 1 + (if (event.isShiftPressed) 1 else 0) +
            (if (event.isAltPressed) 2 else 0) + (if (event.isCtrlPressed) 4 else 0)
        when (keyCode) {
            KeyEvent.KEYCODE_BACK,
            KeyEvent.KEYCODE_VOLUME_UP,
            KeyEvent.KEYCODE_VOLUME_DOWN,
            KeyEvent.KEYCODE_VOLUME_MUTE,
            KeyEvent.KEYCODE_POWER,
            KeyEvent.KEYCODE_HOME,
            KeyEvent.KEYCODE_APP_SWITCH,
            KeyEvent.KEYCODE_MENU,
            KeyEvent.KEYCODE_SHIFT_LEFT,
            KeyEvent.KEYCODE_SHIFT_RIGHT,
            KeyEvent.KEYCODE_CTRL_LEFT,
            KeyEvent.KEYCODE_CTRL_RIGHT,
            KeyEvent.KEYCODE_ALT_LEFT,
            KeyEvent.KEYCODE_ALT_RIGHT,
            KeyEvent.KEYCODE_META_LEFT,
            KeyEvent.KEYCODE_META_RIGHT,
            KeyEvent.KEYCODE_CAPS_LOCK,
            -> return false
            KeyEvent.KEYCODE_DEL -> {
                onBackspacePressed()
                return true
            }
            KeyEvent.KEYCODE_FORWARD_DEL -> {
                onTextInput("\u001B[3~")
                return true
            }
            KeyEvent.KEYCODE_ENTER,
            KeyEvent.KEYCODE_NUMPAD_ENTER,
            -> {
                onEnterPressed()
                return true
            }
            KeyEvent.KEYCODE_TAB -> {
                onTabPressed()
                return true
            }
            KeyEvent.KEYCODE_ESCAPE -> {
                onEscapePressed()
                return true
            }
            KeyEvent.KEYCODE_DPAD_UP -> {
                onCursorKey('A', modifier)
                return true
            }
            KeyEvent.KEYCODE_DPAD_DOWN -> {
                onCursorKey('B', modifier)
                return true
            }
            KeyEvent.KEYCODE_DPAD_RIGHT -> {
                onCursorKey('C', modifier)
                return true
            }
            KeyEvent.KEYCODE_DPAD_LEFT -> {
                onCursorKey('D', modifier)
                return true
            }
            KeyEvent.KEYCODE_MOVE_HOME -> {
                onCursorKey('H', modifier)
                return true
            }
            KeyEvent.KEYCODE_MOVE_END -> {
                onCursorKey('F', modifier)
                return true
            }
            KeyEvent.KEYCODE_PAGE_UP -> {
                onTextInput("\u001B[5~")
                return true
            }
            KeyEvent.KEYCODE_PAGE_DOWN -> {
                onTextInput("\u001B[6~")
                return true
            }
        }
        if (event.isCtrlPressed) {
            val rawChar = event.getUnicodeChar(0)
            if (rawChar != 0) {
                val lower = rawChar.toChar().lowercaseChar()
                val ctrlByte = when {
                    lower in 'a'..'z' -> (lower.code - 'a'.code + 1).toByte()
                    lower == '[' -> 0x1B.toByte()
                    lower == '\\' -> 0x1C.toByte()
                    lower == ']' -> 0x1D.toByte()
                    lower == ' ' || lower == '@' -> 0x00.toByte()
                    else -> null
                }
                if (ctrlByte != null) {
                    onBytesInput(byteArrayOf(ctrlByte))
                    return true
                }
            }
        }
        val unicode = event.unicodeChar
        if (unicode != 0) {
            val str = String(Character.toChars(unicode))
            if (event.isAltPressed) {
                onBytesInput(byteArrayOf(0x1B.toByte()) + str.toByteArray(Charsets.UTF_8))
            } else {
                onTextInput(str)
            }
            return true
        }
        return super.onKeyDown(keyCode, event)
    }

    override fun onKeyMultiple(keyCode: Int, repeatCount: Int, event: KeyEvent): Boolean {
        val chars = event.characters
        if (keyCode == KeyEvent.KEYCODE_UNKNOWN && chars != null) {
            onTextInput(chars)
            return true
        }
        return super.onKeyMultiple(keyCode, repeatCount, event)
    }
}
