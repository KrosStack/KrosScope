package io.github.krosstack.kscope.service.map

import io.github.krosstack.kscope.service.KrosScope
import io.github.krosstack.kscope.service.map.tree.MapFacts
import io.github.krosstack.kscope.spi.graph.RelationshipQuery
import io.github.krosstack.kscope.spi.graph.SymbolQuery
import java.time.Clock

/**
 * The map of the workspace as the index holds it now. It loads the index when that has not happened, and fails with
 * [io.github.krosstack.kscope.service.NotIndexedException] when there is none. The snapshot records [clock]'s instant
 * after copying the facts; every explorer tree request on this map reports that same instant.
 */
public fun KrosScope.workspaceMap(clock: Clock = Clock.systemUTC()): WorkspaceMap {
    memory.load()
    val graph = graph()
    val facts = MapFacts(
        workspace = workspaceRoot.fileName?.toString() ?: "workspace",
        level = memory.levelMemory.level()?.wireName,
        structure = graph.structure(),
        artifacts = graph.artifacts(),
        symbols = graph.symbols(SymbolQuery(limit = Int.MAX_VALUE)),
        relationships = graph.relationships(RelationshipQuery(limit = Int.MAX_VALUE)),
    )
    return WorkspaceMapBuilder(facts, clock).build()
}
