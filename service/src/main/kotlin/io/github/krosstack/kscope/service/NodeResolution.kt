package io.github.krosstack.kscope.service

import io.github.krosstack.kscope.service.graph.PointLookups
import io.github.krosstack.kscope.service.lookup.NodeResolver
import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient

@Serializable
public data class NodeResolution(
    public val requested: String,
    public val candidates: List<String>,
    @Transient public val chosenIn: String? = null,
)

public fun KrosScope.resolveNode(query: String, askedFrom: String? = null): NodeResolution =
    nodeResolver().resolve(query, askedFrom)

/**
 * A resolver for several queries asked one after the other: what it reads for one file is read once. It holds what it
 * read, so it serves the commands that made it and is dropped when they end, before the index can change.
 */
public fun KrosScope.nodeResolver(): NodeResolver {
    memory.requireIndexed()
    return NodeResolver(this, PointLookups(graph()))
}
