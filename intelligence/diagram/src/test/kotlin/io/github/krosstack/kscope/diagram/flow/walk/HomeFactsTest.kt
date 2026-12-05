package io.github.krosstack.kscope.diagram.flow.walk

import io.github.krosstack.kscope.diagram.flow.FlowHomeKind
import io.github.krosstack.kscope.model.NodeRef
import io.github.krosstack.kscope.model.SymbolOrigin
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

internal class HomeFactsTest {
    @Test
    fun `declaring types provide stable homes independently of their display names`() {
        val world = FlowWorld()
        val owner = world.qualifiedType("a", "Store")
        val root = world.function("read", owner)
        val box = world.flow(root).boxes.single()
        assertEquals("Store", box.home)
        assertEquals(owner.value, box.homeKey)
        assertEquals(FlowHomeKind.TYPE, box.homeKind)
    }

    @Test
    fun `top level declarations carry the complete file identity`() {
        val world = FlowWorld()
        val root = world.function("read")
        val artifact = checkNotNull(world.world.symbols.getValue(root).declaration).artifact
        val box = world.flow(root).boxes.single()
        assertEquals("${artifact.repository.value}//${artifact.path.value}", box.homeKey)
        assertEquals(FlowHomeKind.FILE, box.homeKind)
    }

    @Test
    fun `generated declarations without a file carry their generator as home`() {
        val world = FlowWorld()
        val root = world.function("generated")
        val source = world.function("source")
        val symbol = world.world.symbols.getValue(root)
        world.world.symbols[root] = symbol.copy(
            declaration = null,
            origin = SymbolOrigin.Generated("generator", NodeRef.OfSymbol(source)),
        )
        val box = world.flow(root).boxes.first { it.isSelected }
        assertEquals("generator", box.home)
        assertEquals("generator", box.homeKey)
        assertEquals(FlowHomeKind.GENERATOR, box.homeKind)
    }

    @Test
    fun `a declaration without a home omits both home facts`() {
        val world = FlowWorld()
        val root = world.function("root")
        world.world.symbols[root] = world.world.symbols.getValue(root).copy(declaration = null)
        val box = world.flow(root).boxes.single()
        assertNull(box.home)
        assertNull(box.homeKey)
        assertNull(box.homeKind)
    }
}
