package com.sukisu.nova.ui.screen.filemanager

import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.Locale

/**
 * Lightweight pure-Kotlin decoder for compiled Android binary XML (AXML).
 */
internal object AxmlDecoder {

    private const val RES_STRING_POOL_TYPE = 0x0001
    private const val RES_XML_TYPE = 0x0003
    private const val RES_XML_START_NAMESPACE_TYPE = 0x0100
    private const val RES_XML_END_NAMESPACE_TYPE = 0x0101
    private const val RES_XML_START_ELEMENT_TYPE = 0x0102
    private const val RES_XML_END_ELEMENT_TYPE = 0x0103
    private const val RES_XML_CDATA_TYPE = 0x0104

    private const val UTF8_FLAG = 1 shl 8

    fun isBinaryXml(bytes: ByteArray): Boolean {
        if (bytes.size < 8) return false
        val type = (bytes[0].toInt() and 0xFF) or ((bytes[1].toInt() and 0xFF) shl 8)
        return type == RES_XML_TYPE
    }

    fun decode(bytes: ByteArray): String {
        val buf = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
        val xmlType = buf.short.toInt() and 0xFFFF
        if (xmlType != RES_XML_TYPE) return bytes.toString(Charsets.UTF_8)
        val headerSize = buf.short.toInt() and 0xFFFF
        val fileSize = buf.int.coerceAtMost(bytes.size)
        buf.position(headerSize)

        var strings = emptyList<String>()
        val namespaces = linkedMapOf<String, String>()
        val pendingNamespaces = mutableListOf<Pair<String, String>>()
        val out = StringBuilder("<?xml version=\"1.0\" encoding=\"utf-8\"?>\n")
        var indent = 0

        fun appendIndent() {
            repeat(indent) { out.append("  ") }
        }

        fun strAt(idx: Int): String = if (idx in strings.indices) strings[idx] else ""

        while (buf.position() + 8 <= fileSize) {
            val chunkStart = buf.position()
            val chunkType = buf.short.toInt() and 0xFFFF
            val chunkHeaderSize = buf.short.toInt() and 0xFFFF
            val chunkSize = buf.int
            if (chunkSize < 8 || chunkStart + chunkSize > fileSize) break

            when (chunkType) {
                RES_STRING_POOL_TYPE -> {
                    strings = parseStringPool(buf, chunkStart, chunkHeaderSize)
                }
                RES_XML_START_NAMESPACE_TYPE -> {
                    buf.position(chunkStart + chunkHeaderSize)
                    val prefixIdx = buf.int
                    val uriIdx = buf.int
                    val prefix = strAt(prefixIdx)
                    val uri = strAt(uriIdx)
                    if (uri.isNotEmpty()) {
                        namespaces[uri] = prefix
                        pendingNamespaces += prefix to uri
                    }
                }
                RES_XML_END_NAMESPACE_TYPE -> {
                    // Nothing to emit.
                }
                RES_XML_START_ELEMENT_TYPE -> {
                    buf.position(chunkStart + chunkHeaderSize)
                    val nsIdx = buf.int
                    val nameIdx = buf.int
                    buf.short // attrStart
                    val attrSize = buf.short.toInt() and 0xFFFF
                    val attrCount = buf.short.toInt() and 0xFFFF
                    buf.short // idIndex
                    buf.short // classIndex
                    buf.short // styleIndex

                    val elemNs = strAt(nsIdx)
                    val elemName = qualify(namespaces[elemNs], strAt(nameIdx))
                    appendIndent()
                    out.append('<').append(elemName)

                    if (pendingNamespaces.isNotEmpty()) {
                        for ((prefix, uri) in pendingNamespaces) {
                            out.append(' ')
                            if (prefix.isEmpty()) out.append("xmlns") else out.append("xmlns:").append(prefix)
                            out.append("=\"").append(escapeXml(uri)).append('"')
                        }
                        pendingNamespaces.clear()
                    }

                    val effectiveAttrSize = if (attrSize >= 20) attrSize else 20
                    repeat(attrCount) { i ->
                        val attrPos = buf.position()
                        val aNsIdx = buf.int
                        val aNameIdx = buf.int
                        val aRawValIdx = buf.int
                        buf.short // typedValue size
                        buf.get() // res0
                        val dataType = buf.get().toInt() and 0xFF
                        val data = buf.int
                        val aName = qualify(namespaces[strAt(aNsIdx)], strAt(aNameIdx))
                        val aVal = if (aRawValIdx >= 0 && aRawValIdx < strings.size) {
                            strAt(aRawValIdx)
                        } else {
                            formatTypedValue(dataType, data, strings)
                        }
                        out.append('\n')
                        repeat(indent + 2) { out.append(' ') }
                        out.append(aName).append("=\"").append(escapeXml(aVal)).append('"')
                        val nextPos = attrPos + effectiveAttrSize
                        if (i < attrCount - 1 && nextPos <= chunkStart + chunkSize) {
                            buf.position(nextPos)
                        }
                    }
                    out.append(">\n")
                    indent++
                }
                RES_XML_END_ELEMENT_TYPE -> {
                    buf.position(chunkStart + chunkHeaderSize)
                    val nsIdx = buf.int
                    val nameIdx = buf.int
                    indent = (indent - 1).coerceAtLeast(0)
                    appendIndent()
                    val elemName = qualify(namespaces[strAt(nsIdx)], strAt(nameIdx))
                    out.append("</").append(elemName).append(">\n")
                }
                RES_XML_CDATA_TYPE -> {
                    buf.position(chunkStart + chunkHeaderSize)
                    val dataIdx = buf.int
                    val text = strAt(dataIdx)
                    if (text.isNotEmpty()) {
                        appendIndent()
                        out.append(escapeXml(text)).append('\n')
                    }
                }
            }
            buf.position(chunkStart + chunkSize)
        }
        return out.toString()
    }

