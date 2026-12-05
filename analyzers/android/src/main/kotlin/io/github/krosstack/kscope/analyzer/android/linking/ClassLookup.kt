package io.github.krosstack.kscope.analyzer.android.linking

import io.github.krosstack.kscope.model.Certainty
import io.github.krosstack.kscope.model.NodeRef
import io.github.krosstack.kscope.model.ReasonCode
import io.github.krosstack.kscope.model.Relationship
import io.github.krosstack.kscope.model.Resolution
import io.github.krosstack.kscope.model.SourceSet
import io.github.krosstack.kscope.model.SymbolCategory
import io.github.krosstack.kscope.model.SymbolicReference
import io.github.krosstack.kscope.spi.graph.GraphReader
import io.github.krosstack.kscope.spi.graph.SymbolQuery

private const val NOT_FOUND = "jvm.class.not-found"
private const val SCOPE_UNKNOWN = "jvm.class.scope-unknown"
private const val CANDIDATES = "jvm.class.candidates"
private const val TYPE_ALIAS = "kotlin.typealias"

internal class ClassLookup(private val graph: GraphReader) {
    private val context = LinkContext(graph)
    private val classesByName = HashMap<String, List<LinkCandidate>>()

    fun answer(reference: SymbolicReference): Relationship {
        val origin = reference.scope.sourceSet?.let(context::sourceSet)
        return if (origin == null) {
            reference.answeredBy(Resolution.NotAnalysed(reference.key, ReasonCode(SCOPE_UNKNOWN)))
        } else {
            resolve(reference, origin)
        }
    }

    private fun resolve(reference: SymbolicReference, origin: SourceSet): Relationship {
        val classes = classesNamed(reference.key).filter { context.precedence.appliesToSome(it.sourceSet, origin.id) }
        val visible = (listOf(origin.module) + context.dependencies(origin))
            .firstNotNullOfOrNull { module -> classes.filter { it.module == module }.takeIf { it.isNotEmpty() } }
        return when {
            visible == null -> reference.answeredBy(Resolution.Unresolved(reference.key, ReasonCode(NOT_FOUND)))
            visible.size == 1 -> resolved(reference, visible.single(), Certainty.EXACT, 1)
            else -> resolved(reference, best(visible, origin), Certainty.PROBABLE, visible.size)
        }
    }

    private fun best(visible: List<LinkCandidate>, origin: SourceSet): LinkCandidate =
        context.precedence.best(visible, origin.id.takeIf { visible.first().module == origin.module })

    private fun resolved(reference: SymbolicReference, target: LinkCandidate, certainty: Certainty, count: Int) =
        reference.answeredBy(
            Resolution.Resolved(NodeRef.OfSymbol(target.symbolId), certainty),
            attributes = if (count > 1) mapOf(CANDIDATES to count.toString()) else emptyMap(),
        )

    private fun classesNamed(qualifiedName: String): List<LinkCandidate> = classesByName.getOrPut(qualifiedName) {
        graph.symbols(SymbolQuery(qualifiedName = qualifiedName, limit = ALL))
            .filter { it.kind.category == SymbolCategory.TYPE && it.kind.id != TYPE_ALIAS }
            .mapNotNull(context::candidateOf)
            .sortedBy { it.symbolId.value }
    }
}
