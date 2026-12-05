package io.github.krosstack.kscope.diagram.flow.walk.starter

import io.github.krosstack.kscope.diagram.flow.walk.FlowGraph
import io.github.krosstack.kscope.diagram.flow.walk.FlowPlaces
import io.github.krosstack.kscope.diagram.flow.walk.FlowReader
import io.github.krosstack.kscope.diagram.flow.walk.FlowWorld
import io.github.krosstack.kscope.diagram.flow.walk.StarterReader
import io.github.krosstack.kscope.model.SymbolKind
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

internal class StarterSourcesTest {
    @Test
    fun `type starter source discovery stays within the lookup allowance`() {
        val world = FlowWorld()
        val root = world.function("root")
        val owner = world.type("Screen")
        repeat(30) { index ->
            val caller = world.function("initialize$index", owner)
            val symbol = world.world.symbols.getValue(caller)
            world.world.symbols[caller] = symbol.copy(kind = SymbolKind("kotlin.constructor", symbol.kind.category))
            world.call(caller, root, line = index + 1)
        }
        val graph = FlowGraph(world.world)
        val reader = FlowReader(graph)
        val starters = StarterReader(reader, FlowPlaces(reader)).read(world.world.symbols.getValue(root), 1)
        assertEquals(owner, starters.drawn.single().symbol.id)
        assertEquals(4, starters.drawn.single().sources.size)
        assertEquals(26, starters.more.size)
        assertTrue(graph.count("symbol:") <= 9)
        assertEquals(1, graph.count("incoming:"))
        assertEquals(1, graph.count("outgoing:"))
    }
}
