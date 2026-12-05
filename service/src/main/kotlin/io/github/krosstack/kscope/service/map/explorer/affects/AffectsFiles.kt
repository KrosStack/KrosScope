package io.github.krosstack.kscope.service.map.explorer.affects

import io.github.krosstack.kscope.diagram.relation.relationCount
import io.github.krosstack.kscope.model.ArtifactRef
import io.github.krosstack.kscope.model.NodeRef
import io.github.krosstack.kscope.retrieval.ImpactEntry
import io.github.krosstack.kscope.retrieval.ImpactResult
import io.github.krosstack.kscope.service.map.explorer.ExplorerIndex
import io.github.krosstack.kscope.service.map.explorer.key.CertaintyTags

internal class AffectsFiles(index: ExplorerIndex) {
    private val places = index.places
    private val testCode = index.testCode

    fun collect(result: ImpactResult): List<AffectedFile> {
        val byFile = result.affected.flatMap { entry -> files(entry.node).map { it to entry } }
            .groupBy({ it.first }, { it.second })
        val covering = result.tests.filterNot { isSelected(it, result.roots) }
        return (byFile.keys + covering).distinct().mapNotNull { ref ->
            row(ref, byFile[ref].orEmpty())
        }
    }

    private fun row(ref: ArtifactRef, entries: List<ImpactEntry>): AffectedFile? {
        val place = places.file(ref) ?: return null
        val declarations = entries.mapNotNull { (it.node as? NodeRef.OfSymbol)?.id }.distinct().size
        val entry = entries.representativeAffectsEntry()
        val distance = entry?.distance
        val counts = if (declarations > 0) listOf(relationCount(declarations, "declaration")) else emptyList()
        return AffectedFile(
            place = place,
            row = AffectsRow(
                node = place.branch.id,
                name = place.branch.label,
                icon = place.branch.kind,
                steps = distance?.let { relationCount(it, "step") },
                counts = counts,
                tags = CertaintyTags.of(entry?.certainty),
            ),
            distance = distance,
            isTest = testCode.isTest(NodeRef.OfArtifact(ref), null),
        )
    }

    private fun files(node: NodeRef): List<ArtifactRef> = when (node) {
        is NodeRef.OfArtifact -> listOf(node.ref)
        is NodeRef.OfSymbol -> listOfNotNull(places.file(node)?.branch?.let(places::artifact))
        is NodeRef.OfModule, is NodeRef.OfSourceSet, is NodeRef.OfExternal -> emptyList()
    }

    private fun isSelected(ref: ArtifactRef, roots: List<NodeRef>): Boolean {
        val place = places.file(ref) ?: return false
        return roots.any { root ->
            when (root) {
                is NodeRef.OfArtifact -> root.ref == ref
                is NodeRef.OfSymbol -> places.file(root)?.branch?.id == place.branch.id
                is NodeRef.OfModule -> root.id.value == place.group
                is NodeRef.OfSourceSet, is NodeRef.OfExternal -> false
            }
        }
    }
}
