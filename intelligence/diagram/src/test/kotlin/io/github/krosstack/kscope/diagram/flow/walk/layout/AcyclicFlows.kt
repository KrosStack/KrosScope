package io.github.krosstack.kscope.diagram.flow.walk.layout

import io.github.krosstack.kscope.diagram.flow.Flow
import io.github.krosstack.kscope.diagram.flow.FlowRequest
import io.github.krosstack.kscope.diagram.flow.walk.FlowWorld
import io.github.krosstack.kscope.diagram.flow.walk.state.StateWorld
import io.github.krosstack.kscope.model.RelationKind

internal object AcyclicFlows {
    fun all(): List<Flow> = listOf(
        chain(),
        diamondAcrossBands(),
        implementations(),
        callbackAndCaller(),
        manyStarters(),
        fanOutBeyondCap(),
        mutualCalls(),
        typeLevel(),
        withState(),
    )

    private fun chain(): Flow {
        val world = FlowWorld()
        val root = world.function("start", module = "ui")
        val middle = world.function("middle", module = "domain")
        world.call(root, middle)
        world.call(middle, world.function("end", module = "storage"))
        return world.flow(root)
    }

    private fun diamondAcrossBands(): Flow {
        val world = FlowWorld()
        val root = world.function("start", module = "ui")
        val left = world.function("left", module = "domain")
        val right = world.function("right", module = "domain")
        val end = world.function("end", module = "storage")
        val nearEnd = world.function("nearEnd", module = "storage")
        world.call(root, end)
        world.call(root, left, 2)
        world.call(root, right, 3)
        world.call(left, right)
        world.call(right, nearEnd)
        world.call(nearEnd, end)
        return world.flow(root)
    }

    private fun implementations(): Flow {
        val world = FlowWorld()
        val root = world.function("load", world.type("Contract", kind = "kotlin.interface"))
        repeat(2) {
            val implementation = world.function("load", world.type("Real$it", module = "storage$it"))
            world.step(implementation, root, RelationKind.OVERRIDES)
            world.call(implementation, world.function("end$it", module = "disk"))
        }
        world.call(world.function("caller", module = "ui"), root)
        return world.flow(root)
    }

    private fun callbackAndCaller(): Flow {
        val world = FlowWorld()
        val root = world.function("start")
        val callback = world.function("callback", module = "domain")
        val caller = world.function("caller", module = "domain")
        world.step(root, callback, RelationKind.REFERENCES, "callable-reference")
        world.call(root, caller, 2)
        world.call(caller, callback)
        world.call(callback, world.function("end", module = "storage"))
        return world.flow(root)
    }

    private fun manyStarters(): Flow {
        val world = FlowWorld()
        val root = world.function("hub", module = "domain")
        repeat(6) { world.call(world.function("caller$it", module = "ui$it"), root) }
        world.call(root, world.function("end", module = "storage"))
        return world.flow(root)
    }

    private fun fanOutBeyondCap(): Flow {
        val world = FlowWorld()
        val root = world.function("start")
        repeat(30) {
            val child = world.function("child$it", module = if (it % 2 == 0) "domain" else "storage")
            world.call(root, child, it + 1)
            world.call(child, world.function("grandchild$it", module = "disk"))
        }
        return world.flow(root)
    }

    private fun mutualCalls(): Flow {
        val world = FlowWorld()
        val root = world.function("first")
        val other = world.function("second", module = "other")
        world.call(root, other)
        world.call(other, root)
        return world.flow(root)
    }

    private fun typeLevel(): Flow {
        val world = FlowWorld()
        val root = world.type("Model")
        repeat(3) { index ->
            val member = world.function("action$index", root, line = index + 1)
            world.call(member, world.function("effect$index", world.type("Store$index", module = "storage$index")))
        }
        return world.flow(root)
    }

    private fun withState(): Flow {
        val world = StateWorld()
        val property = world.property("state", 1)
        world.fixture.call(property, world.read)
        return world.fixture.flow(world.root, request = FlowRequest(world.root.value, withState = true))
    }
}
