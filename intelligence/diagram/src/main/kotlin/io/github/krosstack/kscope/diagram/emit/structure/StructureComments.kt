package io.github.krosstack.kscope.diagram.emit.structure

import io.github.krosstack.kscope.diagram.Diagram
import io.github.krosstack.kscope.diagram.DiagramKind
import io.github.krosstack.kscope.diagram.DrawnState

public object StructureComments {
    public fun key(diagram: Diagram): List<String> = buildList {
        val modules = diagram.kind == DiagramKind.MODULES
        val reasonIds = diagram.reasons.map { it.id }.toSet()
        val pairs = diagram.edges.filter { it.to !in reasonIds }
        if (modules && pairs.any { it.isCycle }) add(StructureSentence.CYCLE.text())
        if (modules && pairs.any { it.isTest }) add(StructureSentence.TEST.text())
        if (!modules && pairs.any { it.weakest in likelyStates }) add(StructureSentence.LIKELY_KEY.text())
        if (diagram.nodes.any { it.selected }) add(StructureSentence.SELECTED.text(kind = diagram.kind))
        if (diagram.nodes.any { it.kind == "group" }) add(StructureSentence.GROUP.text())
        if (diagram.reasons.isNotEmpty()) add(StructureSentence.REASON.text())
    }

    public fun counts(diagram: Diagram): List<String> = buildList {
        val omitted = diagram.omitted
        fun addCount(sentence: StructureSentence, count: Int, limit: Int = 0) {
            if (count > 0) add(sentence.text(count, diagram.kind, limit))
        }
        addCount(StructureSentence.SHORTCUTS, omitted.shortcuts)
        addCount(StructureSentence.TEST_ONLY, omitted.testOnly)
        val unresolvedCut = omitted.linksByState.any { (state, count) -> state >= DrawnState.UNRESOLVED && count > 0 }
        addCount(
            if (unresolvedCut) StructureSentence.UNRESOLVED_LIMIT else StructureSentence.UNRESOLVED,
            omitted.unresolved,
        )
        if (diagram.kind == DiagramKind.MODULES) {
            val nodes = diagram.nodes.map { it.id }.toSet()
            addCount(
                StructureSentence.LIKELY,
                diagram.edges.count { it.from in nodes && it.to in nodes && it.weakest in likelyStates },
            )
        }
        addCount(StructureSentence.INSIDE_GROUPS, omitted.insideGroups)
        addCount(StructureSentence.INTO_GROUP, omitted.intoGroup)
        addCount(StructureSentence.OUT_OF_GROUP, omitted.outOfGroup)
        addAll(budgetCounts(diagram))
        addCount(StructureSentence.WITHOUT_NODE, omitted.withoutNode)
        addCount(StructureSentence.WITHIN_NODE, omitted.withinNode)
    }

    private fun budgetCounts(diagram: Diagram): List<String> = buildList {
        val omitted = diagram.omitted
        val pairsCut = omitted.linksByState.filterKeys { it < DrawnState.UNRESOLVED }.values.sum()
        if (pairsCut > 0) {
            omitted.linkLimit?.let { add(StructureSentence.LINK_LIMIT.text(pairsCut, diagram.kind, it)) }
            omitted.characterLimit?.let { add(StructureSentence.CHARACTER_LIMIT.text(pairsCut, diagram.kind, it)) }
        }
        if (omitted.nodes > 0 && (omitted.linkLimit != null || omitted.characterLimit != null)) {
            add(StructureSentence.NODES.text(omitted.nodes, diagram.kind, omitted.linksByState.values.sum()))
        }
    }

    private val likelyStates = setOf(DrawnState.PROBABLE, DrawnState.HEURISTIC)
}
