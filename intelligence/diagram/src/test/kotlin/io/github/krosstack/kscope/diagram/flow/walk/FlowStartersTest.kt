package io.github.krosstack.kscope.diagram.flow.walk

import io.github.krosstack.kscope.diagram.DiagramBuilder
import io.github.krosstack.kscope.diagram.flow.FlowRequest
import io.github.krosstack.kscope.diagram.flow.FlowResult
import io.github.krosstack.kscope.model.Certainty
import io.github.krosstack.kscope.model.EvidenceClass
import io.github.krosstack.kscope.model.ModuleId
import io.github.krosstack.kscope.model.RelationKind
import io.github.krosstack.kscope.model.Scope
import io.github.krosstack.kscope.model.SourceSet
import io.github.krosstack.kscope.model.SourceSetId
import io.github.krosstack.kscope.model.SourceSetRole
import io.github.krosstack.kscope.model.SymbolFlag
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

internal class FlowStartersTest {
    @Test
    fun `a sited generated caller without a declaration is drawn by identity`() {
        val world = FlowWorld()
        val root = world.function("start")
        val caller = world.function("generated")
        world.call(caller, root)
        val symbol = world.world.symbols.getValue(caller)
        world.world.symbols[caller] = symbol.copy(declaration = null)
        val flow = world.flow(root)
        assertEquals(caller.value, flow.boxes.single { it.isStarter }.symbol)
        assertEquals(0, flow.counts.moreStarters)
    }

    @Test
    fun `inspected missing callers are skipped and zero slots leave callers uninspected`() {
        val world = FlowWorld()
        val root = world.function("start")
        val missing = world.function("missing")
        world.call(missing, root)
        world.world.symbols.remove(missing)
        for (limit in listOf(0, 4)) {
            val graph = FlowGraph(world.world)
            val flow = (FlowBuilder(graph).build(FlowRequest(root.value, starters = limit)) as FlowResult.Built).flow
            assertEquals(1, flow.boxes.size)
            assertEquals(if (limit == 0) 1 else 0, flow.counts.moreStarters)
            assertEquals(if (limit == 0) 1 else 2, graph.count("symbol:"))
        }
    }

    @Test
    fun `four starters are drawn and excess starters are counted`() {
        val world = FlowWorld()
        val root = world.function("start")
        repeat(6) { world.call(world.function("caller$it"), root) }
        val flow = world.flow(root)
        assertEquals(4, flow.boxes.count { it.isStarter })
        assertEquals(2, flow.counts.moreStarters)
        assertTrue(flow.boxes.filter { it.isStarter }.all { it.depth == -1 })
        assertTrue(flow.order.all { it.depth == 0 })
    }

    @Test
    fun `test flags and test source sets are counted once per declaration`() {
        val world = FlowWorld()
        val root = world.function("start")
        val test = world.function("test")
        val sourceTest = world.function("sourceTest")
        val set = SourceSetId("alpha//:app@test")
        world.world.sourceSets += SourceSet(
            set, ModuleId("alpha//:app"), "test", SourceSetRole.UNIT_TEST, emptyList(), emptyList(), emptyList(),
            emptyList(), EvidenceClass.BUILD_MODEL, Certainty.EXACT,
        )
        val symbol = world.world.symbols.getValue(test)
        world.world.symbols[test] = symbol.copy(flags = setOf(SymbolFlag.TEST))
        world.call(test, root)
        world.call(test, root, 2)
        world.call(sourceTest, root)
        val index = world.world.relationships.lastIndex
        world.world.relationships[index] = world.world.relationships[index].copy(scope = Scope(sourceSet = set))
        val flow = world.flow(root)
        assertEquals(2, flow.counts.testStarters)
        assertEquals(1, flow.boxes.size)
    }

    @Test
    fun `an implementation includes callers of every interface it overrides`() {
        val world = FlowWorld()
        val contract = world.function("load", world.type("Contract", kind = "kotlin.interface"))
        val implementation = world.function("load", world.type("Real"))
        val starter = world.function("screen")
        world.step(implementation, contract, RelationKind.OVERRIDES)
        world.call(starter, contract)
        val flow = world.flow(implementation)
        assertEquals(starter.value, flow.boxes.single { it.isStarter }.symbol)
        assertEquals(flow.root, flow.arrows.single().to)
    }

    @Test
    fun `a starter already reached downstream keeps its contents and ordinary depth`() {
        val world = FlowWorld()
        val root = world.function("start")
        val starter = world.function("caller")
        val end = world.function("end")
        world.call(root, starter)
        world.call(starter, root)
        world.call(starter, end, 2)
        val flow = world.flow(root)
        val box = flow.boxes.single { it.symbol == starter.value }
        assertTrue(box.isStarter)
        assertEquals(1, box.depth)
        assertEquals(3, flow.boxes.size)
    }

    @Test
    fun `a starter reached later in the walk never turns a callee into the selected box`() {
        val world = FlowWorld()
        val root = world.function("start")
        val middle = world.function("middle")
        val starter = world.function("caller")
        val tail = world.function("tail")
        world.call(root, middle)
        world.call(middle, starter)
        world.call(starter, root)
        world.call(starter, tail, 2)
        val flow = world.flow(root)
        assertEquals(listOf(flow.root), flow.boxes.filter { it.isSelected }.map { it.key })
        assertEquals(3, flow.boxes.single { it.symbol == tail.value }.depth)
        assertTrue(flow.boxes.single { it.symbol == starter.value }.isStarter)
    }

    @Test
    fun `two thousand callers use one incoming read and no caller link reads`() {
        val world = FlowWorld()
        val root = world.function("hub")
        repeat(2_000) { world.call(world.function("caller$it"), root) }
        val graph = FlowGraph(world.world)
        val flow = (DiagramBuilder(graph).flow(FlowRequest(root.value)) as FlowResult.Built).flow
        assertFalse(flow.counts.isCutByReadLimit)
        assertEquals(1_996, flow.counts.moreStarters)
        assertEquals(1, graph.count("incoming:"))
        assertEquals(1, graph.count("outgoing:"))
        assertTrue(graph.log.size < 20)
    }

    @Test
    fun `starter selection uses the sites of calls rather than declaration lines`() {
        val world = FlowWorld()
        val root = world.function("start")
        val first = world.function("zFirst", line = 10)
        val second = world.function("aSecond", line = 20)
        val firstSymbol = world.world.symbols.getValue(first)
        val secondSymbol = world.world.symbols.getValue(second)
        val artifact = firstSymbol.declaration?.artifact
        world.world.symbols[second] = secondSymbol.copy(
            declaration = secondSymbol.declaration?.let {
                it.copy(artifact = checkNotNull(artifact))
            },
        )
        world.call(first, root, 100)
        world.call(second, root, 1)
        val flow = world.flow(root, request = FlowRequest(root.value, starters = 1))
        assertEquals(second.value, flow.boxes.single { it.isStarter }.symbol)
        assertEquals(1, flow.counts.moreStarters)
    }

    @Test
    fun `a zero starter limit still counts callers without drawing them`() {
        val world = FlowWorld()
        val root = world.function("start")
        world.call(world.function("caller"), root)
        val flow = world.flow(root, request = FlowRequest(root.value, starters = 0))
        assertEquals(1, flow.boxes.size)
        assertEquals(1, flow.counts.moreStarters)
    }
}
