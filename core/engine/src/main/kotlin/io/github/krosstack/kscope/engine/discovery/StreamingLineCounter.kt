package io.github.krosstack.kscope.engine.discovery

import java.nio.ByteOrder
import java.util.HexFormat

/**
 * NUL marks untagged content as binary, including UTF-16 without a BOM. Marked UTF-16 and UTF-32 count U+000A
 * code units, excluding the mark. A final unterminated line counts; empty and UTF-16/UTF-32 BOM-only content
 * has no lines.
 */
internal class StreamingLineCounter {
    private val prefix = ByteArray(MAX_MARK_BYTES)
    private var prefixLength = 0
    private var encoding: Encoding? = null
    private var isBinary = false
    private var unit = 0
    private var unitLength = 0
    private var lastUnit = NEWLINE
    private var newlines = 0

    fun accept(buffer: ByteArray, length: Int) {
        var offset = 0
        while (encoding == null && offset < length) {
            prefix[prefixLength++] = buffer[offset++]
            if (prefixLength == prefix.size) selectEncoding()
        }
        val selected = encoding ?: return
        if (selected == Encoding.PLAIN) {
            acceptPlain(buffer, offset, length)
        } else {
            acceptWide(buffer, offset, length, selected)
        }
    }

    fun count(): Int {
        if (encoding == null) selectEncoding()
        if (isBinary) return 0
        val tail = if (unitLength > 0 || lastUnit != NEWLINE) 1 else 0
        return newlines + tail
    }

    private fun selectEncoding() {
        val selected = Encoding.entries.first { it.matches(prefix, prefixLength) }
        encoding = selected
        if (selected == Encoding.PLAIN) {
            acceptPlain(prefix, 0, prefixLength)
        } else {
            acceptWide(prefix, selected.marker.size, prefixLength, selected)
        }
    }

    private fun acceptPlain(buffer: ByteArray, from: Int, to: Int) {
        if (from >= to) return
        var found = newlines
        var nul = isBinary
        for (index in from until to) {
            val byte = buffer[index].toInt()
            when (byte) {
                NEWLINE -> found++
                0 -> nul = true
            }
        }
        newlines = found
        isBinary = nul
        lastUnit = buffer[to - 1].toInt()
    }

    private fun acceptWide(buffer: ByteArray, from: Int, to: Int, selected: Encoding) {
        for (index in from until to) acceptByte(buffer[index], selected)
    }

    private fun acceptByte(byte: Byte, selected: Encoding) {
        val value = byte.toInt() and BYTE_MASK
        unit = if (selected.order == ByteOrder.LITTLE_ENDIAN) {
            unit or (value shl (unitLength * BITS_PER_BYTE))
        } else {
            (unit shl BITS_PER_BYTE) or value
        }
        unitLength++
        if (unitLength == selected.unitBytes) {
            if (unit == NEWLINE) newlines++
            lastUnit = unit
            unit = 0
            unitLength = 0
        }
    }

    private enum class Encoding(mark: String, val unitBytes: Int, val order: ByteOrder) {
        UTF32_LE("fffe0000", UTF32_UNIT_BYTES, ByteOrder.LITTLE_ENDIAN),
        UTF32_BE("0000feff", UTF32_UNIT_BYTES, ByteOrder.BIG_ENDIAN),
        UTF16_LE("fffe", UTF16_UNIT_BYTES, ByteOrder.LITTLE_ENDIAN),
        UTF16_BE("feff", UTF16_UNIT_BYTES, ByteOrder.BIG_ENDIAN),
        PLAIN("", 1, ByteOrder.BIG_ENDIAN),
        ;

        val marker: ByteArray = HexFormat.of().parseHex(mark)

        fun matches(prefix: ByteArray, length: Int): Boolean =
            marker.size <= length && marker.indices.all { prefix[it] == marker[it] }
    }

    private companion object {
        const val MAX_MARK_BYTES = 4
        const val UTF32_UNIT_BYTES = 4
        const val UTF16_UNIT_BYTES = 2
        const val BITS_PER_BYTE = 8
        const val BYTE_MASK = 0xff
        const val NEWLINE = '\n'.code
    }
}
