package com.sukisu.nova.ui.screen.filemanager

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.font.FontStyle
import java.util.Locale

enum class SyntaxTokenType {
    KEYWORD,
    STRING,
    NUMBER,
    COMMENT,
    KEY_ATTR,
    VARIABLE,
    TYPE_TAG,
    BOOLEAN_NULL,
    OPERATOR,
    CONTROL_CHAR,
}

data class SyntaxSpan(
    val start: Int,
    val end: Int,
    val type: SyntaxTokenType,
)

/**
 * Fast linear O(N) multi-language syntax highlighter modeled on MT Manager's dark color palette.
 * Safe against catastrophic backtracking on large or obfuscated single-line files.
 */
object EditorSyntaxHighlighter {

    object SyntaxPalette {
        val PlainText = Color(0xFFD0D5DC)
        val KeyAttr = Color(0xFFC8B94B)     // Olive-gold (JSON keys, XML attrs, property keys)
        val StringVal = Color(0xFF6A8759)   // Sage green
        val NumberVal = Color(0xFF6897BB)   // Sky blue
        val Keyword = Color(0xFFCC7832)     // Warm orange (keywords, true/false/null)
        val Comment = Color(0xFF808080)     // Muted gray italic
        val Variable = Color(0xFF9876AA)    // Lavender purple ($VAR, @Annotation)
        val TypeTag = Color(0xFFE8BF6A)     // Warm gold (XML tags, types)
        val Operator = Color(0xFFA9B7C6)
        val ControlChar = Color(0xFFFF6B68)
        val MatchBg = Color(0x665B6B16)
        val ActiveMatchBg = Color(0xAAFF9800)
    }

    private val SHELL_KEYWORDS = setOf(
        "if", "then", "else", "elif", "fi", "for", "while", "until", "do", "done", "case", "esac",
        "in", "function", "select", "return", "exit", "export", "local", "readonly", "unset",
        "echo", "printf", "read", "eval", "exec", "source", "set", "shift", "trap", "test", "true", "false",
        "service", "on", "import", "mkdir", "chown", "chmod", "mount", "start", "stop", "class", "user", "group",
    )

    private val KOTLIN_JAVA_KEYWORDS = setOf(
        "package", "import", "class", "interface", "object", "fun", "val", "var", "const", "data", "sealed",
        "enum", "open", "override", "private", "protected", "public", "internal", "abstract", "final",
        "companion", "if", "else", "when", "for", "while", "do", "return", "break", "continue", "throw",
        "try", "catch", "finally", "null", "true", "false", "this", "super", "is", "as", "in", "suspend",
        "inline", "void", "static", "new", "extends", "implements", "boolean", "int", "long", "float", "double",
    )

    private val C_CPP_KEYWORDS = setOf(
        "include", "define", "ifdef", "ifndef", "endif", "pragma", "struct", "union", "enum", "typedef",
        "const", "static", "extern", "volatile", "inline", "return", "if", "else", "for", "while", "do",
        "switch", "case", "default", "break", "continue", "goto", "sizeof", "void", "char", "short", "int",
        "long", "float", "double", "unsigned", "signed", "bool", "true", "false", "nullptr", "NULL",
        "fn", "let", "mut", "pub", "use", "mod", "impl", "trait", "match", "where", "async", "await",
    )

    private val JS_KEYWORDS = setOf(
        "const", "let", "var", "function", "return", "if", "else", "for", "while", "do", "switch", "case",
        "default", "break", "continue", "try", "catch", "finally", "throw", "new", "this", "class", "extends",
        "import", "export", "from", "async", "await", "yield", "typeof", "instanceof", "in", "of",
        "true", "false", "null", "undefined", "interface", "type", "enum", "readonly",
    )

    private val PYTHON_KEYWORDS = setOf(
        "def", "class", "return", "if", "elif", "else", "for", "while", "break", "continue", "pass",
        "import", "from", "as", "with", "try", "except", "finally", "raise", "lambda", "yield", "global",
        "nonlocal", "and", "or", "not", "in", "is", "True", "False", "None", "async", "await", "self",
    )

