package io.github.krosstack.kscope.diagram.flow.name

import io.github.krosstack.kscope.diagram.emit.flow.SequenceReading
import io.github.krosstack.kscope.diagram.flow.walk.FlowWorld
import io.github.krosstack.kscope.model.RepoPath
import kotlin.test.Test
import kotlin.test.assertEquals

internal class ReceiverFlowTest {
    @Test
    fun `flow boxes and sequence messages preserve distinct extension receivers`() {
        val world = FlowWorld()
        val root = world.function("run", world.type("Runner"))
        val extensions = listOf("String", "Int").map { receiver ->
            world.function("read", parameters = "this:$receiver")
        }
        extensions.forEachIndexed { index, id ->
            val symbol = world.world.symbols.getValue(id)
            val site = checkNotNull(symbol.declaration)
            world.world.symbols[id] = symbol.copy(
                declaration = site.copy(artifact = site.artifact.copy(path = RepoPath("src/main/Extensions.kt"))),
            )
            world.call(root, id, index + 1)
        }

        val flow = world.flow(root)
        val boxes = extensions.map { id -> flow.boxes.single { it.symbol == id.value } }

        assertEquals(listOf("String.read", "Int.read"), boxes.map { it.name })
        assertEquals(listOf(null, null), boxes.map { it.suffix })
        assertEquals(listOf("String.read", "Int.read"), SequenceReading.read(flow).steps.map { it.text })
    }
}
