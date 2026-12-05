package io.github.krosstack.kscope.service.map.explorer.key

import io.github.krosstack.kscope.diagram.relation.relationCount
import io.github.krosstack.kscope.retrieval.SignalKind
import io.github.krosstack.kscope.service.map.explorer.inside.InsideCodes
import io.github.krosstack.kscope.service.map.explorer.selection.tabTitles
import io.github.krosstack.kscope.service.map.explorer.task.describe as describeReason

internal class PictureKeyBuilder {
    fun build(): Map<String, List<ExplorerMark>> = tabTitles.keys.associateWith { id ->
        when (id) {
            "flow" -> flowArrows() + flowMarks() + flowOutside()
            "sequence" -> flowArrows() + flowOutside() + pictureKinds("file", "library")
            "inside" -> inside() + dependencyMarks() + insideKinds()
            "uses" -> dependencyMarks() + structuralMarks() + usesKinds() + outside()
            "hierarchy" -> hierarchy() + pictureKinds("library")
            "affects" -> certaintyMarks() + pictureKinds("file")
            else -> error("Missing key for explorer tab: $id")
        }
    } + ("tasks" to taskMarks())

    private fun taskMarks(): List<ExplorerMark> = SignalKind.entries.map(::describeReason).map {
        ExplorerMark(it.reason, it.reason, it.meaning)
    } + pictureKinds("file")

    private fun insideKinds(): List<ExplorerMark> = pictureKinds(
        "repository",
        "group",
        "module",
        "source-set",
        "directory",
        "file",
        "root-files",
        "libraries",
        "library-group",
        "library",
    )

    private fun usesKinds(): List<ExplorerMark> = pictureKinds(
        "repository",
        "module",
        "file",
        "root-files",
        "libraries",
        "library",
    )

    private fun inside(): List<ExplorerMark> = listOf(
        ExplorerMark(InsideCodes.PLAIN, "Arrow", "The box at the start depends on the box at the end."),
        ExplorerMark(InsideCodes.GREEN, "Green arrow", "Only test code needs this dependency."),
        ExplorerMark(InsideCodes.DASHED, "Dashed arrow", "The code uses it, and no build file declares it."),
        ExplorerMark(
            InsideCodes.HEAVY,
            "Heavy arrow",
            "${relationCount(InsideCodes.HEAVY_FROM, "use")} or more.",
        ),
        ExplorerMark(
            InsideCodes.SHORTCUT,
            "Shortcut",
            "The end is also reached through other boxes of the picture, " +
                "so the arrow is left out until you ask for it.",
        ),
        ExplorerMark("loose", "not connected", "Boxes that no arrow of this picture touches."),
        ExplorerMark("others", "also here", "What else lies here and is no box of the picture."),
    ) + cycle()

    private fun hierarchy(): List<ExplorerMark> = listOf(
        ExplorerMark(
            "outside",
            "Outside the project",
            "A type from a library; the index does not hold its declaration.",
        ),
        ExplorerMark("likely", "Likely", "The index found this link without an exact match."),
    ) + structuralMarks()

    private fun outside(): List<ExplorerMark> = listOf(
        ExplorerMark("outside", "Outside the project", "The target leaves the indexed project."),
    )

    private fun cycle(): List<ExplorerMark> = listOf(
        ExplorerMark("cycle", "Frame", "These boxes depend on each other in a circle."),
    )
}
