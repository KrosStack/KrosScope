package io.github.krosstack.kscope.service.map.explorer.key

internal fun dependencyMarks(): List<ExplorerMark> = listOf(
    ExplorerMark("undeclared", "undeclared", "The code uses it, and no build file declares the dependency."),
    ExplorerMark("tests", "tests", "Only test code needs it."),
)

internal fun certaintyMarks(): List<ExplorerMark> = listOf(
    ExplorerMark("probable", "probable", "The index found this link without an exact match; it is likely."),
    ExplorerMark("heuristic", "heuristic", "The index guessed this link from names."),
)

internal fun structuralMarks(): List<ExplorerMark> = listOf(
    ExplorerMark("extends", "extends", "It extends the other type."),
    ExplorerMark("implements", "implements", "It implements the other type."),
    ExplorerMark("overrides", "overrides", "It overrides the other function."),
)
