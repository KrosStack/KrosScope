package io.github.krosstack.kscope.cli.serve.map

internal object ExplorerPageSupport {
    private const val DIRECTORY = "/io/github/krosstack/kscope/cli/serve/map"
    private val SCRIPT_TOKEN = Regex(
        """"(?:\\[\s\S]|[^"\\])*"|'(?:\\[\s\S]|[^'\\])*'|""" +
            """/\*[\s\S]*?\*/|//[^\r\n]*|[`{}]""",
    )
    private val FUNCTION_START = Regex(
        """^([ \t]*)(?:(?:(?:export )?(?:async )?function \w+|(?:static )?(?:async )?\w+)\(.*\)|.*=>)\s*\{\s*$""",
    )
    private val TEMPLATE_TOKEN = Regex("""\\[\s\S]|\$\{|`""")

    val KEY_TOKEN = Regex("${SCRIPT_TOKEN.pattern}|[\\[\\](),;]")

    val files: List<String> = resource("MANIFEST").lineSequence().filter(String::isNotBlank).toList()

    fun resource(name: String): String = checkNotNull(javaClass.getResource("$DIRECTORY/$name")) { name }.readText()

    fun functionLineCounts(source: String): List<Int> {
        val lines = source.lines()
        return lines.mapIndexedNotNull { start, line ->
            val match = FUNCTION_START.matchEntire(line) ?: return@mapIndexedNotNull null
            val closing = Regex("^${Regex.escape(match.groupValues[1])}}.*$")
            val end = (start + 1 until lines.size).firstOrNull { closing.matches(lines[it]) }
            checkNotNull(end) { "Unclosed function at line ${start + 1}" } - start + 1
        }
    }

    fun withoutComments(source: String): String {
        val templateDepths = ArrayDeque<Int>()
        var template = false
        var index = 0
        return buildString {
            while (index < source.length) {
                val token = (if (template) TEMPLATE_TOKEN else SCRIPT_TOKEN).find(source, index)
                if (token == null) {
                    append(source, index, source.length)
                    break
                }
                append(source, index, token.range.first)
                val comment = !template && token.value.startsWith('/')
                append(if (comment) " " else token.value)
                template = inTemplate(token.value, templateDepths, template)
                index = token.range.last + 1
            }
        }
    }

    private fun inTemplate(token: String, depths: ArrayDeque<Int>, template: Boolean): Boolean = when (token) {
        "`" -> !template

        "${'$'}{" -> {
            depths.addLast(0)
            false
        }

        "{" -> {
            if (depths.isNotEmpty()) depths[depths.lastIndex]++
            template
        }

        "}" -> when {
            depths.isEmpty() -> template

            depths.last() > 0 -> {
                depths[depths.lastIndex]--
                template
            }

            else -> {
                depths.removeLast()
                true
            }
        }

        else -> template
    }
}
