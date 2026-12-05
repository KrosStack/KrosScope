package io.github.krosstack.kscope.diagram.dependency

import io.github.krosstack.kscope.model.ModuleId
import io.github.krosstack.kscope.model.NodeRef
import io.github.krosstack.kscope.model.RelationKind
import io.github.krosstack.kscope.model.Relationship
import io.github.krosstack.kscope.model.Resolution
import io.github.krosstack.kscope.spi.graph.GraphReader
import io.github.krosstack.kscope.spi.graph.RelationshipQuery

/**
 * Reads the DEPENDS_ON kind index once per instance. Only resolved module-to-module declarations participate;
 * the external-library twin of a cross-repository maven-coordinates edge is excluded.
 */
public class ModuleDependencies(reader: GraphReader) {
    private val sourceSets = reader.structure().sourceSets.associateBy { it.id }
    private val declarations = reader.relationships(
        RelationshipQuery(kinds = setOf(RelationKind.DEPENDS_ON), limit = Int.MAX_VALUE),
    ).mapNotNull { dependency -> modulePair(dependency)?.let { it to dependency } }
        .groupBy({ it.first }, { moduleDependencyKind(it.second, sourceSets[it.second.scope.sourceSet]) })
        .mapValues { (_, kinds) ->
            if (ModuleDependencyKind.PRODUCTION in kinds) ModuleDependencyKind.PRODUCTION else ModuleDependencyKind.TEST
        }

    public val testSupportModules: Set<ModuleId> = declarations.entries
        .groupBy { it.key.second }
        .filterValues { consumers ->
            consumers.any { it.key.first != it.key.second } && consumers.all { it.value == ModuleDependencyKind.TEST }
        }
        .keys.sortedBy { it.value }.toSet()

    /** Returns null when no resolved module dependency was declared for this pair. */
    public fun kind(from: ModuleId, to: ModuleId): ModuleDependencyKind? = declarations[from to to]

    private fun modulePair(dependency: Relationship): Pair<ModuleId, ModuleId>? {
        val from = (dependency.from as? NodeRef.OfModule)?.id
        val target = (dependency.resolution as? Resolution.Resolved)?.target
        val to = (target as? NodeRef.OfModule)?.id
        return if (dependency.kind == RelationKind.DEPENDS_ON && from != null && to != null) from to to else null
    }
}
