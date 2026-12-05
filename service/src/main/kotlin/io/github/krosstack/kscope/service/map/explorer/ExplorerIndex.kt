package io.github.krosstack.kscope.service.map.explorer

import io.github.krosstack.kscope.service.map.MapData
import io.github.krosstack.kscope.service.map.MapOverview
import io.github.krosstack.kscope.service.map.explorer.affects.ProductionDependencies
import io.github.krosstack.kscope.service.map.explorer.declaration.ExplorerDeclarations
import io.github.krosstack.kscope.service.map.explorer.link.DeclarationLinks
import io.github.krosstack.kscope.service.map.explorer.link.ExplorerPlaces
import io.github.krosstack.kscope.service.map.explorer.link.ExplorerTestCode
import io.github.krosstack.kscope.service.map.explorer.link.SnapshotLinks
import io.github.krosstack.kscope.service.map.explorer.selection.SelectionSubjects
import io.github.krosstack.kscope.service.map.explorer.selection.SelectionTabs
import io.github.krosstack.kscope.service.map.explorer.tree.ExplorerTreeIndex
import io.github.krosstack.kscope.service.map.explorer.uses.TreeUsesIndex

internal class ExplorerIndex(overview: MapOverview, val data: MapData) {
    val tree: ExplorerTreeIndex = ExplorerTreeIndex(overview, data)
    val declarations: ExplorerDeclarations by lazy { ExplorerDeclarations(data, tree, SnapshotGraph(this)) }
    val snapshotLinks: SnapshotLinks by lazy { SnapshotLinks(data.edges) }
    val links: DeclarationLinks by lazy { DeclarationLinks(data, declarations, snapshotLinks) }
    val treeUses: TreeUsesIndex by lazy { TreeUsesIndex(tree, data.edges, declarations) }
    val subjects: SelectionSubjects by lazy { SelectionSubjects(this) }
    val tabs: SelectionTabs by lazy { SelectionTabs(this) }
    val places: ExplorerPlaces by lazy { ExplorerPlaces(this) }
    val testCode: ExplorerTestCode by lazy { ExplorerTestCode(this) }
    val productionDependencies: ProductionDependencies by lazy { ProductionDependencies(this) }
}
