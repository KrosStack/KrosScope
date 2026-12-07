package io.github.krosstack.kscope.cli.diagram

import io.github.krosstack.kscope.cli.parseJson
import io.github.krosstack.kscope.diagram.DiagramBuilder
import io.github.krosstack.kscope.diagram.DiagramKind
import io.github.krosstack.kscope.diagram.DiagramRequest
import io.github.krosstack.kscope.diagram.DiagramResult
import io.github.krosstack.kscope.service.KrosScope
import io.github.krosstack.kscope.service.ServiceJson
import io.github.krosstack.kscope.service.diagram.diagram
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

class StructureCommandTest {
    @Test
    fun `each module option draws what its default picture counts as left out`() {
        inStructureWorkspace { root ->
            val plain = runDiagram(root, "modules")
            assertEquals(0, plain.statusCode, plain.output)
            val options = mapOf(
                "--tests" to "1 dependency that only tests declare is left out; --tests draws it.",
                "--all" to "1 dependency follows from other dependencies and is left out; --all draws it.",
                "--unresolved" to "1 dependency could not be resolved and is left out; --unresolved draws it.",
            )
            options.forEach { (option, sentence) ->
                assertTrue(sentence in plain.stdout, plain.stdout)
                val drawn = runDiagram(root, "modules", option)
                assertEquals(0, drawn.statusCode, drawn.output)
                assertFalse(sentence in drawn.stdout, drawn.stdout)
                val dot = runDiagram(root, "modules", option, "--format", "dot")
                assertEquals(0, dot.statusCode, dot.output)
                assertFalse(sentence in dot.stdout, dot.stdout)
                assertTrue(lines(drawn.stdout) > lines(plain.stdout), drawn.stdout)
            }
            assertTrue("Dashed arrow: only tests need it." in runDiagram(root, "modules", "--tests").stdout)
            assertTrue(":::reason" in runDiagram(root, "modules", "--unresolved").stdout)
        }
    }

    @Test
    fun `json holds all structural lines and is byte identical with or without the drawing options`() {
        inStructureWorkspace { root ->
            val modules = runDiagram(root, "modules", "--format", "json")
            val edges = parseJson(modules.stdout).getValue("edges").jsonArray.map { it.jsonObject }
            assertTrue(edges.any { it["isTest"]?.jsonPrimitive?.booleanOrNull == true }, modules.stdout)
            assertTrue(edges.any { it["isShortcut"]?.jsonPrimitive?.booleanOrNull == true }, modules.stdout)
            assertTrue(parseJson(modules.stdout).getValue("reasons").jsonArray.isNotEmpty(), modules.stdout)
            val combinations = listOf(
                listOf("--tests"),
                listOf("--all"),
                listOf("--unresolved"),
                listOf("--tests", "--all", "--unresolved"),
            )
            combinations.forEach { flags ->
                val result = runDiagram(root, listOf("modules", "--format", "json") + flags)
                assertEquals(0, result.statusCode, result.output)
                assertEquals(modules.stdout, result.stdout, flags.toString())
            }
            val components = runDiagram(root, "components", "--format", "json")
            val flagged = runDiagram(root, "components", "--format", "json", "--unresolved")
            assertEquals(0, components.statusCode, components.output)
            assertEquals(0, flagged.statusCode, flagged.output)
            assertEquals(components.stdout, flagged.stdout)
            assertTrue(parseJson(components.stdout).getValue("reasons").jsonArray.isNotEmpty())
        }
    }

    @Test
    fun `a group opens its modules and ignores depth while a module selects its neighbourhood`() {
        inStructureWorkspace { root ->
            val group = runDiagram(root, "modules", "core", "--depth", "0", "--format", "json")
            val colon = runDiagram(root, "modules", ":core", "--depth", "2", "--format", "json")
            assertEquals(0, group.statusCode, group.output)
            assertEquals(group.stdout, colon.stdout)
            assertEquals(setOf(":core:api", ":core:base"), diagramNodes(parseJson(group.stdout)).map(::labelOf).toSet())
            val module = runDiagram(root, "modules", ":core:api", "--depth", "0", "--format", "json")
            assertEquals(0, module.statusCode, module.output)
            val selected = diagramNodes(parseJson(module.stdout)).single()
            assertEquals(":core:api", labelOf(selected))
            assertTrue(selected.getValue("selected").jsonPrimitive.booleanOrNull == true)
        }
    }

