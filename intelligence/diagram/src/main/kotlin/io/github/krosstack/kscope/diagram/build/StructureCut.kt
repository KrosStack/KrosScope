package io.github.krosstack.kscope.diagram.build

import io.github.krosstack.kscope.diagram.Diagram
import io.github.krosstack.kscope.diagram.DiagramEdge
import io.github.krosstack.kscope.diagram.DiagramRequest
import io.github.krosstack.kscope.diagram.DiagramResult
import io.github.krosstack.kscope.diagram.DrawnState
import io.github.krosstack.kscope.diagram.emit.structure.StructureComments
import io.github.krosstack.kscope.diagram.emit.structure.StructureMermaid

internal class StructureCut {
    /**
     * Measures prefixes one by one, largest first: dropping lines changes titles and omission sentences,
     * so a smaller picture can have longer source. A floor or a binary search could reject a prefix that fits.
     * If none fits, repeats at the smallest measured length until a candidate fits its own limit. Lengths change
     * only with the printed limit's width (and singular at one); an Int has at most ten digits, so only a few
     * increases are possible. An uncut candidate has constant length and needs no adjustment.
     */
    fun apply(picture: StructurePicture, request: DiagramRequest): DiagramResult {
        val original = picture.diagram
        val allowed = original.edges.take(request.links.coerceAtLeast(0))
        var characters = request.characters
        while (true) {
            var minimum = Int.MAX_VALUE
            for (count in allowed.size downTo 0) {
                val linkLimit = request.links.takeIf { count == allowed.size && allowed.size < original.edges.size }
                val characterLimit = characters.takeIf { count < allowed.size }
                val result = retain(picture, allowed.take(count), linkLimit, characterLimit)
                val size = StructureMermaid.render(result).length
                if (size <= characters && characters == request.characters) return DiagramResult.Built(result)
                if (size <= characters) return DiagramResult.BudgetTooSmall(characters)
                minimum = minOf(minimum, size)
            }
            characters = minimum
        }
    }

    private fun retain(
        picture: StructurePicture,
        edges: List<DiagramEdge>,
        linkLimit: Int?,
        characterLimit: Int?,
    ): Diagram {
        val original = picture.diagram
        val cut = linkLimit != null || characterLimit != null
        val used = edges.flatMap { listOf(it.from, it.to) }.toSet()
        val nodes = original.nodes.filter { !cut || it.selected || it.id in used }
        val retained = nodes.map { it.id }.toSet()
        val reasons = original.reasons.map { it.id }.toSet()
        val dropped = original.edges.drop(edges.size)
        val counts = DrawnState.entries.associateWith { state -> dropped.count { it.weakest == state } }
            .filterValues { it > 0 }
        val diagram = reasonsAndGroups(
            original.copy(
                nodes = nodes,
                edges = edges,
                omitted = original.omitted.copy(
                    nodes = original.nodes.filter { it.id !in retained }
                        .sumOf { if (it.kind == "group") it.modules else 1 },
                    unresolved = original.omitted.unresolved + dropped.filter { it.to in reasons }
                        .sumOf { it.byState.values.sum() },
                    linksByState = counts,
                    linkLimit = linkLimit,
                    characterLimit = characterLimit,
                ),
            ),
        )
        return diagram.copy(title = picture.title.render(diagram), legend = StructureComments.key(diagram))
    }

    companion object {
        fun reasonsAndGroups(diagram: Diagram): Diagram {
            val used = diagram.edges.flatMap { listOf(it.from, it.to) }.toSet()
            val nodes = diagram.nodes.map { it.id }.toSet()
            val groups = diagram.groups.map { group -> group.copy(members = group.members.filter { it in nodes }) }
                .filter { it.members.isNotEmpty() }
            val counts = diagram.edges.groupingBy { it.to }.fold(0) { count, edge ->
                count + edge.byState.values.sum()
            }
            val reasons = diagram.reasons.filter { it.id in used }.map { reason ->
                reason.copy(count = counts[reason.id] ?: 0)
            }
            return diagram.copy(groups = groups, reasons = reasons)
        }
    }
}
