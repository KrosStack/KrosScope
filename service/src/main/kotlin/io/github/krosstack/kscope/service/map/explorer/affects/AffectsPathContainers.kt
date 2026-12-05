package io.github.krosstack.kscope.service.map.explorer.affects

import io.github.krosstack.kscope.model.RelationKind
import io.github.krosstack.kscope.model.Relationship
import io.github.krosstack.kscope.model.Resolution
import io.github.krosstack.kscope.retrieval.ImpactEntry
import io.github.krosstack.kscope.service.map.explorer.ExplorerIndex
import io.github.krosstack.kscope.service.map.explorer.link.LinkDirection
import io.github.krosstack.kscope.service.map.explorer.link.LinkProvenance

internal class AffectsPathContainers(private val index: ExplorerIndex) {
    private val provenance = LinkProvenance(index)

    fun group(entries: List<ImpactEntry>): Map<Boolean, List<ImpactEntry>> = entries.groupBy(::isTest)

    private fun isTest(entry: ImpactEntry): Boolean = index.testCode.isTest(entry.node, null) ||
        entry.path.filter { it.kind == RelationKind.DEPENDS_ON }.any(::isOnlyTestDependency)

    private fun isOnlyTestDependency(step: Relationship): Boolean {
        val target = (step.resolution as? Resolution.Resolved)?.target ?: return false
        val links = index.snapshotLinks.outgoing(step.from).filter {
            it.kind == RelationKind.DEPENDS_ON && (it.resolution as? Resolution.Resolved)?.target == target
        }.toList()
        return links.isNotEmpty() && links.all { provenance.isPeerTestCode(it, LinkDirection.INCOMING) }
    }
}
