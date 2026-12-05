package io.github.krosstack.kscope.analyzer.android.linking

import io.github.krosstack.kscope.analyzer.android.resources.ResourceKey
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

private const val NOT_FOUND = "android.resource.not-found"
private const val SCOPE_UNKNOWN = "android.resource.scope-unknown"
private const val MALFORMED_KEY = "android.resource.malformed-key"
private const val CANDIDATES = "android.resource.candidates"

internal class ResourceLookup(graph: GraphReader) {
    private val context = LinkContext(graph)
    private val index = ResourceIndex(graph.symbols(SymbolQuery(category = SymbolCategory.RESOURCE, limit = ALL)))
    private val precedence = context.precedence

    fun answer(reference: SymbolicReference): Relationship {
        val key = keyOf(reference)
        val origin = reference.scope.sourceSet?.let(context::sourceSet)
        return when {
            key == null -> reference.answeredBy(Resolution.NotAnalysed(reference.key, ReasonCode(MALFORMED_KEY)))
            origin == null -> reference.answeredBy(Resolution.NotAnalysed(reference.key, ReasonCode(SCOPE_UNKNOWN)))
            else -> resolve(reference, key, origin)
        }
    }

    private fun resolve(reference: SymbolicReference, key: ResourceKey, origin: SourceSet): Relationship {
        val own = index.definitions(origin.module, key)
            .filter { precedence.appliesToSome(it.sourceSet, origin.id) }
        val isOwnApplicable = own.any { precedence.appliesTo(it.sourceSet, origin.id) }
        if (isOwnApplicable) return resolved(reference, precedence.best(own, origin.id), Certainty.EXACT, 1)
        val providers = context.dependencies(origin).map { index.definitions(it, key) }
            .map { candidates -> candidates.filter { precedence.appliesToSome(it.sourceSet, origin.id) } }
            .filter { it.isNotEmpty() }
        return when {
            providers.isEmpty() && own.isNotEmpty() ->
                resolved(reference, precedence.best(own, origin.id), Certainty.EXACT, 1)

            providers.isEmpty() -> reference.answeredBy(Resolution.Unresolved(reference.key, ReasonCode(NOT_FOUND)))

            own.isNotEmpty() -> resolved(reference, precedence.best(providers.first(), null), Certainty.PROBABLE, 1)

            providers.size == 1 -> resolved(reference, precedence.best(providers.single(), null), Certainty.EXACT, 1)

            else -> resolved(reference, precedence.best(providers.first(), null), Certainty.PROBABLE, providers.size)
        }
    }

    private fun resolved(reference: SymbolicReference, entry: LinkCandidate, certainty: Certainty, candidates: Int) =
        reference.answeredBy(
            Resolution.Resolved(NodeRef.OfSymbol(entry.symbolId), certainty),
            attributes = if (candidates > 1) mapOf(CANDIDATES to candidates.toString()) else emptyMap(),
        )

    private fun keyOf(reference: SymbolicReference): ResourceKey? {
        val type = reference.key.substringBefore('/', "")
        val name = reference.key.substringAfter('/', "")
        return if (type.isEmpty() || name.isEmpty()) null else ResourceKey(type, name)
    }
}
