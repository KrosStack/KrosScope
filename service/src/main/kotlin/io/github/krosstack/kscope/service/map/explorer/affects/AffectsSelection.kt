package io.github.krosstack.kscope.service.map.explorer.affects

import io.github.krosstack.kscope.service.map.explorer.ExplorerIndex

internal data class AffectsSelection(val subject: String, val text: String, val kind: String) {
    companion object {
        fun of(index: ExplorerIndex, node: String, symbol: String?): AffectsSelection? {
            val branch = index.tree.nodes[node] ?: return null
            val declaration = symbol?.let(index.declarations.byId::get)
            return when {
                symbol != null -> declaration?.takeIf { it.branch?.let(branch::contains) == true }?.let {
                    AffectsSelection(index.subjects.declaration(it).title, symbol, "declaration")
                }

                branch.kind == "file" -> branch.raw?.path?.let {
                    AffectsSelection(index.subjects.node(branch).title, it, "file")
                }

                branch.kind == "module" ->
                    AffectsSelection(index.subjects.node(branch).title, branch.id.removePrefix("m:"), "module")

                else -> null
            }
        }
    }
}
