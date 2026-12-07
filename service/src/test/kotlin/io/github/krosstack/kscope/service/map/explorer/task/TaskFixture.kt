package io.github.krosstack.kscope.service.map.explorer.task

import io.github.krosstack.kscope.model.Symbol
import io.github.krosstack.kscope.retrieval.AnalysisResult
import io.github.krosstack.kscope.retrieval.AnalyzedQuery
import io.github.krosstack.kscope.retrieval.ChangeScope
import io.github.krosstack.kscope.retrieval.FileRole
import io.github.krosstack.kscope.retrieval.RankedFile
import io.github.krosstack.kscope.retrieval.RankedSymbol
import io.github.krosstack.kscope.retrieval.SignalContribution
import io.github.krosstack.kscope.retrieval.SignalKind
import io.github.krosstack.kscope.service.map.explorer.RelationsWorld

internal class TaskFixture {
    val world = RelationsWorld()
    val first = world.symbol(":two", "First", "kotlin.class")
    val member = world.symbol(":two", "run", owner = first)
    val second = world.symbol(":one", "Second")
    val third = world.symbol(":two", "Third")
    val test = world.testSymbol(":two", "checksFirst")
    val map = world.map()

    fun file(symbol: Symbol, signal: SignalKind = SignalKind.LEXICAL_SYMBOL): RankedFile = RankedFile(
        checkNotNull(symbol.declaration).artifact,
        1.0,
        FileRole.EDIT,
        listOf(SignalContribution(signal, 1.0)),
    )

    fun result(files: List<RankedFile> = listOf(file(first), file(second), file(third))): AnalysisResult =
        taskResult(files).copy(
            symbols = listOf(RankedSymbol(member, 2.0), RankedSymbol(first, 1.0)),
            tests = listOf(file(test, SignalKind.TEST_REFERENCE)),
        )
}

internal fun taskResult(files: List<RankedFile>): AnalysisResult = AnalysisResult(
    query = AnalyzedQuery("follow topic", listOf("follow", "topic"), emptyList(), emptyList(), emptyList()),
    files = files,
    symbols = emptyList(),
    modules = emptyList(),
    tests = emptyList(),
    boundaries = emptyList(),
    scope = ChangeScope(emptyList(), emptyList(), emptyList(), emptyList(), emptyList(), false),
    risks = emptyList(),
    unresolved = emptyList(),
    evidence = emptyMap(),
    confidence = "limited",
)
