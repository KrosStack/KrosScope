package io.github.krosstack.kscope.service.map.explorer.hierarchy

import io.github.krosstack.kscope.diagram.relation.relationCount
import io.github.krosstack.kscope.service.map.explorer.ExplorerIndex
import io.github.krosstack.kscope.service.map.explorer.declaration.ExplorerDeclaration
import io.github.krosstack.kscope.service.map.explorer.link.RowLimit
import io.github.krosstack.kscope.service.map.explorer.link.countNumber
import io.github.krosstack.kscope.service.map.explorer.link.moreRows
import io.github.krosstack.kscope.service.map.explorer.link.shownRows

internal const val FIRST_HIERARCHY_BOXES = 9

internal class HierarchyBuilder(private val index: ExplorerIndex, private val selection: ExplorerDeclaration) {
    fun build(limit: RowLimit): ExplorerHierarchy {
        val types = HierarchyTypes(index)
        val supers = types.supers(selection.symbol.id.value)
        val subs = types.subs(selection.symbol.id.value)
        val overrides = HierarchyOverrides(index, selection.symbol.id.value)
        val overridden = overrides.overridesOf()
        val overriding = overrides.overriding()
        return ExplorerHierarchy(
            above = level(supers, up(supers), limit),
            here = HierarchyBoxes(index).declaration(selection),
            below = level(subs, down(subs), limit),
            overrides = overridden,
            overriding = overriding,
            overridesTitle = overridden.takeIf { it.isNotEmpty() }?.let {
                "${relationCount(it.size, "member")} overridden"
            },
            overridingTitle = overriding.takeIf { it.isNotEmpty() }?.let {
                relationCount(it.size, "overriding member")
            },
        )
    }

    private fun up(boxes: List<HierarchyBox>): String? = commonWord(boxes)?.let {
        if (boxes.size == 1) it else "$it ${countNumber(boxes.size)}"
    }

    private fun down(boxes: List<HierarchyBox>): String? = commonWord(boxes)?.let { word ->
        val plural = when (word) {
            "extends" -> "extend"
            "implements" -> "implement"
            else -> word
        }
        "${countNumber(boxes.size)} ${if (boxes.size == 1) word else plural} it"
    }

    private fun commonWord(boxes: List<HierarchyBox>): String? = boxes.map { it.word }.distinct().singleOrNull()

    private fun level(boxes: List<HierarchyBox>, word: String?, limit: RowLimit): HierarchyLevel {
        val shown = boxes.shownRows(limit, FIRST_HIERARCHY_BOXES)
        return HierarchyLevel(levelBoxes(shown, word), word, moreRows(boxes.size - shown.size))
    }

    private fun levelBoxes(boxes: List<HierarchyBox>, word: String?): List<HierarchyBox> = if (word == null) {
        boxes
    } else {
        boxes.map { it.copy(word = null) }
    }
}
