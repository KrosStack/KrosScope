package io.github.krosstack.kscope.service.map.explorer

import io.github.krosstack.kscope.model.NodeRef
import io.github.krosstack.kscope.retrieval.ChangeScope
import io.github.krosstack.kscope.retrieval.FileRole
import io.github.krosstack.kscope.retrieval.ImpactEntry
import io.github.krosstack.kscope.retrieval.ImpactResult
import io.github.krosstack.kscope.retrieval.RankedFile
import io.github.krosstack.kscope.retrieval.RankedSymbol
import io.github.krosstack.kscope.service.map.WorkspaceMap
import io.github.krosstack.kscope.service.map.explorer.affects.AffectsAnswer
import io.github.krosstack.kscope.service.map.explorer.affects.AffectsSelection
import io.github.krosstack.kscope.service.map.explorer.link.RowLimit
import io.github.krosstack.kscope.service.map.explorer.task.TaskAnswer
import io.github.krosstack.kscope.service.map.explorer.task.taskResult

internal fun questionEntries(map: WorkspaceMap, world: RelationsWorld): List<Pair<String, String?>> {
    val roots = world.symbols.map { NodeRef.OfSymbol(it.id) }
    val selection = checkNotNull(AffectsSelection.of(map.explorer, "m:repo//:app", null))
    val result = ImpactResult(
        requested = selection.text,
        roots = roots.take(1),
        affected = roots.drop(1).map { ImpactEntry(it, 1, "exact", emptyList()) },
        scope = ChangeScope(emptyList(), emptyList(), emptyList(), emptyList(), emptyList(), false),
        tests = emptyList(),
        unresolved = emptyList(),
    )
    val affected = checkNotNull(AffectsAnswer(map.explorer, selection).of(result, RowLimit.ALL))
    val files = checkNotNull(map.explorer.data.facts).artifacts.map {
        RankedFile(it.ref, 1.0, FileRole.EDIT, emptyList())
    }
    val task = TaskAnswer(map.explorer).of(
        taskResult(files).copy(symbols = world.symbols.map { RankedSymbol(it, 1.0) }),
        RowLimit.ALL,
    )
    val affects = (affected.groups + affected.tests).flatMap { group ->
        listOfNotNull(group.node?.let { it to null }) + group.rows.map { it.node to null }
    }
    val tasks = (task.groups + task.tests).flatMap { it.rows }.flatMap { row ->
        listOf(row.node to null) + row.declarations.map { it.node to it.symbol }
    }
    check(affects.isNotEmpty() && tasks.any { it.second != null })
    return affects + tasks
}
