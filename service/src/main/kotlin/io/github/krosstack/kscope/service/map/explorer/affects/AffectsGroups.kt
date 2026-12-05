package io.github.krosstack.kscope.service.map.explorer.affects

import io.github.krosstack.kscope.diagram.relation.relationCount
import io.github.krosstack.kscope.retrieval.ImpactEntry
import io.github.krosstack.kscope.service.map.explorer.ExplorerIndex
import io.github.krosstack.kscope.service.map.explorer.key.CertaintyTags
import io.github.krosstack.kscope.service.map.explorer.link.RowLimit
import io.github.krosstack.kscope.service.map.explorer.link.moreRows
import io.github.krosstack.kscope.service.map.explorer.link.shownRows

internal class AffectsGroups(private val index: ExplorerIndex) {
    fun of(files: List<AffectedFile>, modules: List<AffectedModule>, limit: RowLimit): List<AffectsGroup> {
        val byModule = files.groupBy { it.place.group }
        val containers = modules.associateBy { it.module.id.value }
        return (byModule.keys + containers.keys).map { key ->
            val rows = byModule[key].orEmpty()
            val container = containers[key]
            val entry = container?.entries.orEmpty().representativeAffectsEntry()
            val distance = entry?.distance ?: rows.mapNotNull { it.distance }.minOrNull()
            distance to group(key, rows, container, entry, limit)
        }.sortedWith(
            compareBy<Pair<Int?, AffectsGroup>, Int?>(nullsLast()) { it.first }
                .thenBy { it.second.module.orEmpty() }.thenBy { it.second.node.orEmpty() },
        ).map { it.second }
    }

    private fun group(
        key: String,
        files: List<AffectedFile>,
        container: AffectedModule?,
        entry: ImpactEntry?,
        limit: RowLimit,
    ): AffectsGroup {
        val shown = files.shownRows(limit)
        val place = files.firstOrNull()?.place
        val branch = index.tree.nodes["m:$key"]?.takeIf { it.kind == "module" }
        return AffectsGroup(
            module = container?.module?.let(index.places.modules::name) ?: place?.module,
            repository = place?.repository ?: index.places.repository(branch)?.label,
            rows = shown.map { it.row },
            more = moreRows(files.size - shown.size),
            node = branch?.id,
            steps = entry?.distance?.let { relationCount(it, "step") },
            tags = CertaintyTags.of(entry?.certainty),
        )
    }
}
