package io.github.krosstack.kscope.cli.serve.map

import io.github.krosstack.kscope.cli.serve.map.ExplorerPageSupport.files
import io.github.krosstack.kscope.cli.serve.map.ExplorerPageSupport.resource
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ExplorerPageStyleTest {
    @Test
    fun `pointer rules end at real controls`() {
        files.filter { it.endsWith(".css") }.forEach { name ->
            assertEquals(emptyList(), pointerViolations(resource(name)), name)
        }
    }

    @Test
    fun `pointer checker rejects a noncontrol in a selector list`() {
        assertEquals(listOf(".row"), pointerViolations(".row, button { cursor: pointer }"))
        assertEquals(listOf(".row"), pointerViolations("button, .row { cursor: pointer }"))
        assertEquals(emptyList(), pointerViolations("button, a:hover { cursor: pointer }"))
    }

    @Test
    fun `uncertain external hierarchy icons have a dashed outline`() {
        val source = resource("view-hierarchy.css")
        val selectors = CSS_RULE.findAll(source)
            .filter { it.groupValues[2].contains("stroke-dasharray: 4 3;") }
            .flatMap { it.groupValues[1].split(',').map(String::trim) }.toSet()
        assertTrue(".family-outside.likely .icon > *" in selectors)
        assertTrue(".family-fn.likely .icon > *" in selectors)
    }

    private fun pointerViolations(source: String): List<String> = CSS_RULE.findAll(source)
        .filter { POINTER.containsMatchIn(it.groupValues[2]) }
        .flatMap { it.groupValues[1].split(',').asSequence() }
        .map(String::trim)
        .filterNot(CONTROL::containsMatchIn)
        .toList()

    private companion object {
        const val CONTROL_SUFFIX = """(?:[.#][\w-]+|\[[^\]]*]|:[\w-]+(?:\([^()]*\))?)*$"""
        val CSS_RULE = Regex("""([^{}]+)\{([^{}]*)}""")
        val POINTER = Regex("""\bcursor\s*:\s*pointer\b""")
        val CONTROL = Regex(
            """(?:^|[\s>+~])(?:button|a|input|select|summary)$CONTROL_SUFFIX|""" +
                """(?:^|[\s>+~])(?:[\w*-]+)?(?:[.#][\w-]+)*\[role\s*=\s*["']button["']]$CONTROL_SUFFIX""",
        )
    }
}
