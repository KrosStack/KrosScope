package io.github.krosstack.kscope.service.map.explorer.uses

import io.github.krosstack.kscope.model.Relationship

internal class CountingRelationships(private val relationships: List<Relationship>) : AbstractList<Relationship>() {
    var reads: Int = 0
        private set
    override val size: Int get() = relationships.size

    override fun get(index: Int): Relationship {
        reads++
        return relationships[index]
    }
}
