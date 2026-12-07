package io.github.krosstack.kscope.service.map.explorer.link

import io.github.krosstack.kscope.diagram.relation.RelationContext
import io.github.krosstack.kscope.service.map.explorer.tree.ExplorerBranch

private val declarableKinds = setOf("module", "group", "repository", "libraries", "library")

/**
 * No relation is called unused because the index does not record whether uses were analysed completely
 * for each source set.
 * The index level and stored facts are only proxies for that completeness.
 */
internal fun relationContext(peer: ExplorerBranch? = null): RelationContext =
    relationContext(canBeDeclared = peer?.kind in declarableKinds)

internal fun relationContext(canBeDeclared: Boolean): RelationContext = RelationContext(canBeDeclared = canBeDeclared)
