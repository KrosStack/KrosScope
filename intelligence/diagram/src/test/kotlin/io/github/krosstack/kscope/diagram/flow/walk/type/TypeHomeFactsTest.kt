package io.github.krosstack.kscope.diagram.flow.walk.type

import io.github.krosstack.kscope.diagram.fixture.facadeFunction
import io.github.krosstack.kscope.diagram.flow.FlowBox
import io.github.krosstack.kscope.diagram.flow.FlowContractWorld
import io.github.krosstack.kscope.diagram.flow.FlowHomeKind
import io.github.krosstack.kscope.diagram.flow.FlowRequest
import io.github.krosstack.kscope.diagram.flow.declaringType
import io.github.krosstack.kscope.diagram.flow.flowKind
import io.github.krosstack.kscope.diagram.flow.walk.DeclarationWalk
import io.github.krosstack.kscope.diagram.flow.walk.FlowGraph
import io.github.krosstack.kscope.diagram.flow.walk.FlowPlaces
import io.github.krosstack.kscope.diagram.flow.walk.FlowReader
import io.github.krosstack.kscope.diagram.flow.walk.FlowWorld
import io.github.krosstack.kscope.diagram.flow.walk.StepReader
import io.github.krosstack.kscope.diagram.flow.walk.WalkGraph
import io.github.krosstack.kscope.model.Symbol
import io.github.krosstack.kscope.model.SymbolCategory
import io.github.krosstack.kscope.model.SymbolId
import io.github.krosstack.kscope.model.SymbolKind
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals

internal class TypeHomeFactsTest {
    @Test
    fun `type boxes keep the declaration homes across every fixture`() {
        val kinds = mutableSetOf<FlowHomeKind?>()
        for (world in fixtures()) {
            val types = world.world.symbols.values.filter { it.kind.category == SymbolCategory.TYPE }
            for (selected in types) {
                for (mix in 0..2) {
                    val graph = typeWalk(world, selected, mix)
                    assertHomes(world, selected, graph)
                    kinds += graph.boxes.map { it.box.homeKind }
                }
            }
        }
        assertEquals(setOf(FlowHomeKind.TYPE, FlowHomeKind.FILE, FlowHomeKind.GENERATOR, null), kinds)
    }

    @Test
    fun `a generated Checksum contract keeps its generator home at the type level`() {
        val world = FlowContractWorld()
        val owner = checkNotNull(world.fixture.world.symbols.getValue(world.external).container)
        val box = world.fixture.flow(owner).boxes.single { it.symbol == world.contract.value }
        assertEquals("jni", box.homeKey)
        assertEquals(FlowHomeKind.GENERATOR, box.homeKind)
    }

    private fun fixtures(): List<FlowWorld> {
        val starter = TypeAggregationWorld()
        starter.downstreamStarter()
        val repeated = TypeAggregationWorld()
        repeated.repeatedFacts()
        val passed = TypeAggregationWorld()
        passed.passedStarter()
        return listOf(starter.fixture, repeated.fixture, passed.fixture, FlowContractWorld().fixture, fileFixture())
    }

    private fun fileFixture(): FlowWorld {
        val world = FlowWorld()
        val root = world.type("Model")
        world.type("Empty")
        val first = world.function("first", root)
        val second = world.function("second", root)
        val file = world.world.facadeFunction("format", "TopKt")
        val other = world.function("other")
        val location = world.world.symbols.getValue(file).declaration
        world.world.symbols[other] = world.world.symbols.getValue(other).copy(declaration = location)
        world.call(first, file)
        world.call(second, other)
        val left = world.qualifiedType("left", "Store")
        val right = world.qualifiedType("right", "Store")
        world.call(first, world.function("write", left), 2)
        world.call(second, world.function("read", right), 2)
        val screen = world.type("Screen")
        for (name in listOf("initialize", "initializeAgain")) {
            val constructor = world.function(name, screen)
            val symbol = world.world.symbols.getValue(constructor)
            world.world.symbols[constructor] = symbol.copy(
                kind = SymbolKind("java.constructor", SymbolCategory.CALLABLE),
            )
            world.call(constructor, first)
        }
        val homeless = world.function("homeless")
        world.world.symbols[homeless] = world.world.symbols.getValue(homeless).copy(declaration = null)
        world.call(second, homeless, 3)
        return world
    }

    private fun typeWalk(world: FlowWorld, selected: Symbol, mix: Int): WalkGraph {
        val reader = FlowReader(FlowGraph(world.world, mix))
        val places = FlowPlaces(reader)
        return TypeWalk(reader, places, StepReader(reader, places)).walk(selected, FlowRequest(selected.id.value))
    }

    private fun assertHomes(world: FlowWorld, selected: Symbol, graph: WalkGraph) {
        for (node in graph.boxes) {
            val homes = node.sourceDeclarations.map { declarationBox(world, it) }
                .map { it.homeKey to it.homeKind }.toSet()
            val context = "${selected.id.value}: ${node.box.name}"
            assertEquals(1, homes.size, context)
            assertEquals(homes.single(), node.box.homeKey to node.box.homeKind, context)
        }
    }

    private fun declarationBox(world: FlowWorld, id: SymbolId): FlowBox {
        val symbol = world.world.symbols.getValue(id)
        val selected = if (flowKind(symbol) == null) {
            world.world.symbols.getValue(checkNotNull(declaringType(symbol)).id)
        } else {
            symbol
        }
        val reader = FlowReader(FlowGraph(world.world))
        val places = FlowPlaces(reader)
        val walk = DeclarationWalk(reader, StepReader(reader, places), places, FlowRequest(selected.id.value))
        return walk.walk(selected).boxes.single { it.box.isSelected }.box
    }
}
