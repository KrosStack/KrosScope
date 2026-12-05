package io.github.krosstack.kscope.service.map.explorer.task

import io.github.krosstack.kscope.model.NodeRef
import io.github.krosstack.kscope.retrieval.AnalysisResult
import io.github.krosstack.kscope.retrieval.RankedFile
import io.github.krosstack.kscope.service.map.explorer.ExplorerIndex
import io.github.krosstack.kscope.service.map.explorer.link.RowLimit
import io.github.krosstack.kscope.service.map.explorer.link.moreRows
import io.github.krosstack.kscope.service.map.explorer.link.shownRows

internal class TaskAnswer(private val index: ExplorerIndex) {
    private val places = index.places
    private val testCode = index.testCode

    fun of(result: AnalysisResult, limit: RowLimit = RowLimit.FIRST): ExplorerTasks {
        val declarations = TaskDeclarations(index).of(result.symbols)
        val covering = result.tests.filter { testCode.isTest(NodeRef.OfArtifact(it.artifact), null) }
        val files = (result.files + covering).groupBy { it.artifact }.values.mapNotNull {
            file(it, declarations, limit)
        }
        val production = files.filterNot { it.isTest }
        val tests = files.filter { it.isTest }
        val shown = production.shownRows(limit)
        val shownTests = tests.shownRows(limit)
        return ExplorerTasks(
            query = result.query.text,
            groups = groups(shown),
            tests = groups(shownTests),
            finding = "No file of the project matches these words.".takeIf { files.isEmpty() },
            more = moreRows(production.size - shown.size),
            moreTests = moreRows(tests.size - shownTests.size),
        )
    }

    private fun file(
        ranked: List<RankedFile>,
        declarations: Map<String, List<TaskDeclaration>>,
        limit: RowLimit,
    ): TaskFile? {
        val artifact = ranked.first().artifact
        val place = places.file(artifact) ?: return null
        val members = declarations[place.branch.id].orEmpty()
        val shown = members.shownRows(limit)
        return TaskFile(
            place = place,
            row = TaskRow(
                node = place.branch.id,
                name = place.branch.label,
                icon = "file",
                reasons = ranked.flatMap { it.reasons }.sortedByDescending { it.score }
                    .map { describe(it.signal).reason }.distinct().take(REASON_LIMIT),
                declarations = shown,
                moreDeclarations = moreRows(members.size - shown.size),
            ),
            isTest = testCode.isTest(NodeRef.OfArtifact(artifact), null),
        )
    }

    private fun groups(files: List<TaskFile>): List<TaskGroup> = files.groupBy { it.place.group }.values.map { group ->
        val place = group.first().place
        TaskGroup(place.module, place.repository, group.map { it.row })
    }

    private companion object {
        const val REASON_LIMIT = 3
    }
}
