package io.github.krosstack.kscope.service.map.explorer

import io.github.krosstack.kscope.model.Relationship
import io.github.krosstack.kscope.model.Resolution
import io.github.krosstack.kscope.model.Symbol
import io.github.krosstack.kscope.spi.graph.RelationshipQuery
import io.github.krosstack.kscope.spi.graph.SymbolQuery

internal fun Symbol.matches(query: SymbolQuery): Boolean = listOf(
    query.name == null || name == query.name,
    query.qualifiedName == null || qualifiedName == query.qualifiedName,
    query.kindId == null || kind.id == query.kindId,
    query.category == null || kind.category == query.category,
    query.artifact == null || declaration?.artifact == query.artifact,
    query.container == null || container == query.container,
    query.flag == null || query.flag in flags,
).all { it }

internal fun Relationship.matches(query: RelationshipQuery): Boolean = listOf(
    query.kinds.isEmpty() || kind in query.kinds,
    query.subKind == null || subKind == query.subKind,
    query.evidenceClass == null || evidenceClass == query.evidenceClass,
    query.resolved == null || (resolution is Resolution.Resolved) == query.resolved,
).all { it }
