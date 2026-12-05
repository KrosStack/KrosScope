package io.github.krosstack.kscope.service.map.explorer.declaration

import io.github.krosstack.kscope.diagram.flow.name.DeclarationName
import io.github.krosstack.kscope.diagram.flow.role.RoleProof
import io.github.krosstack.kscope.model.Symbol
import io.github.krosstack.kscope.model.SymbolId
import io.github.krosstack.kscope.service.map.explorer.tree.ExplorerBranch

internal data class ExplorerDeclaration(
    val symbol: Symbol,
    val name: DeclarationName,
    val branch: ExplorerBranch?,
    val owner: SymbolId?,
    val role: RoleProof,
    val isTest: Boolean,
)
