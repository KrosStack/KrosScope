package io.github.krosstack.kscope.analyzer.jni.loads

internal object JavaTextBlock {
    fun valueOf(body: String): String? {
        val normalized = body.replace("\r\n", "\n").replace('\r', '\n')
        val opening = normalized.substringBefore('\n')
        if ('\n' !in normalized || opening.any { !isWhiteSpace(it) }) return null
        val lines = normalized.substringAfter('\n').split('\n')
        val determining = lines.filterIndexed { index, line ->
            index == lines.lastIndex || line.any { !isWhiteSpace(it) }
        }
        val indent = determining.minOf { line -> line.takeWhile(::isWhiteSpace).length }
        return lines.joinToString("\n") { it.drop(indent).trimEnd(::isWhiteSpace) }
    }

    private fun isWhiteSpace(character: Char): Boolean = Character.isWhitespace(character)
}
