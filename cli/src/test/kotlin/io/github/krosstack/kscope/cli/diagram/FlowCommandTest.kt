package io.github.krosstack.kscope.cli.diagram

import io.github.krosstack.kscope.cli.parseJson
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class FlowCommandTest {
    @Test
    fun `symbol accepts the member name shown with its type`() {
        inDiagramWorkspace { root ->
            val result = runDiagram(root, "symbol", "Greeter.salute", "--format", "json")
            assertEquals(0, result.statusCode, result.output)
            val selected = selectedBox(parseJson(result.stdout))
            assertEquals("salute", selected.getValue("name").jsonPrimitive.content)
            assertEquals("Greeter", selected.getValue("home").jsonPrimitive.content)
        }
    }

    @Test
    fun `symbol prints the flow in all three formats`() {
        inDiagramWorkspace { root ->
            val mermaid = runDiagram(root, "symbol", "run")
            val dot = runDiagram(root, "symbol", "run", "--format", "dot")
            val json = runDiagram(root, "symbol", "run", "--format", "json")
            listOf(mermaid, dot, json).forEach { assertEquals(0, it.statusCode, it.output) }
            assertTrue("flowchart TB" in mermaid.stdout)
            assertTrue(dot.stdout.startsWith("digraph flow {"))
            assertEquals("declaration", parseJson(json.stdout).getValue("kind").jsonPrimitive.content)
            assertTrue(parseJson(json.stdout).getValue("order").jsonArray.isNotEmpty())
            assertEquals(listOf("schemaVersion", "indexLevel"), parseJson(json.stdout).keys.take(2))
        }
    }

    @Test
    fun `sequence prints messages and JSON still prints the flow with its order`() {
        inDiagramWorkspace { root ->
            val sequence = runDiagram(root, "symbol", "run", "--sequence")
            assertEquals(0, sequence.statusCode, sequence.output)
            assertTrue("sequenceDiagram" in sequence.stdout)
            assertTrue("title: \"Sequence of " in sequence.stdout)
            assertTrue("->>" in sequence.stdout)
            val plain = runDiagram(root, "symbol", "run", "--format", "json")
            val json = runDiagram(root, "symbol", "run", "--sequence", "--format", "json")
            assertEquals(plain.stdout, json.stdout)
        }
    }

    @Test
    fun `properties have a selected box and state is an optional part of the model`() {
        inDiagramWorkspace { root ->
            val property = runDiagram(root, "symbol", "total", "--format", "json")
            assertEquals(0, property.statusCode, property.output)
            val selected = parseJson(property.stdout).getValue("boxes").jsonArray.map { it.jsonObject }
                .single { it["isSelected"]?.jsonPrimitive?.boolean == true }
            assertEquals("total", selected.getValue("name").jsonPrimitive.content)
            val state = runDiagram(root, "symbol", "run", "--state", "--format", "json")
            assertEquals(0, state.statusCode, state.output)
            assertTrue("state" in parseJson(state.stdout))
        }
    }

    @Test
    fun `depth zero and a one box cap both keep the selection`() {
        inDiagramWorkspace { root ->
            for (option in listOf("--boxes", "--depth")) {
                val value = if (option == "--boxes") "1" else "0"
                val result = runDiagram(root, "symbol", "run", option, value, "--format", "json")
                assertEquals(0, result.statusCode, result.output)
                val json = parseJson(result.stdout)
                assertEquals(1, json.getValue("counts").jsonObject.getValue("boxes").jsonPrimitive.int)
                assertEquals(1, json.getValue("boxes").jsonArray.size)
            }
        }
    }

    @Test
    fun `characters rebuilds with a smaller cap and reports the exact one box minimum`() {
        inDiagramWorkspace { root ->
            val refused = runDiagram(root, "symbol", "run", "--characters", "1")
            assertEquals(2, refused.statusCode, refused.output)
            val minimum = checkNotNull(Regex("at least (\\d+) characters").find(refused.stderr)).groupValues[1]
            val one = runDiagram(root, "symbol", "run", "--boxes", "1")
            assertEquals(one.stdout.length, minimum.toInt())
            val fitted = runDiagram(root, "symbol", "run", "--characters", minimum)
            assertEquals(0, fitted.statusCode, fitted.output)
            assertTrue(fitted.stdout.length <= minimum.toInt())
            assertTrue("1 box" in fitted.stdout)
            assertTrue("1 call not drawn" in fitted.stdout)
        }
    }

    @Test
    fun `the sequence character budget measures the sequence source down to one box`() {
        inDiagramWorkspace { root ->
            val refused = runDiagram(root, "symbol", "run", "--sequence", "--characters", "1")
            assertEquals(2, refused.statusCode, refused.output)
            val minimum = checkNotNull(Regex("at least (\\d+) characters").find(refused.stderr)).groupValues[1]
            val one = runDiagram(root, "symbol", "run", "--sequence", "--boxes", "1")
            assertEquals(one.stdout.length, minimum.toInt())
            val fitted = runDiagram(root, "symbol", "run", "--sequence", "--characters", minimum)
            assertEquals(0, fitted.statusCode, fitted.output)
            assertTrue(fitted.stdout.length <= minimum.toInt())
            assertTrue("sequenceDiagram" in fitted.stdout)
        }
    }

    @Test
    fun `symbol follows the whole flow by default and explicit depth stops it`() {
        inDiagramWorkspace { root ->
            val full = runDiagram(root, "symbol", "run", "--format", "json")
            val cut = runDiagram(root, "symbol", "run", "--depth", "1", "--format", "json")
            val fullBoxes = parseJson(full.stdout).getValue("boxes").jsonArray
            val cutBoxes = parseJson(cut.stdout).getValue("boxes").jsonArray
            assertTrue(fullBoxes.size > cutBoxes.size)
            assertTrue(fullBoxes.any { it.jsonObject.getValue("name").jsonPrimitive.content == "salute" })
            assertTrue(cutBoxes.none { it.jsonObject.getValue("name").jsonPrimitive.content == "salute" })
        }
    }

    @Test
    fun `symbol options reject incompatible combinations before querying`() {
        inDiagramWorkspace { root ->
            val cases = listOf(
                listOf("symbol", "run", "--links", "2") to "--links is not available for symbol; use --boxes.",
                listOf("symbol", "run", "--sequence", "--format", "dot") to
                    "--sequence has no DOT form; use --format mermaid or json.",
                listOf("symbol", "Greeter", "--sequence") to
                    "--sequence is not available for a type; the level of types has a flowchart only.",
                listOf("symbol", "run", "--boxes", "0") to "--boxes must be at least 1.",
            )
            cases.forEach { (args, message) ->
                val result = runDiagram(root, args)
                assertEquals(2, result.statusCode, result.output)
                assertTrue(message in result.stderr, result.stderr)
            }
        }
    }

    @Test
    fun `each flow option is refused for both other diagram kinds`() {
        inDiagramWorkspace { root ->
            for (kind in listOf("modules", "components")) {
                for (option in listOf("--sequence", "--state", "--boxes")) {
                    val args = listOf(kind, option) + if (option == "--boxes") listOf("26") else emptyList()
                    val result = runDiagram(root, args)
                    assertEquals(2, result.statusCode, result.output)
                    assertTrue("$option is available for diagram symbol only." in result.stderr, result.stderr)
                }
            }
        }
    }
}