    private val SQL_KEYWORDS = setOf(
        "SELECT", "FROM", "WHERE", "INSERT", "INTO", "VALUES", "UPDATE", "SET", "DELETE", "CREATE", "TABLE",
        "DROP", "ALTER", "INDEX", "JOIN", "INNER", "LEFT", "RIGHT", "ON", "AND", "OR", "NOT", "NULL", "IS",
        "IN", "LIKE", "ORDER", "BY", "GROUP", "HAVING", "LIMIT", "OFFSET", "AS", "DISTINCT", "COUNT", "PRIMARY", "KEY",
        "select", "from", "where", "insert", "into", "values", "update", "set", "delete", "create", "table",
        "drop", "alter", "index", "join", "inner", "left", "right", "on", "and", "or", "not", "null", "is",
        "in", "like", "order", "by", "group", "having", "limit", "offset", "as", "distinct", "count", "primary", "key",
    )

    private val JSON_LITERALS = setOf("true", "false", "null")

    fun detectSyntax(fileName: String, firstLine: String = ""): EditorSyntaxMode {
        val lower = fileName.lowercase(Locale.ROOT)
        val ext = lower.substringAfterLast('.', "")
        val byExt = when (ext) {
            "sh", "bash", "zsh", "ash", "rc", "mksh" -> EditorSyntaxMode.SHELL
            "json", "jsonc", "geojson" -> EditorSyntaxMode.JSON
            "xml", "html", "htm", "svg", "xhtml", "axml", "plist" -> EditorSyntaxMode.XML
            "prop", "properties", "ini", "conf", "cfg", "env", "toml", "fstab" -> EditorSyntaxMode.PROPERTIES
            "kt", "kts", "java", "gradle", "groovy", "smali" -> EditorSyntaxMode.KOTLIN_JAVA
            "c", "h", "cpp", "hpp", "cc", "cxx", "rs", "go" -> EditorSyntaxMode.C_CPP
            "js", "mjs", "cjs", "ts", "tsx", "jsx", "css", "scss" -> EditorSyntaxMode.JAVASCRIPT
            "py", "pyw" -> EditorSyntaxMode.PYTHON
            "yml", "yaml" -> EditorSyntaxMode.YAML
            "md", "markdown" -> EditorSyntaxMode.MARKDOWN
            "sql" -> EditorSyntaxMode.SQL
            "diff", "patch" -> EditorSyntaxMode.DIFF
            else -> null
        }
        if (byExt != null) return byExt
        val trimFirst = firstLine.trimStart()
        return when {
            trimFirst.startsWith("#!") -> EditorSyntaxMode.SHELL
            trimFirst.startsWith("<?xml") || trimFirst.startsWith("<!DOCTYPE") || trimFirst.startsWith("<manifest") -> EditorSyntaxMode.XML
            trimFirst.startsWith("{") || trimFirst.startsWith("[") -> EditorSyntaxMode.JSON
            trimFirst.startsWith("diff --git") || trimFirst.startsWith("--- ") -> EditorSyntaxMode.DIFF
            lower in setOf("build.prop", "module.prop", "hosts", "makefile") -> EditorSyntaxMode.PROPERTIES
            else -> EditorSyntaxMode.NONE
        }
    }

    fun completionKeywords(mode: EditorSyntaxMode): Set<String> = when (mode) {
        EditorSyntaxMode.SHELL -> SHELL_KEYWORDS
        EditorSyntaxMode.KOTLIN_JAVA -> KOTLIN_JAVA_KEYWORDS
        EditorSyntaxMode.C_CPP -> C_CPP_KEYWORDS
        EditorSyntaxMode.JAVASCRIPT -> JS_KEYWORDS
        EditorSyntaxMode.PYTHON -> PYTHON_KEYWORDS
        EditorSyntaxMode.SQL -> SQL_KEYWORDS.filter { it[0].isLowerCase() }.toSet()
        EditorSyntaxMode.JSON -> JSON_LITERALS
        else -> emptySet()
    }

