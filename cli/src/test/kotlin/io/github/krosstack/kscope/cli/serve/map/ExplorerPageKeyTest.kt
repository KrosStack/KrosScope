package io.github.krosstack.kscope.cli.serve.map

import io.github.krosstack.kscope.cli.serve.map.ExplorerPageSupport.KEY_TOKEN
import io.github.krosstack.kscope.cli.serve.map.ExplorerPageSupport.files
import io.github.krosstack.kscope.cli.serve.map.ExplorerPageSupport.resource
import io.github.krosstack.kscope.cli.serve.map.ExplorerPageSupport.withoutComments
import io.github.krosstack.kscope.service.map.WorkspaceMap
import io.github.krosstack.kscope.service.map.explorer.key.explorerKey
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ExplorerPageKeyTest {
    @Test
    fun `literal picture key markers are codes emitted by the server`() {
        val codes = WorkspaceMap.empty("workspace").explorerKey().pictures.values.flatten().map { it.id }.toSet()
        assertTrue(codes.isNotEmpty())
        files.filter { it.endsWith(".js") }.forEach { name ->
            keyLiterals(resource(name)).forEach { value ->
                val ids = if (value in codes) listOf(value) else value.split(' ').filter(String::isNotBlank)
                assertEquals(emptySet(), ids.toSet() - codes, "$name: $value")
            }
        }
    }

    @Test
    fun `key marker checker reads literals in properties assignments and attribute calls`() {
        val source = """
            el("span", {"data-key": "cycle", text: "not a code"});
            node.dataset.key = [answer.style, answer.set === "shortcut" ? "shortcut" : ""].join(" ");
            node.dataset.key = answer.likely ? "likely outside" : null;
            node.setAttribute('data-key', 'declaration matches');
            node.dataset.key = "more";
            node.dataset.chip = "all";
            /* node.dataset.key = "comment"; */
        """.trimIndent()
        assertEquals(
            listOf("cycle", "shortcut", "shortcut", "likely outside", "declaration matches", "more"),
            keyLiterals(source),
        )
    }

    @Test
    fun `hierarchy key explains uncertainty on external library types`() {
        val entries = WorkspaceMap.empty("workspace").explorerKey().pictures.getValue("hierarchy")
        val likely = entries.single { it.id == "likely" }
        assertEquals("Likely", likely.name)
        assertEquals("The index found this link without an exact match.", likely.sentence)
        assertTrue(resource("view-hierarchy.js").contains("entry.isLikely ? \"outside likely\" : \"outside\""))
    }

    @Test
    fun `hierarchy uncertainty key sample keeps the drawn library icon and styling`() {
        val source = resource("key.js")
        assertTrue(source.contains("target.querySelector(\".icon\")"))
        assertTrue(source.contains("treeIcon(icon.dataset.key)"))
        assertTrue(source.contains("target.classList.contains(\"likely\")"))
        assertTrue(source.contains("class: target.getAttribute(\"class\")"))
    }

    private fun keyLiterals(source: String): List<String> {
        val script = withoutComments(source)
        return KEY_ASSIGNMENT.findAll(script).flatMap { assignment ->
            keyExpressionLiterals(script, assignment.range.last + 1)
        }.toList()
    }

    private fun keyExpressionLiterals(script: String, start: Int): List<String> {
        var depth = 0
        return buildList {
            for (token in KEY_TOKEN.findAll(script, start).map { it.value }) {
                if (depth == 0 && token in KEY_TERMINATORS) break
                depth += depthChange(token)
                quotedValue(token)?.let(::add)
            }
        }
    }

    private fun depthChange(token: String): Int = when (token) {
        "(", "[", "{" -> 1
        ")", "]", "}" -> -1
        else -> 0
    }

    private fun quotedValue(token: String): String? {
        val quoted = token.startsWith('"') || token.startsWith('\'')
        return if (quoted) token.substring(1, token.lastIndex).takeIf(String::isNotBlank) else null
    }

    private companion object {
        val KEY_TERMINATORS = listOf(",", ";", ")", "]", "}")
        val KEY_ASSIGNMENT = Regex(
            """["']data-key["']\s*:|\.\s*dataset\s*\.\s*key\s*\+?=|""" +
                """\.\s*setAttribute\s*\(\s*["']data-key["']\s*,""",
        )
    }
}
