package io.github.krosstack.kscope.cli.command

import io.github.krosstack.kscope.cli.ResolvedOptions
import io.github.krosstack.kscope.cli.lookup.DeclarationValues
import io.github.krosstack.kscope.cli.lookup.askedFrom
import io.github.krosstack.kscope.cli.lookup.declarationValue
import io.github.krosstack.kscope.cli.lookup.fromFolder
import io.github.krosstack.kscope.cli.text.AnalyzeText
import io.github.krosstack.kscope.cli.text.UnitCardText
import io.github.krosstack.kscope.cli.text.card.UnitCard
import io.github.krosstack.kscope.cli.text.card.UnitCards
import io.github.krosstack.kscope.cli.text.card.UnitFacts
import io.github.krosstack.kscope.cli.text.format.Readings
import io.github.krosstack.kscope.cli.text.format.TextContext
import io.github.krosstack.kscope.model.ArtifactRef
import io.github.krosstack.kscope.model.NodeRef
import io.github.krosstack.kscope.model.Symbol
import io.github.krosstack.kscope.model.SymbolId
import io.github.krosstack.kscope.model.WorkspaceLocations
import io.github.krosstack.kscope.retrieval.AnalysisResult
import io.github.krosstack.kscope.retrieval.MlMode
import io.github.krosstack.kscope.retrieval.RetrievalStage
import io.github.krosstack.kscope.service.ArtifactKind
import io.github.krosstack.kscope.service.KrosScope
import io.github.krosstack.kscope.service.NodeResolution
import io.github.krosstack.kscope.service.artifactKinds
import io.github.krosstack.kscope.service.lookup.RepositoryNarrowing
import io.github.krosstack.kscope.service.lookup.SearchOrigin
import io.github.krosstack.kscope.service.lookup.narrowingFor
import io.github.krosstack.kscope.service.neighbourhood
import io.github.krosstack.kscope.service.resolveNode
import io.github.krosstack.kscope.service.workspaceLocations

/** What `analyze` found out for its argument, with the first line that says how the argument was read. */
internal sealed interface AnalyzeOutcome {
    val locations: WorkspaceLocations
    val chosenIn: String? get() = null
    val origin: SearchOrigin get() = SearchOrigin()

    fun render(text: String, context: TextContext): String

    class Task(
        private val result: AnalysisResult,
        private val kinds: Map<ArtifactRef, ArtifactKind>,
        private val reading: String,
        override val locations: WorkspaceLocations,
        override val origin: SearchOrigin,
    ) : AnalyzeOutcome {
        override fun render(text: String, context: TextContext): String =
            AnalyzeText.render(result, context, kinds, reading)
    }

    class Card(
        private val card: UnitCard,
        private val reading: String,
        override val locations: WorkspaceLocations,
        override val chosenIn: String?,
    ) : AnalyzeOutcome {
        override fun render(text: String, context: TextContext): String =
            UnitCardText.render(card, text, context, reading)
    }

    data object NoUnit : AnalyzeOutcome {
        override val locations: WorkspaceLocations = WorkspaceLocations.SINGLE

        override fun render(text: String, context: TextContext): String =
            UnitCardText.missing(text, context, Readings.NAME_REQUESTED)
    }
}

/** Asks the service what [routing] calls for: a card for a name or file, otherwise a task analysis. */
internal fun KrosScope.analyzeAs(
    text: String,
    routing: Routing,
    ml: MlMode,
    stage: RetrievalStage,
    options: ResolvedOptions,
): AnalyzeOutcome {
    val narrowing = narrowingFor(options.askedFrom())
    if (routing.reading == Reading.TASK) {
        if (!routing.requested) rejectPathWithoutDirectory(text)
        return analyzeTask(text, Readings.TASK, ml, stage, narrowing)
    }
    val resolution = resolveNode(routing.argument, options.askedFrom())
    val card = unitCard(resolution, options)
    return when {
        card != null -> AnalyzeOutcome.Card(card, readingOf(card, text), workspaceLocations(), resolution.chosenIn)
        routing.requested -> AnalyzeOutcome.NoUnit
        else -> analyzeTask(text, Readings.taskAfterMiss(text), ml, stage, narrowing)
    }
}

private fun KrosScope.rejectPathWithoutDirectory(text: String) {
    val token = text.trim()
    if (token.none(Char::isWhitespace)) resolveNode(token)
}

private fun readingOf(card: UnitCard, text: String): String =
    if (card.kind == UnitCards.FILE_KIND) Readings.file(text) else Readings.name(text)

private fun KrosScope.analyzeTask(
    text: String,
    reading: String,
    ml: MlMode,
    stage: RetrievalStage,
    narrowing: RepositoryNarrowing?,
): AnalyzeOutcome {
    val result = analyze(text, stage = stage, ml = ml, within = narrowing?.repository)
    val kinds = artifactKinds(AnalyzeText.relevantFiles(result))
    val origin = SearchOrigin.limited(narrowing, result.searchCapped)
    return AnalyzeOutcome.Task(result, kinds, reading, workspaceLocations(), origin)
}

private fun KrosScope.unitCard(resolution: NodeResolution, options: ResolvedOptions): UnitCard? {
    val node = resolution.candidates.first()
    val impact = impact(node)
    val neighbourhood = neighbourhood(node)
    val isUnit = neighbourhood.symbol != null || impact.roots.any { it is NodeRef.OfArtifact }
    if (!isUnit) return null
    val others = resolution.candidates.drop(1)
    val byId = if (others.isEmpty()) emptyMap() else symbolsById(others)
    val values = DeclarationValues(this, options)
    val alternatives = others.mapNotNull { byId[it] }.map { it to values.of(it.id.value) }
    val card = UnitCards.of(UnitFacts(node, neighbourhood, impact, alternatives, workspaceLocations()))
    val names = if (others.isEmpty()) listOf(card.pick) else emptyList()
    val pick = declarationValue(node, names, options::fromFolder) { resolveNode(it, options.askedFrom()) }
    return card.copy(pick = if (pick == node) values.of(node) else pick)
}

private fun KrosScope.symbolsById(others: List<String>): Map<String, Symbol> =
    graph().symbolsById(others.map(::SymbolId)).associateBy { it.id.value }
