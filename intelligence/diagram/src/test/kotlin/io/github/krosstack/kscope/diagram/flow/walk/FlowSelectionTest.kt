package io.github.krosstack.kscope.diagram.flow.walk

import io.github.krosstack.kscope.diagram.DiagramBuilder
import io.github.krosstack.kscope.diagram.flow.FlowRequest
import io.github.krosstack.kscope.diagram.flow.FlowResult
import io.github.krosstack.kscope.model.SymbolCategory
import io.github.krosstack.kscope.model.SymbolKind
import io.github.krosstack.kscope.model.SymbolOrigin
import io.github.krosstack.kscope.spi.graph.SymbolQuery
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

internal class FlowSelectionTest {
    @Test
    fun `name selection builds the same canonical declaration as id selection`() {
        val world = FlowWorld()
        val root = world.function("SourceName")
        val source = world.world.symbols.getValue(root)
        val graph = FlowGraph(world.world)
        graph.declarations += source.copy(
            name = "GeneratedName",
            qualifiedName = "GeneratedName",
            origin = SymbolOrigin.Generated("generator", null),
        )
        val byId = DiagramBuilder(graph).flow(FlowRequest(root.value))
        val byName = DiagramBuilder(graph).flow(FlowRequest("GeneratedName"))
        assertEquals(byId, byName)
    }

    @Test
    fun `filtered queries never replace the canonical declaration cached by id`() {
        val world = FlowWorld()
        val root = world.function("SourceName")
        val source = world.world.symbols.getValue(root)
        val graph = FlowGraph(world.world)
        graph.declarations += source.copy(name = "GeneratedName")
        val reader = FlowReader(graph)
        assertEquals(source, reader.symbol(root))
        assertEquals(listOf(source), reader.symbols(SymbolQuery(name = "GeneratedName")))
        assertEquals(source, reader.symbol(root))
    }

    @Test
    fun `selection accepts ids names and path with line`() {
        val world = FlowWorld()
        val root = world.function("start", line = 7)
        for (selection in listOf(root.value, "start", "src/main/start.kt:7")) {
            val result = DiagramBuilder(FlowGraph(world.world)).flow(FlowRequest(selection))
            assertEquals(root.value, assertIs<FlowResult.Built>(result).flow.boxes.single().symbol)
        }
    }

    @Test
    fun `a property selection follows the building of its value`() {
        val world = FlowWorld()
        val owner = world.type("Screen")
        val property = world.world.property("state", owner)
        world.call(property, world.function("load"))
        val flow = world.flow(property)
        assertEquals(2, flow.boxes.size)
        assertEquals("state", flow.boxes.first().name)
    }

    @Test
    fun `missing selections preserve their original text`() {
        val result = DiagramBuilder(FlowGraph(FlowWorld().world)).flow(FlowRequest("missing"))
        assertEquals(FlowResult.NotFound("missing"), result)
    }

    @Test
    fun `ambiguous selections return candidates in id order`() {
        val world = FlowWorld()
        world.function("load", world.type("B"))
        world.function("load", world.type("A"))
        val result = DiagramBuilder(FlowGraph(world.world)).flow(FlowRequest("load"))
        val candidates = assertIs<FlowResult.Ambiguous>(result).candidates
        assertEquals(candidates.map { it.id.value }.sorted(), candidates.map { it.id.value })
        assertEquals(2, candidates.size)
    }

    @Test
    fun `a resource selection has no supported flow`() {
        val world = FlowWorld()
        val root = world.function("resource")
        val symbol = world.world.symbols.getValue(root)
        world.world.symbols[root] = symbol.copy(kind = SymbolKind("android.resource.string", SymbolCategory.RESOURCE))
        val result = DiagramBuilder(FlowGraph(world.world)).flow(FlowRequest(root.value))
        assertEquals(FlowResult.NotSupported(world.world.symbols.getValue(root)), result)
    }

    @Test
    fun `an exclusive end line does not select the preceding declaration`() {
        val world = FlowWorld()
        world.function("start", line = 7)
        val result = DiagramBuilder(FlowGraph(world.world)).flow(FlowRequest("src/main/start.kt:8"))
        assertIs<FlowResult.NotFound>(result)
    }

    @Test
    fun `invalid relative locations are not found rather than throwing during path construction`() {
        val world = FlowWorld()
        val result = DiagramBuilder(FlowGraph(world.world)).flow(FlowRequest("../outside.kt:7"))
        assertIs<FlowResult.NotFound>(result)
    }
}
