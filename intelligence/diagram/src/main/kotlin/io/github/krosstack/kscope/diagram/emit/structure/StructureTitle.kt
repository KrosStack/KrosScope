package io.github.krosstack.kscope.diagram.emit.structure

import io.github.krosstack.kscope.diagram.Diagram
import io.github.krosstack.kscope.diagram.DiagramKind
import io.github.krosstack.kscope.diagram.DiagramNode

internal data class StructureTitle(
    val kind: DiagramKind,
    val subject: String?,
    val modules: Int,
    val connections: Int,
    val grouped: Boolean,
) {
    fun render(diagram: Diagram): String {
        val heading = subject?.let { "$it: " }.orEmpty()
        return heading + boxes(diagram) + ", " + lines(pairCount(diagram))
    }

    private fun boxes(diagram: Diagram): String {
        val unit = if (kind == DiagramKind.MODULES) "module" else "repository"
        val retained = diagram.nodes.sumOf(::moduleCount)
        val count = if (retained == modules) {
            counted(modules, unit)
        } else {
            "${counted(retained, unit).substringBefore(' ')} of ${counted(modules, unit)}"
        }
        return count + if (grouped) " in ${counted(diagram.nodes.size, "box")}" else ""
    }

    private fun lines(drawn: Int): String {
        val unit = if (kind == DiagramKind.MODULES) "dependency" else "connection"
        val noun = counted(connections, unit) + if (grouped) " between them" else ""
        return if (drawn == connections) noun else "${counted(drawn, unit).substringBefore(' ')} of $noun drawn"
    }

    companion object {
        fun of(diagram: Diagram, subject: String?): StructureTitle = StructureTitle(
            diagram.kind,
            subject,
            diagram.nodes.sumOf(::moduleCount),
            pairCount(diagram) + diagram.omitted.shortcuts,
            diagram.nodes.any { it.kind == "group" },
        )

        fun nearModules(depth: Int, name: String): String = "Modules within ${counted(depth, "step")} of $name"

        fun nearRepositories(depth: Int, name: String): String =
            "Repositories within ${counted(depth, "step")} of $name"

        fun repositories(count: Int): String = counted(count, "repository")
    }
}

private fun moduleCount(node: DiagramNode): Int = if (node.kind == "group") node.modules else 1

private fun pairCount(diagram: Diagram): Int {
    val nodes = diagram.nodes.map { it.id }.toSet()
    return diagram.edges.count { it.from in nodes && it.to in nodes }
}