    fun tokenize(text: String, mode: EditorSyntaxMode): List<SyntaxSpan> {
        if (text.isEmpty() || mode == EditorSyntaxMode.NONE || mode == EditorSyntaxMode.AUTO) {
            return emptyList()
        }
        val spans = ArrayList<SyntaxSpan>(minOf(text.length / 8 + 4, 8_192))
        when (mode) {
            EditorSyntaxMode.JSON -> tokenizeJson(text, spans)
            EditorSyntaxMode.SHELL -> tokenizeShell(text, spans)
            EditorSyntaxMode.XML -> tokenizeXml(text, spans)
            EditorSyntaxMode.PROPERTIES, EditorSyntaxMode.YAML -> tokenizePropsOrYaml(text, spans, isYaml = mode == EditorSyntaxMode.YAML)
            EditorSyntaxMode.DIFF -> tokenizeDiff(text, spans)
            EditorSyntaxMode.MARKDOWN -> tokenizeMarkdown(text, spans)
            EditorSyntaxMode.PYTHON -> tokenizeCLike(text, spans, PYTHON_KEYWORDS, hashComments = true, slashComments = false, annotations = true)
            EditorSyntaxMode.SQL -> tokenizeSql(text, spans)
            EditorSyntaxMode.KOTLIN_JAVA -> tokenizeCLike(text, spans, KOTLIN_JAVA_KEYWORDS, hashComments = false, slashComments = true, annotations = true)
            EditorSyntaxMode.C_CPP -> tokenizeCLike(text, spans, C_CPP_KEYWORDS, hashComments = true, slashComments = true, annotations = false)
            EditorSyntaxMode.JAVASCRIPT -> tokenizeCLike(text, spans, JS_KEYWORDS, hashComments = false, slashComments = true, annotations = true)
            EditorSyntaxMode.AUTO, EditorSyntaxMode.NONE -> Unit
        }
        return spans
    }

    fun highlightToAnnotatedString(
        text: String,
        mode: EditorSyntaxMode,
        syntaxEnabled: Boolean,
        showAsciiControls: Boolean = false,
        showUnicodeControls: Boolean = false,
        matches: List<IntRange> = emptyList(),
        activeMatchRange: IntRange? = null,
    ): AnnotatedString {
        if (text.isEmpty()) return AnnotatedString("")
        val builder = AnnotatedString.Builder(text)
        if (syntaxEnabled && mode != EditorSyntaxMode.NONE && mode != EditorSyntaxMode.AUTO) {
            val tokens = tokenize(text, mode)
            for (span in tokens) {
                if (span.start < 0 || span.end > text.length || span.start >= span.end) continue
                val style = when (span.type) {
                    SyntaxTokenType.KEY_ATTR -> SpanStyle(color = SyntaxPalette.KeyAttr)
                    SyntaxTokenType.STRING -> SpanStyle(color = SyntaxPalette.StringVal)
                    SyntaxTokenType.NUMBER -> SpanStyle(color = SyntaxPalette.NumberVal)
                    SyntaxTokenType.KEYWORD, SyntaxTokenType.BOOLEAN_NULL -> SpanStyle(color = SyntaxPalette.Keyword)
                    SyntaxTokenType.COMMENT -> SpanStyle(color = SyntaxPalette.Comment, fontStyle = FontStyle.Italic)
                    SyntaxTokenType.VARIABLE -> SpanStyle(color = SyntaxPalette.Variable)
                    SyntaxTokenType.TYPE_TAG -> SpanStyle(color = SyntaxPalette.TypeTag)
                    SyntaxTokenType.OPERATOR -> SpanStyle(color = SyntaxPalette.Operator)
                    SyntaxTokenType.CONTROL_CHAR -> SpanStyle(color = SyntaxPalette.ControlChar, background = Color(0x44FF5252))
                }
                builder.addStyle(style, span.start, span.end)
            }
        }
        if (showAsciiControls || showUnicodeControls) {
            for (i in text.indices) {
                val c = text[i]
                if ((showAsciiControls && isAsciiControl(c)) || (showUnicodeControls && isUnicodeControl(c))) {
                    builder.addStyle(
                        SpanStyle(color = SyntaxPalette.ControlChar, background = Color(0x44FF5252)),
                        i,
                        i + 1,
                    )
                }
            }
        }
        for (r in matches) {
            val s = r.first.coerceIn(0, text.length)
            val e = (r.last + 1).coerceIn(s, text.length)
            if (e > s) {
                builder.addStyle(SpanStyle(background = SyntaxPalette.MatchBg), s, e)
            }
        }
        if (activeMatchRange != null) {
            val s = activeMatchRange.first.coerceIn(0, text.length)
            val e = (activeMatchRange.last + 1).coerceIn(s, text.length)
            if (e > s) {
                builder.addStyle(SpanStyle(background = SyntaxPalette.ActiveMatchBg, color = Color.Black), s, e)
            }
        }
        return builder.toAnnotatedString()
    }