    @Test
    fun `unresolved repository connections are drawn only when asked for`() {
        inStructureWorkspace { root ->
            val plain = runDiagram(root, "components")
            val drawn = runDiagram(root, "components", "--unresolved")
            val dot = runDiagram(root, "components", "--unresolved", "--format", "dot")
            assertEquals(0, plain.statusCode, plain.output)
            assertEquals(0, drawn.statusCode, drawn.output)
            assertEquals(0, dot.statusCode, dot.output)
            assertTrue("1 link could not be resolved and is left out; --unresolved draws it." in plain.stdout)
            assertTrue(":::reason" in drawn.stdout, drawn.stdout)
            assertTrue("style=dotted" in dot.stdout, dot.stdout)
            assertFalse("--unresolved draws" in drawn.stdout, drawn.stdout)
        }
    }

    @Test
    fun `component connections use words in all three formats`() {
        inConnectedRepositories { root ->
            val mermaid = runDiagram(root, "components")
            val dot = runDiagram(root, "components", "--format", "dot")
            val json = runDiagram(root, "components", "--format", "json")
            listOf(mermaid, dot, json).forEach { assertEquals(0, it.statusCode, it.output) }
            val words = "depends on, by Maven coordinates"
            assertTrue(words in mermaid.stdout, mermaid.stdout)
            assertTrue("label=\"$words\"" in dot.stdout, dot.stdout)
            val edges = parseJson(json.stdout).getValue("edges").jsonArray.map { it.jsonObject }
            assertTrue(edges.any { it["words"]?.jsonPrimitive?.content == words }, json.stdout)
            assertFalse("depends_on;" in mermaid.stdout, mermaid.stdout)
        }
    }

    @Test
    fun `an unknown group has the module not found outcome in text and json`() {
        inStructureWorkspace { root ->
            val text = runDiagram(root, "modules", "absent-group")
            val json = runDiagram(root, "modules", "absent-group", "--format", "json")
            assertEquals(0, text.statusCode, text.output)
            assertEquals(0, json.statusCode, json.output)
            assertEquals(
                "No module matches \"absent-group\". Name a module by its path or id.\n",
                text.stdout,
            )
            assertTrue(parseJson(json.stdout).getValue("candidates").jsonArray.isEmpty(), json.stdout)
            val note = "Index level: syntax; references are not analysed.\n"
            assertEquals(note, text.stderr)
            assertEquals("", json.stderr)
        }
    }

    @Test
    fun `structural options used with another kind are usage errors in every format`() {
        inStructureWorkspace { root ->
            val refused = mapOf(
                listOf("components", "--tests") to "--tests is available for diagram modules only.",
                listOf("components", "--all") to "--all is available for diagram modules only.",
                listOf("symbol", "Greeter", "--tests") to "--tests is available for diagram modules only.",
                listOf("symbol", "Greeter", "--all") to "--all is available for diagram modules only.",
                listOf("symbol", "Greeter", "--unresolved") to
                    "--unresolved is available for diagram modules and components only.",
            )
            refused.forEach { (arguments, message) ->
                for (format in listOf("mermaid", "dot", "json")) {
                    val result = runDiagram(root, arguments + listOf("--format", format))
                    assertEquals(2, result.statusCode, result.output)
                    assertEquals("", result.stdout)
                    assertTrue(message in result.stderr, result.stderr)
                }
            }
        }
    }

    @Test
    fun `a reduced structural request matches the builder and is contained in command json`() {
        inStructureWorkspace { root ->
            KrosScope.open(root).use { scope ->
                for (kind in listOf(DiagramKind.MODULES, DiagramKind.COMPONENTS)) {
                    val request = DiagramRequest(kind, links = 60)
                    val built = assertIs<DiagramResult.Built>(DiagramBuilder(scope.graph()).build(request)).diagram
                    val reduced = assertIs<DiagramResult.Built>(scope.diagram(request)).diagram
                    assertEquals(built, reduced)
                    val model = parseJson(ServiceJson.encode(reduced))
                    val command = runDiagram(root, kind.name.lowercase(), "--links", "60", "--format", "json")
                    assertEquals(0, command.statusCode, command.output)
                    val complete = parseJson(command.stdout)
                    // Default structural requests are reduced; command JSON asks for every eligible line.
                    assertContained(model, complete)
                }
            }
        }
    }

    private fun assertContained(model: JsonObject, complete: JsonObject) {
        for (field in listOf("nodes", "edges")) {
            assertTrue(
                complete.getValue(field).jsonArray.containsAll(model.getValue(field).jsonArray),
                "$field: $complete",
            )
        }
    }

    private fun lines(text: String): Int = text.lineSequence().count { " --> " in it || " -.-> " in it }
}
