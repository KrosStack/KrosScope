package io.github.krosstack.kscope.diagram.flow.walk.state

import io.github.krosstack.kscope.diagram.flow.FlowRequest
import io.github.krosstack.kscope.diagram.flow.walk.DeclarationWalk
import io.github.krosstack.kscope.diagram.flow.walk.FlowGraph
import io.github.krosstack.kscope.diagram.flow.walk.FlowPlaces
import io.github.krosstack.kscope.diagram.flow.walk.FlowReader
import io.github.krosstack.kscope.diagram.flow.walk.FlowWorld
import io.github.krosstack.kscope.diagram.flow.walk.StepReader
import io.github.krosstack.kscope.diagram.flow.walk.WalkGraph
import io.github.krosstack.kscope.model.RelationKind
import io.github.krosstack.kscope.model.SymbolId
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

internal class StateMergeTest {
    @Test
    fun `shared box facts preserve site order omissions and maximum test doubles in either merge order`() {
        for (order in listOf(listOf(1, 3), listOf(3, 1))) {
            val world = StateWorld()
            val main = walk(world.fixture, world.root)
            val property = world.property("state", 1)
            world.fixture.call(property, world.read)
            repeat(3) { world.fixture.call(world.read, world.fixture.function("tail$it")) }
            val merge = StateMerge(main)
            for (count in order) {
                val own = walk(world.fixture, property, depth = 1)
                val callback = own.boxes.single { it.declaration.id == world.read }
                callback.box = callback.box.copy(
                    testDoubles = count + 1,
                    outside = if (count == 3) listOf("zeta", "alpha") else emptyList(),
                )
                merge.add(StateCandidate(main.starters.single(), property), own, own.boxes.map { it.box.key }.toSet())
            }
            val box = merge.boxes.single { it.declaration.id == world.read }.box
            assertEquals(3, box.moreCalls)
            assertEquals(4, box.testDoubles)
            assertEquals(listOf("zeta", "alpha"), box.outside)
        }
    }

    @Test
    fun `a pruned call does not make a retained passed callback followed`() {
        val world = StateWorld()
        val main = walk(world.fixture, world.root)
        val property = world.property("state", 1)
        val branch = world.fixture.function("branch")
        world.fixture.step(property, world.read, RelationKind.REFERENCES, "callable-reference")
        world.fixture.call(property, branch, 2)
        world.fixture.call(branch, world.read)
        val own = walk(world.fixture, property)
        val keep = own.boxes.filter { it.declaration.id != branch }.map { it.box.key }.toSet()
        val merge = StateMerge(main)
        merge.add(StateCandidate(main.starters.single(), property), own, keep)
        assertTrue(merge.boxes.single { it.declaration.id == world.read }.box.isPassedOn)
        assertEquals(1, merge.boxes.single { it.declaration.id == property }.box.moreCalls)
    }

    private fun walk(world: FlowWorld, root: SymbolId, depth: Int? = null): WalkGraph {
        val reader = FlowReader(FlowGraph(world.world))
        val places = FlowPlaces(reader)
        return DeclarationWalk(reader, StepReader(reader, places), places, FlowRequest(root.value, depth = depth))
            .walk(world.world.symbols.getValue(root))
    }
}
