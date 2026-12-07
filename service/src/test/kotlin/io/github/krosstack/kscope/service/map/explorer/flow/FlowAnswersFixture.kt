package io.github.krosstack.kscope.service.map.explorer.flow

import io.github.krosstack.kscope.diagram.DiagramBuilder
import io.github.krosstack.kscope.diagram.flow.Flow
import io.github.krosstack.kscope.diagram.flow.FlowRequest
import io.github.krosstack.kscope.diagram.flow.FlowResult
import io.github.krosstack.kscope.model.RelationKind
import io.github.krosstack.kscope.model.Symbol
import io.github.krosstack.kscope.model.TextRange
import io.github.krosstack.kscope.service.map.WorkspaceMap
import io.github.krosstack.kscope.service.map.explorer.RelationsWorld
import io.github.krosstack.kscope.service.map.explorer.SnapshotGraph

internal class FlowAnswersFixture {
    val world = RelationsWorld(listOf(":app", ":one"))
    val model = world.symbol(":app", "Model", "kotlin.class")
    val root = world.symbol(":app", "save", owner = model)
    val screen = world.symbol(":app", "Screen", "kotlin.class")
    val starter = world.symbol(":app", "render", owner = screen)
    val state = world.symbol(":app", "state", "kotlin.property", screen)
    val store = world.symbol(":one", "Store", "kotlin.class")
    val read = world.symbol(":one", "read", owner = store)
    val write = world.symbol(":one", "write", owner = store)
    val callback = world.symbol(":app", "onSaved", owner = model)
    val contract = world.symbol(":app", "Contract", "kotlin.interface")
    val contractSave = world.symbol(":app", "save", owner = contract)

    init {
        world.link(starter, root)
        world.link(root, contractSave)
        implementations()
        world.link(root, callback, RelationKind.REFERENCES)
        world.links[world.links.lastIndex] = world.links.last().copy(subKind = "callable-reference")
        world.link(starter, state, RelationKind.REFERENCES)
        world.links[world.links.lastIndex] = world.links.last().copy(subKind = "read")
        world.link(state, read)
        world.link(world.testSymbol(":app", "check"), root)
        outsideCalls()
    }

    fun node(symbol: Symbol): String = checkNotNull(world.map().explorer.declarations.byId[symbol.id.value]?.branch).id

    fun flow(map: WorkspaceMap): Flow =
        (DiagramBuilder(SnapshotGraph(map.explorer)).flow(FlowRequest(root.id.value)) as FlowResult.Built).flow

    private fun implementations() {
        listOf("Remote", "Local").forEach { name ->
            val type = world.symbol(":one", name, "kotlin.class")
            val method = world.symbol(":one", "save", owner = type)
            world.link(method, contractSave, RelationKind.OVERRIDES)
            world.link(method, write)
        }
        val fake = world.symbol(":app", "Fake", "kotlin.class")
        val method = world.symbol(":app", "save", owner = fake)
        world.symbols[world.symbols.lastIndex] = method.copy(
            scope = method.scope.copy(sourceSet = world.tests.getValue(":app").id),
        )
        world.link(method, contractSave, RelationKind.OVERRIDES)
    }

    private fun outsideCalls() {
        listOf("launch", "put", "close", "flush", "commit").forEachIndexed { index, name ->
            world.open(write, name)
            val site = checkNotNull(write.declaration).copy(range = TextRange(index + 1, 1, index + 1, 2))
            world.links[world.links.lastIndex] = world.links.last().copy(site = site)
        }
    }
}
