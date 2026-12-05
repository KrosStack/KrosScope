package io.github.krosstack.kscope.service.map.explorer.affects

import io.github.krosstack.kscope.diagram.relation.relationCount
import io.github.krosstack.kscope.retrieval.ImpactResult
import io.github.krosstack.kscope.service.map.explorer.ExplorerIndex
import io.github.krosstack.kscope.service.map.explorer.link.RowLimit

internal class AffectsAnswer(private val index: ExplorerIndex, private val selection: AffectsSelection) {
    fun of(result: ImpactResult, limit: RowLimit = RowLimit.FIRST): ExplorerAffects? {
        if (result.roots.isEmpty()) return null
        val files = AffectsFiles(index).collect(result).sortedWith(ROW_ORDER)
        val shown = files.take(FILE_LIMIT)
        val containers = AffectsContainers(index).collect(result)
        val groups = AffectsGroups(index)
        val production = groups.of(shown.filterNot { it.isTest }, containers.filterNot { it.isTest }, limit)
        val tests = groups.of(shown.filter { it.isTest }, containers.filter { it.isTest }, limit)
        return ExplorerAffects(
            subject = selection.subject,
            groups = production,
            tests = tests,
            cut = "The list was cut at ${relationCount(FILE_LIMIT, "file")}.".takeIf { files.size > FILE_LIMIT },
            finding = when {
                result.unresolved.isNotEmpty() ->
                    "Impact is incomplete because some relationships are unresolved or not analysed."

                production.isEmpty() && tests.isEmpty() ->
                    "Nothing else in the project is affected by changing this ${selection.kind}."

                else -> null
            },
        )
    }

    private companion object {
        const val FILE_LIMIT = 5_000
        val ROW_ORDER = compareBy<AffectedFile, Int?>(nullsLast()) { it.distance }
            .thenBy(String.CASE_INSENSITIVE_ORDER) { it.row.name }.thenBy { it.row.node }
    }
}
