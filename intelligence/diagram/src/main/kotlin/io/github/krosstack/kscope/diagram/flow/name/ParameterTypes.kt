package io.github.krosstack.kscope.diagram.flow.name

/**
 * MethodDisambiguator.render joins raw innermost names with commas (no added spaces); omits generics and nullability.
 * Function types use Function; Kotlin arrays use Array/ByteArray etc., Java arrays keep []; prefixes: this:, vararg:.
 * A type name containing a comma is read as two parameters because the id does not quote it.
 */
internal object ParameterTypes {
    private val opening = setOf('<', '(', '[')
    private val closing = setOf('>', ')', ']')

    fun parse(disambiguator: String): List<String> {
        if (disambiguator.isBlank()) return emptyList()
        val parameters = mutableListOf<String>()
        var depth = 0
        var quoted = false
        var start = 0
        disambiguator.forEachIndexed { index, character ->
            when {
                character == '`' -> quoted = !quoted

                quoted -> Unit

                character in opening -> depth++

                character in closing && disambiguator.getOrNull(index - 1) != '-' -> depth--

                character == ',' && depth == 0 -> {
                    parameters += displayed(disambiguator.substring(start, index).trim())
                    start = index + 1
                }
            }
        }
        parameters += displayed(disambiguator.substring(start).trim())
        return parameters
    }

    private fun displayed(type: String): String = TypeNames.shorten(type)
        .replace("%28", "(").replace("%29", ")").replace("%2C", ",").replace("%25", "%")
}
