package io.github.krosstack.kscope.service.map.explorer.affects

import io.github.krosstack.kscope.model.Certainty
import io.github.krosstack.kscope.model.NodeRef
import io.github.krosstack.kscope.model.RelationKind
import io.github.krosstack.kscope.model.Relationship
import io.github.krosstack.kscope.model.Resolution
import io.github.krosstack.kscope.retrieval.ImpactEntry
import io.github.krosstack.kscope.service.map.explorer.ExplorerIndex
import io.github.krosstack.kscope.service.map.explorer.link.LinkDirection
import io.github.krosstack.kscope.service.map.explorer.link.LinkProvenance

internal class ProductionDependencies(index: ExplorerIndex) {
    private val nodes = (
        index.data.facts?.structure?.modules.orEmpty().map { NodeRef.OfModule(it.id) } +
            index.data.facts?.structure?.sourceSets.orEmpty().map { NodeRef.OfSourceSet(it.id) }
        ).filterNot { index.testCode.isTest(it, null) }.toSet()
    private val incoming = incoming(index)

    fun distances(roots: List<NodeRef>): Map<NodeRef, Int> = entries(roots).mapValues { it.value.distance }

    fun entries(roots: List<NodeRef>): Map<NodeRef, ImpactEntry> {
        val reached = roots.filter { it in nodes }.associateWith { ImpactEntry(it, 0, "exact", emptyList()) }
            .toMutableMap()
        val queue = ArrayDeque(reached.keys)
        while (queue.isNotEmpty()) {
            val node = queue.removeFirst()
            for (link in incoming[node].orEmpty()) {
                if (link.from !in reached) {
                    reached[link.from] = entry(reached.getValue(node), link)
                    queue.addLast(link.from)
                }
            }
        }
        return reached
    }

    private fun entry(parent: ImpactEntry, link: Relationship): ImpactEntry {
        val certainty = (link.resolution as Resolution.Resolved).certainty
        val weakest = maxOf(Certainty.valueOf(parent.certainty.uppercase()), certainty)
        return ImpactEntry(link.from, parent.distance + 1, weakest.name.lowercase(), parent.path + link)
    }

    private fun incoming(index: ExplorerIndex): Map<NodeRef, List<Relationship>> {
        val provenance = LinkProvenance(index)
        return index.snapshotLinks.ofKinds(setOf(RelationKind.DEPENDS_ON))
            .filter { it.from in nodes && !provenance.isPeerTestCode(it, LinkDirection.INCOMING) }
            .mapNotNull { link ->
                (link.resolution as? Resolution.Resolved)?.target?.takeIf { it in nodes }?.let { it to link }
            }.groupBy({ it.first }, { it.second })
    }
}
