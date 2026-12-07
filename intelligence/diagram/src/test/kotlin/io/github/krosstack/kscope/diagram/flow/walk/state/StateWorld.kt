package io.github.krosstack.kscope.diagram.flow.walk.state

import io.github.krosstack.kscope.diagram.flow.FlowRequest
import io.github.krosstack.kscope.diagram.flow.walk.FlowWorld
import io.github.krosstack.kscope.model.RelationKind
import io.github.krosstack.kscope.model.SymbolId

internal class StateWorld {
    val fixture = FlowWorld()
    val screen = fixture.type("Screen")
    val store = fixture.type("Store", module = "storage")
    val root = fixture.function("save", fixture.type("Model"))
    val starter = fixture.function("render", screen)
    val write = fixture.function("write", store)
    val read = fixture.function("read", store)
    val request = FlowRequest(root.value, withState = true)

    init {
        fixture.call(starter, root)
        fixture.call(root, write)
    }

    fun property(name: String, line: Int): SymbolId {
        val property = fixture.world.property(name, screen)
        fixture.step(starter, property, RelationKind.REFERENCES, "read", line)
        return property
    }

    fun sharedProperty(): SymbolId {
        val property = property("state", 1)
        val other = fixture.function("renderAgain", screen)
        fixture.call(other, root)
        fixture.step(other, property, RelationKind.REFERENCES, "read")
        fixture.step(other, property, RelationKind.REFERENCES, "read", 2)
        fixture.call(property, read)
        return property
    }
}
