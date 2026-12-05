package io.github.krosstack.kscope.service.map.edges

import io.github.krosstack.kscope.model.RelationKind
import io.github.krosstack.kscope.model.Relationship
import io.github.krosstack.kscope.model.Resolution
import io.github.krosstack.kscope.service.map.tree.NONE
import io.github.krosstack.kscope.service.map.tree.NodeIndex

/** Places relationship endpoints on the tree, leaving absent endpoints at [NONE]. */
internal class EdgeScan(private val relationships: List<Relationship>, private val index: NodeIndex) {
    fun table(): EdgeTable {
        val fromNodes = IntArray(relationships.size) { NONE }
        val toNodes = IntArray(relationships.size) { NONE }
        relationships.forEachIndexed { position, relationship ->
            if (relationship.kind != RelationKind.CONTAINS) {
                fromNodes[position] = index.of(relationship.from)
                val target = (relationship.resolution as? Resolution.Resolved)?.target
                if (target != null) toNodes[position] = index.of(target)
            }
        }
        return EdgeTable(relationships, fromNodes, toNodes)
    }
}
