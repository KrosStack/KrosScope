package io.github.krosstack.kscope.diagram.flow.walk.type

import io.github.krosstack.kscope.diagram.fixture.facadeFunction
import io.github.krosstack.kscope.diagram.flow.FlowHomeKind
import io.github.krosstack.kscope.diagram.flow.walk.FlowWorld
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals

internal class TypeIdentityTest {
    @Test
    fun `two types with the same simple name in one module stay separate boxes`() {
        val world = FlowWorld()
        val root = world.type("Model")
        val member = world.function("start", root)
        val first = world.qualifiedType("a", "Store")
        val second = world.qualifiedType("b", "Store")
        world.call(member, world.function("write", first))
        world.call(member, world.function("read", second), 2)
        for (mix in 0..2) {
            val flow = world.flow(root, mix)
            assertEquals(
                setOf(first.value, second.value),
                flow.boxes.filter { it.name == "Store" }.map { it.symbol }.toSet(),
            )
            assertEquals(3, flow.boxes.size)
            assertEquals(flow.boxes.map { it.symbol }, flow.boxes.map { it.homeKey })
            assertEquals(setOf(FlowHomeKind.TYPE), flow.boxes.map { it.homeKind }.toSet())
            assertEquals(2, flow.arrows.size)
        }
    }

    @Test
    fun `the recorded declaring type takes precedence over a member descriptor scope`() {
        val world = FlowWorld()
        val root = world.type("Model")
        val member = world.function("start", root)
        val scope = world.type("Scope")
        val owner = world.type("Owner")
        val target = world.function("target", scope)
        world.world.symbols[target] = world.world.symbols.getValue(target).copy(container = owner)
        world.call(member, target)
        val flow = world.flow(root)
        assertEquals(listOf(root.value, owner.value), flow.boxes.map { it.symbol })
        assertEquals(owner.value, flow.boxes.last().homeKey)
        assertEquals(FlowHomeKind.TYPE, flow.boxes.last().homeKind)
    }

    @Test
    fun `a file facade without a declaring type stays a file box`() {
        val world = FlowWorld()
        val root = world.type("Model")
        val member = world.function("start", root)
        val target = world.world.facadeFunction("format", "TopKt")
        world.call(member, target)
        val flow = world.flow(root)
        assertEquals(listOf(root.value, null), flow.boxes.map { it.symbol })
        assertEquals("TopKt.kt", flow.boxes.last().name)
        val artifact = checkNotNull(world.world.symbols.getValue(target).declaration).artifact
        assertEquals("${artifact.repository.value}//${artifact.path.value}", flow.boxes.last().homeKey)
        assertEquals(FlowHomeKind.FILE, flow.boxes.last().homeKind)
    }

    @Test
    fun `a type without members still carries its home identity and kind`() {
        val world = FlowWorld()
        val root = world.type("Empty")
        val box = world.flow(root).boxes.single()
        assertEquals(root.value, box.homeKey)
        assertEquals(FlowHomeKind.TYPE, box.homeKind)
    }
}
