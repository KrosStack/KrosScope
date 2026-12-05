package io.github.krosstack.kscope.diagram.flow.name

internal object TypeNames {
    private val boundaries = setOf(',', '?', '[', ']', '(', ')', ':', '&', '*')

    fun shorten(type: String): String {
        val result = StringBuilder()
        val owners = mutableListOf<Int>()
        var start = 0
        var quoted = false
        type.forEachIndexed { index, character ->
            when {
                character == '`' -> {
                    quoted = !quoted
                    result.append(character)
                }

                quoted -> result.append(character)

                character == '.' -> result.setLength(start)

                character == '<' -> {
                    owners += start
                    result.append(character)
                    start = result.length
                }

                character == '>' && type.getOrNull(index - 1) != '-' -> {
                    result.append(character)
                    start = owners.removeLast()
                }

                else -> {
                    result.append(character)
                    if (character in boundaries || character.isWhitespace()) start = result.length
                }
            }
        }
        return result.toString()
    }
}
