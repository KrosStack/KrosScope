package io.github.krosstack.kscope.analyzer.jni.libraries

import io.github.krosstack.kscope.analyzer.jni.lexing.LineIndex
import io.github.krosstack.kscope.model.TextRange
import org.tomlj.TomlPosition

internal object CargoNameRange {
    fun of(text: String, position: TomlPosition): TextRange {
        val lineStarts = listOf(0) + text.indices.filter { text[it] == '\n' }.map { it + 1 }
        val opening = text.offsetByCodePoints(lineStarts[position.line() - 1], position.column() - 1)
        val quote = text[opening].toString()
        val delimiter = if (text.startsWith(quote.repeat(3), opening)) quote.repeat(3) else quote
        val start = opening + delimiter.length
        return LineIndex(text).rangeOf(start, endOf(text, start, delimiter))
    }

    private fun endOf(text: String, start: Int, delimiter: String): Int {
        var index = start
        while (index < text.length && !text.startsWith(delimiter, index)) {
            index += if (delimiter.first() == '"' && text[index] == '\\') 2 else 1
        }
        val quotes = text.drop(index).takeWhile { it == delimiter.first() }.length
        return index + maxOf(0, quotes - delimiter.length)
    }
}
