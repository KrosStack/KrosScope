package io.github.krosstack.kscope.analyzer.jni.libraries

/** Where the text of one physical line of a logical line begins, in the logical text and in the file. */
internal class MakeSegment(val logicalStart: Int, val fileStart: Int)

/**
 * A logical line of a makefile: its text without comment, the offsets of its first line and of its end, and the
 * segments that map an index of the text back to the file, because a continuation shortens the text.
 */
internal class MakeLine(val text: String, val start: Int, val end: Int, private val segments: List<MakeSegment>) {
    fun fileOffsetOf(index: Int): Int {
        val segment = segments.last { it.logicalStart <= index }
        return segment.fileStart + index - segment.logicalStart
    }
}

/** Splits a makefile into logical lines: a trailing backslash joins the next line, and a `#` starts a comment. */
internal object MakeLines {
    fun of(text: String): List<MakeLine> {
        val lines = mutableListOf<MakeLine>()
        var offset = 0
        while (offset < text.length) {
            val line = logicalLineAt(text, offset)
            lines += line
            offset = line.end + 1
        }
        return lines
    }

    private fun logicalLineAt(text: String, start: Int): MakeLine {
        val content = StringBuilder()
        val segments = mutableListOf<MakeSegment>()
        var lineStart = start
        var lineEnd: Int
        do {
            lineEnd = text.indexOf('\n', lineStart).takeIf { it >= 0 } ?: text.length
            val physical = text.substring(lineStart, lineEnd).trimEnd('\r')
            val isContinued = physical.endsWith('\\') && lineEnd < text.length
            segments += MakeSegment(content.length, lineStart)
            content.append(if (isContinued) physical.dropLast(1) + " " else physical)
            lineStart = lineEnd + 1
        } while (isContinued)
        return MakeLine(content.toString().substringBefore('#'), start, lineEnd, segments)
    }
}
