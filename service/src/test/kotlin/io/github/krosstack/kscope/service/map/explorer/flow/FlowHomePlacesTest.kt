package io.github.krosstack.kscope.service.map.explorer.flow

import io.github.krosstack.kscope.diagram.DiagramBuilder
import io.github.krosstack.kscope.diagram.flow.Flow
import io.github.krosstack.kscope.diagram.flow.FlowHomeKind
import io.github.krosstack.kscope.diagram.flow.FlowRequest
import io.github.krosstack.kscope.diagram.flow.FlowResult
import io.github.krosstack.kscope.service.map.explorer.RelationsWorld
import io.github.krosstack.kscope.service.map.explorer.SnapshotGraph
import io.github.krosstack.kscope.service.map.explorer.selection.explorerSelection
import io.github.krosstack.kscope.service.map.explorer.tree.ExplorerNode
import io.github.krosstack.kscope.service.map.explorer.tree.explorerTree
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class FlowHomePlacesTest {
    private val world = RelationsWorld(listOf(":app"))
    private val model = world.symbol(":app", "Model", "kotlin.class")
    private val start = world.symbol(":app", "start", owner = model)
    private val format = world.symbol(":app", "format")
    private val map = world.apply { link(start, format) }.map()

    @Test
    fun `a file home in a type flow selects exactly its file in the tree without a symbol`() {
        val answer = assertNotNull(map.explorerFlow("f:repo//app/main/Model.kt", model.id.value))
        val box = answer.boxes.single { it.name == "format.kt" }
        val file = tree(map.explorerTree().root).single { it.id == "f:repo//app/main/format.kt" }

        assertEquals("file", file.kind)
        assertEquals("f:repo//app/main/format.kt", box.node)
        assertEquals(file.id, box.node)
        assertNull(box.symbol)
        val selected = assertNotNull(map.explorerSelection(assertNotNull(box.node), box.symbol))
        assertEquals(file.id, selected.node)
        assertEquals("file", selected.kind)
        assertEquals("format.kt", selected.subject.title)
        assertNull(selected.subject.role)
    }

    @Test
    fun `a type box in the same flow keeps the node and symbol of its type`() {
        val answer = assertNotNull(map.explorerFlow("f:repo//app/main/Model.kt", model.id.value))
        val box = answer.boxes.single { it.name == "Model" }

        assertEquals("f:repo//app/main/Model.kt", box.node)
        assertEquals(model.id.value, box.symbol)
    }

    @Test
    fun `a generator home has no node or symbol even when its key names a project file`() {
        val box = box("repo//app/main/format.kt", FlowHomeKind.GENERATOR)

        assertNull(box.node)
        assertNull(box.symbol)
    }

    @Test
    fun `a symbol-less type home selects its type rather than a file`() {
        val box = box(model.id.value, FlowHomeKind.TYPE)

        assertEquals("f:repo//app/main/Model.kt", box.node)
        assertEquals(model.id.value, box.symbol)
    }

    @Test
    fun `unknown type and file home keys have no node or symbol`() {
        listOf(FlowHomeKind.TYPE, FlowHomeKind.FILE).forEach { kind ->
            val box = box("missing", kind)

            assertNull(box.node)
            assertNull(box.symbol)
        }
    }

    @Test
    fun `an absent home key or kind has no node or symbol`() {
        val homes = listOf(null to FlowHomeKind.FILE, "repo//app/main/format.kt" to null)
        homes.forEach { (key, kind) ->
            val box = box(key, kind)

            assertNull(box.node)
            assertNull(box.symbol)
        }
    }

    @Test
    fun `an unknown box symbol never falls back to an existing file home`() {
        val box = box("repo//app/main/format.kt", FlowHomeKind.FILE, symbol = "missing")

        assertNull(box.node)
        assertNull(box.symbol)
    }

    private fun box(homeKey: String?, homeKind: FlowHomeKind?, symbol: String? = null): FlowBox {
        val flow = flow()
        val boxes = flow.boxes.map {
            if (it.name == "format.kt") it.copy(symbol = symbol, homeKey = homeKey, homeKind = homeKind) else it
        }
        return FlowAnswerBuilder(map.explorer).build(flow.copy(boxes = boxes)).boxes.single { it.name == "format.kt" }
    }

    private fun flow(): Flow {
        val builder = DiagramBuilder(SnapshotGraph(map.explorer))
        return (builder.flow(FlowRequest(model.id.value)) as FlowResult.Built).flow
    }

    private fun tree(node: ExplorerNode): List<ExplorerNode> = listOf(node) + node.children.flatMap(::tree)
}