    private fun parseStringPool(buf: ByteBuffer, chunkStart: Int, headerSize: Int): List<String> {
        val stringCount = buf.int
        buf.int // styleCount
        val flags = buf.int
        val stringsStart = buf.int
        buf.int // stylesStart
        val isUtf8 = (flags and UTF8_FLAG) != 0

        buf.position(chunkStart + headerSize)
        val offsets = IntArray(stringCount) { buf.int }
        val poolBase = chunkStart + stringsStart
        val bytes = buf.array()
        val result = ArrayList<String>(stringCount)

        for (i in 0 until stringCount) {
            val pos = poolBase + offsets[i]
            if (pos < 0 || pos >= bytes.size) {
                result += ""
                continue
            }
            result += if (isUtf8) {
                var p = pos
                // Skip UTF-16 char length
                val u16 = bytes[p].toInt() and 0xFF
                p += if (u16 and 0x80 != 0) 2 else 1
                // Read UTF-8 byte length
                var byteLen = bytes[p].toInt() and 0xFF
                p++
                if (byteLen and 0x80 != 0) {
                    byteLen = ((byteLen and 0x7F) shl 8) or (bytes[p].toInt() and 0xFF)
                    p++
                }
                val end = (p + byteLen).coerceAtMost(bytes.size)
                String(bytes, p, (end - p).coerceAtLeast(0), Charsets.UTF_8)
            } else {
                var p = pos
                var charLen = (bytes[p].toInt() and 0xFF) or ((bytes[p + 1].toInt() and 0xFF) shl 8)
                p += 2
                if (charLen and 0x8000 != 0) {
                    val low = (bytes[p].toInt() and 0xFF) or ((bytes[p + 1].toInt() and 0xFF) shl 8)
                    charLen = ((charLen and 0x7FFF) shl 16) or low
                    p += 2
                }
                val byteLen = charLen * 2
                val end = (p + byteLen).coerceAtMost(bytes.size)
                String(bytes, p, (end - p).coerceAtLeast(0), Charsets.UTF_16LE)
            }
        }
        return result
    }

    private fun qualify(prefix: String?, name: String): String =
        if (!prefix.isNullOrEmpty()) "$prefix:$name" else name

    private fun escapeXml(s: String): String = s
        .replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
        .replace("\"", "&quot;")

    private fun formatTypedValue(type: Int, data: Int, strings: List<String>): String = when (type) {
        0x01 -> String.format(Locale.ROOT, "@0x%08x", data) // reference
        0x02 -> String.format(Locale.ROOT, "?0x%08x", data) // attribute
        0x03 -> if (data in strings.indices) strings[data] else ""
        0x04 -> java.lang.Float.intBitsToFloat(data).toString()
        0x05 -> formatComplex(data, false)
        0x06 -> formatComplex(data, true)
        0x10 -> data.toString()
        0x11 -> String.format(Locale.ROOT, "0x%x", data)
        0x12 -> (data != 0).toString()
        0x1C, 0x1D, 0x1E, 0x1F -> String.format(Locale.ROOT, "#%08x", data)
        else -> String.format(Locale.ROOT, "0x%x", data)
    }

    private fun formatComplex(data: Int, isFraction: Boolean): String {
        val mantissa = data shr 8
        val radix = (data shr 4) and 0x3
        val mult = when (radix) {
            0 -> 1f
            1 -> 1f / 128f
            2 -> 1f / 32768f
            else -> 1f / 8388608f
        }
        val value = mantissa * mult * (if (isFraction) 100f else 1f)
        val unit = if (isFraction) {
            if ((data and 0xF) == 1) "%p" else "%"
        } else {
            when (data and 0xF) {
                0 -> "px"
                1 -> "dp"
                2 -> "sp"
                3 -> "pt"
                4 -> "in"
                5 -> "mm"
                else -> ""
            }
        }
        return String.format(Locale.ROOT, "%.2f%s", value, unit)
    }
}
