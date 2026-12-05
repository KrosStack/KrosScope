package io.github.krosstack.kscope.service.map.explorer.inside

import io.github.krosstack.kscope.diagram.layers.LayerNode
import io.github.krosstack.kscope.diagram.layers.Layers
import io.github.krosstack.kscope.service.map.explorer.ExplorerIndex
import io.github.krosstack.kscope.service.map.explorer.tree.ExplorerBranch

internal class InsideLayout(private val index: ExplorerIndex, shown: List<ExplorerBranch>, plain: List<InsidePair>) {
    private val layering = Layers.of(shown.map { LayerNode(it.id, it.insideLabel()) }, plain.map { it.edge() })
    val parts: List<InsidePart> = layering.parts.filter { it.members.size > 1 }
        .mapIndexed { position, part -> InsidePart(position, part.members) }
    private val partsByNode = parts.flatMap { part -> part.members.map { it to part.part } }.toMap()
    val boxes: List<InsideBox> = shown.map(::box).sortedWith(
        compareBy<InsideBox> { it.layer }.thenBy { positionInPart(it) }
            .thenBy(String.CASE_INSENSITIVE_ORDER) { it.label }.thenBy { it.node },
    )

    fun isShortcut(pair: InsidePair): Boolean = pair.edge() in layering.shortcuts

    fun loose(branch: ExplorerBranch): InsideBox = InsideBox(
        node = branch.id,
        kind = branch.kind,
        icon = branch.kind,
        label = branch.insideLabel(),
        fact = index.subjects.quietFact(branch),
        isTestOnly = index.subjects.isTestOnly(branch),
    )

    private fun box(branch: ExplorerBranch): InsideBox = loose(branch).copy(
        layer = layering.layerOf(branch.id),
        part = partsByNode[branch.id],
    )

    private fun positionInPart(box: InsideBox): Int = layering.partOf(box.node)?.members?.indexOf(box.node) ?: 0
}
