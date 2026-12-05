package io.github.krosstack.kscope.service.map.explorer.hierarchy

import io.github.krosstack.kscope.model.SymbolCategory
import io.github.krosstack.kscope.service.map.WorkspaceMap
import io.github.krosstack.kscope.service.map.explorer.ExplorerIndex
import io.github.krosstack.kscope.service.map.explorer.declaration.ExplorerDeclaration
import io.github.krosstack.kscope.service.map.explorer.link.RowLimit
import kotlinx.serialization.Serializable

/** A type family with bounded levels and counted headings for its selected members. */
@Serializable
public data class ExplorerHierarchy(
    public val above: HierarchyLevel,
    public val here: HierarchyBox,
    public val below: HierarchyLevel,
    public val overrides: List<HierarchyOverride>,
    public val overriding: List<HierarchyOverride>,
    public val overridesTitle: String? = null,
    public val overridingTitle: String? = null,
) {
    public val hasContent: Boolean
        get() = above.boxes.isNotEmpty() || below.boxes.isNotEmpty() || overrides.isNotEmpty() ||
            overriding.isNotEmpty()
}

/**
 * Returns the selected type's family. Each side holds its first nine boxes and the label of the rest, or all ten
 * boxes when folding would hide only one. [RowLimit.ALL] returns every box.
 */
public fun WorkspaceMap.explorerHierarchy(symbol: String, limit: RowLimit = RowLimit.FIRST): ExplorerHierarchy? =
    explorer.declarations.byId[symbol]?.let { explorer.hierarchyOf(it, limit) }

internal fun ExplorerIndex.hierarchyOf(
    declaration: ExplorerDeclaration,
    limit: RowLimit = RowLimit.FIRST,
): ExplorerHierarchy? = declaration.takeIf { it.symbol.kind.category == SymbolCategory.TYPE }
    ?.let { HierarchyBuilder(this, it).build(limit) }
