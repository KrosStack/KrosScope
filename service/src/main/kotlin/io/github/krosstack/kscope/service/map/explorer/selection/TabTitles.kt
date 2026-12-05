package io.github.krosstack.kscope.service.map.explorer.selection

internal val tabTitles = listOf(
    SelectionTab("flow", "Flow"),
    SelectionTab("sequence", "Sequence"),
    SelectionTab("inside", "Inside"),
    SelectionTab("uses", "Uses"),
    SelectionTab("hierarchy", "Hierarchy"),
    SelectionTab("affects", "What a change affects"),
).associateBy { it.id }
