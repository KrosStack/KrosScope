package io.github.krosstack.kscope.diagram.flow.walk.type

import io.github.krosstack.kscope.diagram.flow.FlowKind
import io.github.krosstack.kscope.diagram.flow.FlowRequest
import io.github.krosstack.kscope.diagram.flow.FlowResult
import io.github.krosstack.kscope.diagram.flow.role.Role
import io.github.krosstack.kscope.diagram.flow.walk.FlowBuilder
import io.github.krosstack.kscope.diagram.flow.walk.FlowGraph
import io.github.krosstack.kscope.diagram.flow.walk.FlowWorld
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

internal class TypeWalkTest {
    @Test
    fun `member flows reopen depth cuts after a shorter route is activated`() {
        val world = FlowWorld()
        val root = world.type("Model")
        world.depthShortcut(world.function("start", root))
        val flow = world.flow(root, request = FlowRequest(root.value, depth = 3))
        assertEquals(7, flow.boxes.size)
        assertEquals(3, flow.boxes.single { it.name == "E" }.depth)
        assertEquals(0, flow.boxes.sumOf { it.moreCalls })
    }

    @Test
    fun `three members collapse into their owning type two other types and a top level file`() {
        val world = FlowWorld()
        val root = world.type("Model")
        val first = world.function("first", root, line = 1)
        val second = world.function("second", root, line = 3)
        val third = world.function("third", root, line = 5)
        world.call(first, world.function("write", world.type("Store", module = "storage")))
        world.call(second, world.function("send", world.type("Client", module = "network")))
        world.call(third, world.function("format"))
        val flow = world.flow(root)
        assertEquals(FlowKind.TYPE, flow.kind)
        assertEquals(4, flow.boxes.size)
        assertEquals(listOf("Model", "Store", "Client", "format.kt"), flow.boxes.map { it.name })
        assertNull(flow.boxes.last().symbol)
        assertEquals(3, flow.counts.members)
        assertEquals(3, flow.counts.membersWalked)
        assertEquals(3, flow.arrows.size)
    }

    @Test
    fun `only the first fourteen members by source line are walked`() {
        val world = FlowWorld()
        val root = world.type("Large")
        repeat(17) { index ->
            val member = world.function("member$index", root, line = index + 1)
            world.call(member, world.function("target$index", world.type("Target$index")))
        }
        val flow = world.flow(root)
        assertEquals(17, flow.counts.members)
        assertEquals(14, flow.counts.membersWalked)
        assertTrue(flow.boxes.none { it.name == "Target14" })
        assertTrue(flow.boxes.any { it.name == "Target13" })
    }

    @Test
    fun `a type without functions keeps its own module band`() {
        val world = FlowWorld()
        val root = world.type("Empty", module = "domain")
        val flow = world.flow(root)
        assertEquals(1, flow.boxes.size)
        assertEquals(":domain", flow.bands.single().label)
        assertEquals(root.value, flow.boxes.single().symbol)
        assertEquals(0, flow.counts.membersWalked)
    }

    @Test
    fun `the state switch has no effect at the type level`() {
        val world = FlowWorld()
        val root = world.type("Empty")
        val flow = world.flow(root, request = FlowRequest(root.value, withState = true))
        assertNull(flow.state)
        assertEquals(0, flow.counts.stateProperties)
    }

    @Test
    fun `a file group has the UI role only when every grouped function has it`() {
        val world = FlowWorld()
        val root = world.type("Model")
        val member = world.function("start", root)
        val first = world.function("first")
        val second = world.function("second")
        val firstSymbol = world.world.symbols.getValue(first)
        val secondSymbol = world.world.symbols.getValue(second)
        val location = checkNotNull(firstSymbol.declaration)
        world.world.symbols[first] = firstSymbol.copy(attributes = mapOf("annotations" to "Composable"))
        world.world.symbols[second] = secondSymbol.copy(declaration = location)
        world.call(member, first)
        world.call(member, second, 2)
        assertEquals(Role.FUNCTION, world.flow(root).boxes.single { it.symbol == null }.role)
        world.world.symbols[second] = world.world.symbols.getValue(second).copy(
            attributes = mapOf("annotations" to "Composable"),
        )
        assertEquals(Role.UI_FUNCTION, world.flow(root).boxes.single { it.symbol == null }.role)
    }

    @Test
    fun `member walks share a fourteen box cap with their three starters`() {
        val world = FlowWorld()
        val root = world.type("Model")
        val member = world.function("start", root)
        var tail = member
        repeat(20) {
            val next = world.function("step$it")
            world.call(tail, next)
            tail = next
        }
        repeat(3) { world.call(world.function("caller$it"), member) }
        val flow = world.flow(root)
        assertEquals(14, flow.boxes.size)
        assertEquals(3, flow.boxes.count { it.isStarter })
        assertEquals(1, flow.boxes.sumOf { it.moreCalls })
        assertEquals(1, flow.counts.membersWalked)
    }

    @Test
    fun `a type identity stays a type box when the budget prevents reading its facts`() {
        val world = FlowWorld()
        val root = world.type("Model")
        val member = world.function("start", root)
        val other = world.type("Other")
        world.call(member, world.function("target", other))
        val result = FlowBuilder(FlowGraph(world.world), 6).build(FlowRequest(root.value))
        val flow = (result as FlowResult.Built).flow
        assertTrue(flow.counts.isCutByReadLimit)
        assertEquals(other.value, flow.boxes.single { it.name == "Other" }.symbol)
    }
}