    fun isAsciiControl(c: Char): Boolean {
        val code = c.code
        return (code in 0..8) || code == 11 || code == 12 || (code in 14..31) || code == 127
    }

    fun isUnicodeControl(c: Char): Boolean {
        val code = c.code
        return code == 0x00A0 ||
            code in 0x200B..0x200F ||
            code in 0x202A..0x202E ||
            code == 0x2060 ||
            code == 0xFEFF
    }

    fun controlCharLabel(c: Char): String? = when (c.code) {
        0x00 -> "NUL"
        0x07 -> "BEL"
        0x08 -> "BS"
        0x0B -> "VT"
        0x0C -> "FF"
        0x1B -> "ESC"
        0x7F -> "DEL"
        0x00A0 -> "NBSP"
        0x200B -> "ZWSP"
        0x200C -> "ZWNJ"
        0x200D -> "ZWJ"
        0x200E -> "LRM"
        0x200F -> "RLM"
        0x2060 -> "WJ"
        0xFEFF -> "BOM"
        else -> null
    }

    private fun tokenizeJson(text: String, out: MutableList<SyntaxSpan>) {
        val n = text.length
        var i = 0
        while (i < n) {
            val c = text[i]
            when {
                c == '"' -> {
                    val start = i
                    i = scanQuotedString(text, i, '"')
                    var p = i
                    while (p < n && text[p].isWhitespace()) p++
                    val isKey = p < n && text[p] == ':'
                    out.add(SyntaxSpan(start, i, if (isKey) SyntaxTokenType.KEY_ATTR else SyntaxTokenType.STRING))
                }
                c == '/' && i + 1 < n && text[i + 1] == '/' -> {
                    val start = i
                    i = text.indexOf('\n', i + 2).let { if (it < 0) n else it }
                    out.add(SyntaxSpan(start, i, SyntaxTokenType.COMMENT))
                }
                c == '-' || c in '0'..'9' -> {
                    val start = i
                    i = scanNumber(text, i)
                    if (i > start) out.add(SyntaxSpan(start, i, SyntaxTokenType.NUMBER)) else i++
                }
                c.isLetter() -> {
                    val start = i
                    while (i < n && text[i].isLetter()) i++
                    val word = text.substring(start, i)
                    if (word in JSON_LITERALS) {
                        out.add(SyntaxSpan(start, i, SyntaxTokenType.BOOLEAN_NULL))
                    }
                }
                else -> i++
            }
        }
    }

