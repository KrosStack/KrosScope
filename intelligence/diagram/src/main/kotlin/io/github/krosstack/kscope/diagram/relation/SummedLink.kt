package io.github.krosstack.kscope.diagram.relation

import io.github.krosstack.kscope.diagram.dependency.ModuleDependencyKind
import io.github.krosstack.kscope.model.RelationKind

public data class SummedLink(
    public val kind: RelationKind,
    public val subKind: String? = null,
    public val count: Int = 1,
    public val dependencyKind: ModuleDependencyKind? = null,
    public val isFromTests: Boolean = false,
)
