package io.github.krosstack.kscope.service.map.explorer.key

import io.github.krosstack.kscope.service.map.MapJson
import io.github.krosstack.kscope.service.map.sampleMap
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals

/** Pins the words a reader receives in the key JSON. */
class PictureWordsJsonTest {
    private val pictures = Json.parseToJsonElement(MapJson.encode(sampleMap().explorerKey()))
        .jsonObject.getValue("pictures").jsonObject

    @Test
    fun `flow and sequence call arrows have their exact names and explanations`() {
        val expected = listOf(
            ExplorerMark("calls", "calls", "The start calls the end."),
            ExplorerMark(
                "passes",
                "passes on",
                "The start hands the end over as a callback; it runs later.",
            ),
            ExplorerMark(
                "implemented",
                "implemented by",
                "The call goes to an interface; the end is an implementation of it.",
            ),
            ExplorerMark("reads", "reads", "The start reads the value of the property at the end."),
            ExplorerMark("queries", "queries", "The start runs the database query at the end."),
        )

        listOf("flow", "sequence").forEach { assertMarks(it, expected) }
    }

    @Test
    fun `flow and sequence native and generated arrows have their exact words`() {
        val expected = listOf(
            ExplorerMark(
                "native",
                "implemented natively by",
                "The start is declared in Kotlin or Java; the native function at the end implements it.",
            ),
            ExplorerMark("serves", "served by", "The start sends a request; the route at the end answers it."),
            ExplorerMark("loads", "loads", "The start loads the native library at the end."),
            ExplorerMark("generates", "generates", "The code at the end is generated from the start."),
            ExplorerMark(
                "from",
                "generated from",
                "The start is generated code; the end is what it was generated from.",
            ),
        )

        listOf("flow", "sequence").forEach { assertMarks(it, expected) }
    }

    @Test
    fun `flow marks name the selection starters callbacks returning state and outside calls`() {
        val expected = listOf(
            ExplorerMark("selected", "Selection", "The declaration you selected."),
            ExplorerMark("starter", "Starter", "It calls the selection: a place where the flow starts."),
            ExplorerMark("passed-on", "Passed on", "It is handed over as a callback and runs later."),
            ExplorerMark("state", "State", "State that the flow changes and that is read back where the flow started."),
            ExplorerMark(
                "outside",
                "Leaves the project",
                "Calls to libraries or the platform; the index does not follow them.",
            ),
        )

        assertMarks("flow", expected)
        assertMarks("sequence", expected.takeLast(1))
    }

    @Test
    fun `inside arrow styles describe the dependency test provenance declaration and count`() {
        assertMarks(
            "inside",
            listOf(
                ExplorerMark("plain", "Arrow", "The box at the start depends on the box at the end."),
                ExplorerMark("green", "Green arrow", "Only test code needs this dependency."),
                ExplorerMark("dashed", "Dashed arrow", "The code uses it, and no build file declares it."),
                ExplorerMark("heavy", "Heavy arrow", "20 uses or more."),
            ),
        )
    }

    @Test
    fun `inside shortcut frame and side list titles explain their visible contents`() {
        assertMarks(
            "inside",
            listOf(
                ExplorerMark(
                    "shortcut",
                    "Shortcut",
                    "The end is also reached through other boxes of the picture, " +
                        "so the arrow is left out until you ask for it.",
                ),
                ExplorerMark("cycle", "Frame", "These boxes depend on each other in a circle."),
                ExplorerMark("loose", "not connected", "Boxes that no arrow of this picture touches."),
                ExplorerMark("others", "also here", "What else lies here and is no box of the picture."),
            ),
        )
    }

    @Test
    fun `dependency and certainty tags have exact readable explanations`() {
        val dependencies = listOf(
            ExplorerMark("undeclared", "undeclared", "The code uses it, and no build file declares the dependency."),
            ExplorerMark("tests", "tests", "Only test code needs it."),
        )
        listOf("inside", "uses").forEach { assertMarks(it, dependencies) }
        assertMarks(
            "affects",
            listOf(
                ExplorerMark("probable", "probable", "The index found this link without an exact match; it is likely."),
                ExplorerMark("heuristic", "heuristic", "The index guessed this link from names."),
            ),
        )
    }

    @Test
    fun `hierarchy marks and structural tags explain outside likely and inheritance`() {
        val structural = listOf(
            ExplorerMark("extends", "extends", "It extends the other type."),
            ExplorerMark("implements", "implements", "It implements the other type."),
            ExplorerMark("overrides", "overrides", "It overrides the other function."),
        )
        listOf("uses", "hierarchy").forEach { assertMarks(it, structural) }
        assertMarks(
            "hierarchy",
            listOf(
                ExplorerMark(
                    "outside",
                    "Outside the project",
                    "A type from a library; the index does not hold its declaration.",
                ),
                ExplorerMark("likely", "Likely", "The index found this link without an exact match."),
            ),
        )
    }

    @Test
    fun `inside child kinds retain their names and exact sentences`() {
        assertMarks(
            "inside",
            listOf(
                ExplorerMark("repository", "Repository", "A repository groups its modules and files."),
                ExplorerMark("group", "Folder", "A folder groups modules that share a path."),
                ExplorerMark("module", "Module", "A module of the build: a Gradle project or the like."),
                ExplorerMark("source-set", "Source set", "A source set groups sources compiled together."),
                ExplorerMark("directory", "Directory", "A directory groups files at their recorded paths."),
                ExplorerMark("file", "File", "A file of the project."),
                ExplorerMark("root-files", "Root files", "Root files have no owning module."),
                ExplorerMark("libraries", "Libraries", "Libraries are dependencies outside the project."),
                ExplorerMark("library-group", "Library group", "A library group collects related coordinates."),
                ExplorerMark("library", "Library", "A library is a dependency outside the project."),
            ),
        )
    }

    private fun assertMarks(picture: String, expected: List<ExplorerMark>) {
        val entries = pictures.getValue(picture).jsonArray.associateBy {
            it.jsonObject.getValue("id").jsonPrimitive.content
        }
        expected.forEach { mark ->
            val entry = entries.getValue(mark.id).jsonObject
            assertEquals(setOf("id", "name", "sentence"), entry.keys)
            assertEquals(mark.id, entry.getValue("id").jsonPrimitive.content)
            assertEquals(mark.name, entry.getValue("name").jsonPrimitive.content)
            assertEquals(mark.sentence, entry.getValue("sentence").jsonPrimitive.content)
        }
    }
}