    private fun tokenizeShell(text: String, out: MutableList<SyntaxSpan>) {
        val n = text.length
        var i = 0
        while (i < n) {
            val c = text[i]
            when {
                c == '#' -> {
                    val prev = if (i > 0) text[i - 1] else '\n'
                    if (prev == '\n' || prev == ' ' || prev == '\t' || prev == ';') {
                        val start = i
                        i = text.indexOf('\n', i).let { if (it < 0) n else it }
                        out.add(SyntaxSpan(start, i, SyntaxTokenType.COMMENT))
                    } else {
                        i++
                    }
                }
                c == '"' || c == '\'' -> {
                    val start = i
                    i = scanQuotedString(text, i, c)
                    out.add(SyntaxSpan(start, i, SyntaxTokenType.STRING))
                }
                c == '$' -> {
                    val start = i
                    i++
                    if (i < n && text[i] == '{') {
                        val close = text.indexOf('}', i + 1)
                        i = if (close < 0) n else close + 1
                    } else if (i < n && (text[i].isLetter() || text[i] == '_')) {
                        while (i < n && (text[i].isLetterOrDigit() || text[i] == '_')) i++
                    } else if (i < n && (text[i].isDigit() || text[i] in "?@#$!*-")) {
                        i++
                    }
                    if (i > start + 1) out.add(SyntaxSpan(start, i, SyntaxTokenType.VARIABLE))
                }
                c.isLetter() || c == '_' -> {
                    val start = i
                    while (i < n && (text[i].isLetterOrDigit() || text[i] == '_')) i++
                    val word = text.substring(start, i)
                    if (i < n && text[i] == '=') {
                        out.add(SyntaxSpan(start, i, SyntaxTokenType.KEY_ATTR))
                    } else if (word in SHELL_KEYWORDS) {
                        out.add(SyntaxSpan(start, i, SyntaxTokenType.KEYWORD))
                    }
                }
                c in '0'..'9' -> {
                    val start = i
                    i = scanNumber(text, i)
                    out.add(SyntaxSpan(start, i, SyntaxTokenType.NUMBER))
                }
                else -> i++
            }
        }
    }

    private fun tokenizeXml(text: String, out: MutableList<SyntaxSpan>) {
        val n = text.length
        var i = 0
        while (i < n) {
            if (text[i] == '<') {
                if (text.startsWith("<!--", i)) {
                    val end = text.indexOf("-->", i + 4).let { if (it < 0) n else it + 3 }
                    out.add(SyntaxSpan(i, end, SyntaxTokenType.COMMENT))
                    i = end
                    continue
                }
                val start = i
                i++
                if (i < n && (text[i] == '/' || text[i] == '?' || text[i] == '!')) i++
                val tagStart = i
                while (i < n && (text[i].isLetterOrDigit() || text[i] in ":_.-")) i++
                if (i > tagStart) out.add(SyntaxSpan(start, i, SyntaxTokenType.TYPE_TAG))
                while (i < n && text[i] != '>') {
                    when {
                        text[i] == '"' || text[i] == '\'' -> {
                            val s = i
                            i = scanQuotedString(text, i, text[i])
                            out.add(SyntaxSpan(s, i, SyntaxTokenType.STRING))
                        }
                        text[i].isLetter() || text[i] == '_' -> {
                            val a = i
                            while (i < n && (text[i].isLetterOrDigit() || text[i] in ":_.-")) i++
                            out.add(SyntaxSpan(a, i, SyntaxTokenType.KEY_ATTR))
                        }
                        else -> i++
                    }
                }
                if (i < n && text[i] == '>') {
                    out.add(SyntaxSpan(i, i + 1, SyntaxTokenType.TYPE_TAG))
                    i++
                }
            } else {
                i++
            }
        }
    }

    private fun tokenizePropsOrYaml(text: String, out: MutableList<SyntaxSpan>, isYaml: Boolean) {
        val n = text.length
        var lineStart = 0
        val sep = if (isYaml) ':' else '='
        while (lineStart < n) {
            val lineEnd = text.indexOf('\n', lineStart).let { if (it < 0) n else it }
            var i = lineStart
            while (i < lineEnd && (text[i] == ' ' || text[i] == '\t')) i++
            if (i < lineEnd) {
                val first = text[i]
                when {
                    first == '#' || (!isYaml && first == ';') ->
                        out.add(SyntaxSpan(i, lineEnd, SyntaxTokenType.COMMENT))
                    first == '[' && !isYaml ->
                        out.add(SyntaxSpan(i, lineEnd, SyntaxTokenType.TYPE_TAG))
                    else -> {
                        val eq = text.indexOf(sep, i).takeIf { it in (i + 1) until lineEnd }
                        if (eq != null) {
                            out.add(SyntaxSpan(i, eq, SyntaxTokenType.KEY_ATTR))
                            val valStart = eq + 1
                            var vs = valStart
                            while (vs < lineEnd && text[vs] == ' ') vs++
                            val value = text.substring(vs, lineEnd).trim()
                            when {
                                value == "true" || value == "false" || value == "null" ->
                                    out.add(SyntaxSpan(vs, lineEnd, SyntaxTokenType.BOOLEAN_NULL))
                                value.startsWith('"') || value.startsWith('\'') ->
                                    out.add(SyntaxSpan(vs, lineEnd, SyntaxTokenType.STRING))
                                value.isNotEmpty() && value.all { it.isDigit() || it == '.' || it == '-' } ->
                                    out.add(SyntaxSpan(vs, lineEnd, SyntaxTokenType.NUMBER))
                                else -> if (vs < lineEnd) out.add(SyntaxSpan(vs, lineEnd, SyntaxTokenType.STRING))
                            }
                        }
                    }
                }
            }
            lineStart = lineEnd + 1
        }
    }

