package io.github.krosstack.kscope.diagram.emit.flow

import io.github.krosstack.kscope.diagram.flow.FlowHomeKind
import io.github.krosstack.kscope.diagram.flow.walk.FlowWorld
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

internal class SequenceIdentityTest {
    @Test
    fun `nested type names in one package and band include enclosing types`() {
        val world = FlowWorld()
        val first = world.world.type("Store", owner = world.type("A"))
        val second = world.world.type("Store", owner = world.type("B"))
        val root = world.function("read", first)
        world.call(root, world.function("write", second))
        val text = SequenceMermaid.render(world.flow(root))
        assertTrue("participant p0 as A.Store\n" in text)
        assertTrue("participant p1 as B.Store\n" in text)
        assertTrue("p0->>p1: write\n" in text)
        assertEquals(2, text.lines().count { "participant" in it })
    }

    @Test
    fun `nested and top level types with one name remain distinguishable`() {
        val world = FlowWorld()
        val nested = world.world.type("Store", owner = world.type("A"))
        val root = world.function("read", nested)
        world.call(root, world.function("write", world.type("Store")))
        val text = SequenceMermaid.render(world.flow(root))
        assertTrue("participant p0 as A.Store\n" in text)
        assertTrue("participant p1 as Store\n" in text)
        assertTrue("p0->>p1: write\n" in text)
    }

    @Test
    fun `two nested types and a top level type of one name in one package and band stay apart`() {
        val world = FlowWorld()
        val first = world.world.type("Store", owner = world.type("A"))
        val second = world.world.type("Store", owner = world.type("B"))
        val root = world.function("read", first)
        val middle = world.function("write", second)
        world.call(root, middle)
        world.call(middle, world.function("flush", world.type("Store")))
        val text = SequenceMermaid.render(world.flow(root))
        assertTrue("participant p0 as A.Store\n" in text)
        assertTrue("participant p1 as B.Store\n" in text)
        assertTrue("participant p2 as Store\n" in text)
        assertEquals(3, text.lines().count { "participant" in it })
    }

    @Test
    fun `equal type names in one band produce separate qualified participants`() {
        val world = FlowWorld()
        val first = world.qualifiedType("a", "Store")
        val second = world.qualifiedType("b", "Store")
        val root = world.function("read", first)
        world.call(root, world.function("write", second))
        val text = SequenceMermaid.render(world.flow(root))
        assertTrue("participant p0 as Store (a)\n" in text)
        assertTrue("participant p1 as Store (b)\n" in text)
        assertTrue("p0->>p1: write\n" in text)
        assertEquals(2, text.lines().count { "participant" in it })
    }

    @Test
    fun `equal file names in one band use their folders to distinguish homes`() {
        val original = FlowFixture.function()
        val boxes = original.boxes.map { box ->
            when (box.key) {
                "b0", "b4" -> box.copy(
                    home = "Actions.kt",
                    homeKey = "app//a/Actions.kt",
                    homeKind = FlowHomeKind.FILE,
                )

                "b2", "b1" -> box.copy(
                    band = 0,
                    home = "Actions.kt",
                    homeKey = "app//b/Actions.kt",
                    homeKind = FlowHomeKind.FILE,
                )

                else -> box
            }
        }
        val flow = original.copy(boxes = boxes)
        val text = SequenceMermaid.render(flow)
        assertTrue("as Actions.kt (a)\n" in text)
        assertTrue("as Actions.kt (b)\n" in text)
    }
}
