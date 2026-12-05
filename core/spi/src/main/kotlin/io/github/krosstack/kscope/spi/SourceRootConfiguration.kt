package io.github.krosstack.kscope.spi

import io.github.krosstack.kscope.model.KscopeJson
import io.github.krosstack.kscope.model.Module
import io.github.krosstack.kscope.model.SourceRootKind
import kotlinx.serialization.builtins.ListSerializer

/**
 * Persists the source kinds whose directories a build script clears explicitly in module attributes. Conventions
 * must not supply roots for these kinds. Missing attributes, including in
 * older models, mean no declaration was recorded.
 * Unresolved directory values require a provider diagnostic and do not establish an explicit difference.
 */
public object SourceRootConfiguration {
    private const val PREFIX = "kscope.source-kinds."
    private val serializer = ListSerializer(SourceRootKind.serializer())

    public fun attributes(kindsBySourceSet: Map<String, List<SourceRootKind>>): Map<String, String> = kindsBySourceSet
        .filterValues { it.isNotEmpty() }.toSortedMap().mapKeys { PREFIX + it.key }.mapValues { (_, kinds) ->
            KscopeJson.encodeToString(serializer, kinds.distinct().sortedBy { it.value })
        }

    public fun configuredKinds(module: Module, sourceSet: String): List<SourceRootKind> =
        module.attributes[PREFIX + sourceSet]?.let { KscopeJson.decodeFromString(serializer, it) }.orEmpty()
}