    private fun tokenizeDiff(text: String, out: MutableList<SyntaxSpan>) {
        val n = text.length
        var lineStart = 0
        while (lineStart < n) {
            val lineEnd = text.indexOf('\n', lineStart).let { if (it < 0) n else it }
            if (lineEnd > lineStart) {
                when (text[lineStart]) {
                    '+' -> out.add(SyntaxSpan(lineStart, lineEnd, SyntaxTokenType.STRING))
                    '-' -> out.add(SyntaxSpan(lineStart, lineEnd, SyntaxTokenType.CONTROL_CHAR))
                    '@' -> out.add(SyntaxSpan(lineStart, lineEnd, SyntaxTokenType.VARIABLE))
                    'd', 'i' -> if (text.startsWith("diff ", lineStart) || text.startsWith("index ", lineStart)) {
                        out.add(SyntaxSpan(lineStart, lineEnd, SyntaxTokenType.NUMBER))
                    }
                }
            }
            lineStart = lineEnd + 1
        }
    }

    private fun tokenizeMarkdown(text: String, out: MutableList<SyntaxSpan>) {
        val n = text.length
        var lineStart = 0
        while (lineStart < n) {
            val lineEnd = text.indexOf('\n', lineStart).let { if (it < 0) n else it }
            if (lineEnd > lineStart) {
                val c = text[lineStart]
                when {
                    c == '#' -> out.add(SyntaxSpan(lineStart, lineEnd, SyntaxTokenType.TYPE_TAG))
                    c == '>' -> out.add(SyntaxSpan(lineStart, lineEnd, SyntaxTokenType.COMMENT))
                    text.startsWith("```", lineStart) -> out.add(SyntaxSpan(lineStart, lineEnd, SyntaxTokenType.VARIABLE))
                    else -> {
                        var i = lineStart
                        while (i < lineEnd) {
                            if (text[i] == '`') {
                                val close = text.indexOf('`', i + 1)
                                if (close in (i + 1) until lineEnd) {
                                    out.add(SyntaxSpan(i, close + 1, SyntaxTokenType.STRING))
                                    i = close + 1
                                    continue
                                }
                            }
                            i++
                        }
                    }
                }
            }
            lineStart = lineEnd + 1
        }
    }

    private fun tokenizeSql(text: String, out: MutableList<SyntaxSpan>) {
        val n = text.length
        var i = 0
        while (i < n) {
            val c = text[i]
            when {
                c == '-' && i + 1 < n && text[i + 1] == '-' -> {
                    val start = i
                    i = text.indexOf('\n', i + 2).let { if (it < 0) n else it }
                    out.add(SyntaxSpan(start, i, SyntaxTokenType.COMMENT))
                }
                c == '\'' || c == '"' -> {
                    val start = i
                    i = scanQuotedString(text, i, c)
                    out.add(SyntaxSpan(start, i, SyntaxTokenType.STRING))
                }
                c.isDigit() -> {
                    val start = i
                    i = scanNumber(text, i)
                    out.add(SyntaxSpan(start, i, SyntaxTokenType.NUMBER))
                }
                c.isLetter() || c == '_' -> {
                    val start = i
                    while (i < n && (text[i].isLetterOrDigit() || text[i] == '_')) i++
                    if (text.substring(start, i) in SQL_KEYWORDS) {
                        out.add(SyntaxSpan(start, i, SyntaxTokenType.KEYWORD))
                    }
                }
                else -> i++
            }
        }
    }

