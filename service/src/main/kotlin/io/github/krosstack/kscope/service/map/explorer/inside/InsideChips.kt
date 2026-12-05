package io.github.krosstack.kscope.service.map.explorer.inside

import io.github.krosstack.kscope.diagram.relation.relationCount
import io.github.krosstack.kscope.service.map.explorer.link.ExplorerChip
import io.github.krosstack.kscope.service.map.explorer.link.countNumber

internal fun insideChips(all: Int, tests: Int, shortcuts: Int): List<ExplorerChip> = buildList {
    if (all > 0) add(ExplorerChip("all", "all ${countNumber(all)}"))
    if (tests > 0) add(ExplorerChip("tests", "+${relationCount(tests, "test")}"))
    if (shortcuts > 0) add(ExplorerChip("shortcuts", "+${relationCount(shortcuts, "shortcut")}"))
}
