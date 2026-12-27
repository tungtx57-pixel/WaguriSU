package com.sukisu.nova.ui.screen.terminal

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.font.FontWeight

private val ANSI_OSC_REGEX = Regex("\u001B\\][^\u0007\u001B]*(?:\u0007|\u001B\\\\)")
private val ANSI_CSI_REGEX = Regex("\u001B\\[([0-9;?]*)([a-zA-Z])")

private fun ansiStandardColor(code: Int): Color? = when (code) {
    30 -> Color(0xFF484F58)
    31 -> Color(0xFFFF7B72)
    32 -> Color(0xFF3FB950)
    33 -> Color(0xFFD29922)
    34 -> Color(0xFF58A6FF)
    35 -> Color(0xFFBC8CFF)
    36 -> Color(0xFF39C5CF)
    37 -> Color(0xFFD0D7DE)
    90 -> Color(0xFF6E7681)
    91 -> Color(0xFFFFA198)
    92 -> Color(0xFF56D364)
    93 -> Color(0xFFE3B341)
    94 -> Color(0xFF79C0FF)
    95 -> Color(0xFFD2A8FF)
    96 -> Color(0xFF56D4DD)
    97 -> Color(0xFFF0F6FC)
    else -> null
}

fun stripAnsi(input: String): String {
    if (!input.contains('\u001B') && !input.contains('\r')) return input
    return input
        .replace(ANSI_OSC_REGEX, "")
        .replace(ANSI_CSI_REGEX, "")
        .replace("\r", "")
}

fun parseAnsiToAnnotatedString(
    input: String,
    defaultColor: Color,
): AnnotatedString {
    val sanitized = input
        .replace(ANSI_OSC_REGEX, "")
        .replace("\r", "")
    if (!sanitized.contains('\u001B')) {
        return AnnotatedString(sanitized)
    }

    val builder = AnnotatedString.Builder()
    var currentColor = defaultColor
    var isBold = false
    var isDim = false
    var lastIndex = 0

    fun activeStyle(): SpanStyle? {
        val effectiveColor = if (isDim) currentColor.copy(alpha = 0.68f) else currentColor
        return if (effectiveColor == defaultColor && !isBold && !isDim) {
            null
        } else {
            SpanStyle(
                color = effectiveColor,
                fontWeight = if (isBold) FontWeight.Bold else null,
            )
        }
    }

    fun appendSegment(segment: String) {
        if (segment.isEmpty()) return
        val style = activeStyle()
        if (style != null) {
            val start = builder.length
            builder.append(segment)
            builder.addStyle(style, start, builder.length)
        } else {
            builder.append(segment)
        }
    }

    for (match in ANSI_CSI_REGEX.findAll(sanitized)) {
        if (match.range.first > lastIndex) {
            appendSegment(sanitized.substring(lastIndex, match.range.first))
        }
        val paramsRaw = match.groupValues[1]
        val finalChar = match.groupValues[2]
        if (finalChar == "m") {
            val codes = if (paramsRaw.isEmpty()) {
                listOf(0)
            } else {
                paramsRaw.split(';').map { it.toIntOrNull() ?: 0 }
            }
            for (code in codes) {
                when (code) {
                    0 -> {
                        currentColor = defaultColor
                        isBold = false
                        isDim = false
                    }
                    1 -> isBold = true
                    2 -> isDim = true
                    22 -> {
                        isBold = false
                        isDim = false
                    }
                    39 -> currentColor = defaultColor
                    in 30..37, in 90..97 -> {
                        ansiStandardColor(code)?.let { currentColor = it }
                    }
                }
            }
        }
        lastIndex = match.range.last + 1
    }

    if (lastIndex < sanitized.length) {
        appendSegment(sanitized.substring(lastIndex))
    }

    return builder.toAnnotatedString()
}