    private fun tokenizeCLike(
        text: String,
        out: MutableList<SyntaxSpan>,
        keywords: Set<String>,
        hashComments: Boolean,
        slashComments: Boolean,
        annotations: Boolean,
    ) {
        val n = text.length
        var i = 0
        while (i < n) {
            val c = text[i]
            when {
                slashComments && c == '/' && i + 1 < n && text[i + 1] == '/' -> {
                    val start = i
                    i = text.indexOf('\n', i + 2).let { if (it < 0) n else it }
                    out.add(SyntaxSpan(start, i, SyntaxTokenType.COMMENT))
                }
                slashComments && c == '/' && i + 1 < n && text[i + 1] == '*' -> {
                    val start = i
                    val close = text.indexOf("*/", i + 2)
                    i = if (close < 0) n else close + 2
                    out.add(SyntaxSpan(start, i, SyntaxTokenType.COMMENT))
                }
                hashComments && c == '#' -> {
                    val start = i
                    i = text.indexOf('\n', i).let { if (it < 0) n else it }
                    out.add(SyntaxSpan(start, i, if (slashComments) SyntaxTokenType.TYPE_TAG else SyntaxTokenType.COMMENT))
                }
                c == '"' || c == '\'' -> {
                    val start = i
                    i = scanQuotedString(text, i, c)
                    out.add(SyntaxSpan(start, i, SyntaxTokenType.STRING))
                }
                annotations && c == '@' && i + 1 < n && text[i + 1].isLetter() -> {
                    val start = i
                    i++
                    while (i < n && (text[i].isLetterOrDigit() || text[i] == '_')) i++
                    out.add(SyntaxSpan(start, i, SyntaxTokenType.VARIABLE))
                }
                c.isDigit() -> {
                    val start = i
                    i = scanNumber(text, i)
                    out.add(SyntaxSpan(start, i, SyntaxTokenType.NUMBER))
                }
                c.isLetter() || c == '_' -> {
                    val start = i
                    while (i < n && (text[i].isLetterOrDigit() || text[i] == '_')) i++
                    val word = text.substring(start, i)
                    if (word in keywords) {
                        out.add(SyntaxSpan(start, i, SyntaxTokenType.KEYWORD))
                    } else if (word[0].isUpperCase() && word.any { it.isLowerCase() }) {
                        out.add(SyntaxSpan(start, i, SyntaxTokenType.TYPE_TAG))
                    }
                }
                else -> i++
            }
        }
    }

    private fun scanQuotedString(text: String, start: Int, quote: Char): Int {
        val n = text.length
        var i = start + 1
        while (i < n) {
            val c = text[i]
            if (c == '\\') {
                i += 2
                continue
            }
            if (c == quote) return i + 1
            if (c == '\n') return i
            i++
        }
        return n
    }

    private fun scanNumber(text: String, start: Int): Int {
        val n = text.length
        var i = start
        if (text[i] == '-') {
            if (i + 1 >= n || !text[i + 1].isDigit()) return start
            i++
        }
        if (i + 1 < n && text[i] == '0' && (text[i + 1] == 'x' || text[i + 1] == 'X')) {
            i += 2
            while (i < n && (text[i].isDigit() || text[i] in 'a'..'f' || text[i] in 'A'..'F' || text[i] == '_')) i++
            return i
        }
        while (i < n && (text[i].isDigit() || text[i] == '.' || text[i] == '_')) i++
        if (i < n && (text[i] == 'e' || text[i] == 'E')) {
            i++
            if (i < n && (text[i] == '+' || text[i] == '-')) i++
            while (i < n && text[i].isDigit()) i++
        }
        if (i < n && text[i] in "fFlLdDuU") i++
        return i
    }
}
