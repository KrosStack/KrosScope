package io.github.krosstack.kscope.cli.diagram

import io.github.krosstack.kscope.cli.parseJson
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class StructureBudgetTest {
    @Test
    fun `character cuts of resolved lines print the exact given limit in both text formats`() {
        inStructureBudgetWorkspace { root ->
            val budget = 700
            for ((kind, unit) in mapOf("modules" to "dependencies", "components" to "connections")) {
                val whole = runDiagram(root, kind, "--format", "json")
                assertEquals(0, whole.statusCode, whole.output)
                assertEquals(8, parseJson(whole.stdout).getValue("edges").jsonArray.size)
                val cut = runDiagram(root, kind, "--characters", budget.toString(), "--format", "json")
                assertEquals(0, cut.statusCode, cut.output)
                val retained = parseJson(cut.stdout).getValue("edges").jsonArray.size
                val dropped = 8 - retained
                assertTrue(dropped in 2..8, cut.stdout)
                val sentence = "$dropped $unit are left out by the limit of $budget characters (--characters)."
                for ((format, marker) in mapOf("mermaid" to "%%", "dot" to "//")) {
                    val result = runDiagram(root, kind, "--characters", budget.toString(), "--format", format)
                    assertEquals(0, result.statusCode, result.output)
                    assertTrue("$marker $sentence" in result.stdout.lines(), result.stdout)
                    assertTrue(format != "mermaid" || result.stdout.length <= budget, result.stdout)
                }
            }
        }
    }

    @Test
    fun `line cuts of resolved lines print the exact given limit in both text formats`() {
        inStructureBudgetWorkspace { root ->
            for ((kind, unit) in mapOf("modules" to "dependencies", "components" to "connections")) {
                for ((format, marker) in mapOf("mermaid" to "%%", "dot" to "//")) {
                    val result = runDiagram(root, kind, "--links", "0", "--format", format)
                    assertEquals(0, result.statusCode, result.output)
                    val sentence = "8 $unit are left out by the limit of 0 lines (--links)."
                    assertTrue("$marker $sentence" in result.stdout.lines(), result.stdout)
                }
            }
        }
    }

    @Test
    fun `the line limit is counted in comments for modules and components`() {
        inConnectedRepositories { root ->
            for ((kind, unit) in mapOf("modules" to "dependency", "components" to "connection")) {
                val whole = parseJson(runDiagram(root, kind, "--format", "json").stdout)
                assertTrue(whole.getValue("edges").jsonArray.isNotEmpty(), whole.toString())
                val result = runDiagram(root, kind, "--unresolved", "--links", "0")
                assertEquals(0, result.statusCode, result.output)
                assertTrue("by the limit of 0 lines (--links)." in result.stdout, result.stdout)
                assertTrue(unit in result.stdout, result.stdout)
                assertTrue(Regex("left out with (it|them)\\.").containsMatchIn(result.stdout), result.stdout)
                val json = runDiagram(root, kind, "--links", "0", "--format", "json")
                assertTrue(parseJson(json.stdout).getValue("edges").jsonArray.isEmpty(), json.stdout)
            }
        }
    }

    @Test
    fun `the character floor and its counted cut apply to every structural format`() {
        inConnectedRepositories { root ->
            for (characters in listOf(1, 100)) {
                for (kind in listOf("modules", "components")) {
                    val options = listOf(kind, "--unresolved")
                    val refused = runDiagram(root, options + listOf("--characters", characters.toString()))
                    assertEquals(2, refused.statusCode, refused.output)
                    val minimum = checkNotNull(Regex("at least (\\d+) characters").find(refused.stderr))
                        .groupValues[1].toInt()
                    val cap = minimum.toString()
                    val text = runDiagram(root, options + listOf("--characters", cap))
                    assertEquals(0, text.statusCode, text.output)
                    assertTrue(text.stdout.length <= minimum, text.stdout)
                    val dot = runDiagram(root, options + listOf("--characters", cap, "--format", "dot"))
                    assertEquals(0, dot.statusCode, dot.output)
                    assertTrue(dot.stdout.isNotEmpty(), dot.output)
                    val short = runDiagram(root, options + listOf("--characters", (minimum - 1).toString()))
                    assertEquals(2, short.statusCode, short.output)
                    assertEquals("", short.stdout)
                    assertTrue("at least $minimum characters" in short.stderr, short.output)
                    val json = runDiagram(root, listOf(kind, "--characters", "1", "--format", "json"))
                    assertEquals(2, json.statusCode, json.output)
                }
            }
        }
    }

    @Test
    fun `json still observes the character budget with its complete request`() {
        inStructureWorkspace { root ->
            val refused = runDiagram(root, "modules", "--format", "json", "--characters", "100")
            val minimum = checkNotNull(Regex("at least (\\d+) characters").find(refused.stderr))
                .groupValues[1].toInt()
            val result = runDiagram(root, "modules", "--format", "json", "--characters", minimum.toString())
            assertEquals(0, result.statusCode, result.output)
            val json = parseJson(result.stdout)
            assertTrue(json.getValue("edges").jsonArray.isEmpty(), result.stdout)
            assertEquals(
                minimum.toString(),
                json.getValue("omitted").jsonObject.getValue("characterLimit").jsonPrimitive.content,
            )
        }
    }
}
