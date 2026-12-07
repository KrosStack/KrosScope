package io.github.krosstack.kscope.service.map.explorer.key

import io.github.krosstack.kscope.diagram.emit.flow.FlowWords
import io.github.krosstack.kscope.diagram.flow.FlowStepKind
import io.github.krosstack.kscope.retrieval.SignalKind
import io.github.krosstack.kscope.service.map.MapJson
import io.github.krosstack.kscope.service.map.explorer.inside.InsideCodes
import io.github.krosstack.kscope.service.map.explorer.selection.tabTitles
import io.github.krosstack.kscope.service.map.explorer.task.describe
import io.github.krosstack.kscope.service.map.explorer.tree.explorerKinds
import io.github.krosstack.kscope.service.map.explorer.uses.usesStructuralKinds
import io.github.krosstack.kscope.service.map.sampleMap
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Pins each picture's vocabulary independently of shared key lists. */
class PictureKeyTest {
    private val pictures = sampleMap().explorerKey().pictures

    /** Flow boxes emit roles and five marks; arrows emit the step enum. */
    @Test
    fun `flow key has only its arrow kinds and box marks`() {
        val ids = ids("flow")

        assertEquals(
            listOf(
                "calls", "passes", "native", "serves", "loads", "generates", "from", "implemented", "reads", "queries",
                "selected", "starter", "passed-on", "state", "outside",
            ),
            ids,
        )
        assertEquals(FlowStepKind.entries.map { emittedCode(it) }, ids.take(10))
        assertArrowWords("flow")
    }

    /** Sequence messages emit step kinds and outside notes, with file or library icons. */
    @Test
    fun `sequence key has its own marks and icons`() {
        val ids = ids("sequence")

        assertEquals(
            listOf(
                "calls", "passes", "native", "serves", "loads", "generates", "from", "implemented", "reads", "queries",
                "outside", "file", "library",
            ),
            ids,
        )
        assertEquals(FlowStepKind.entries.map { emittedCode(it) }, ids.take(10))
        assertArrowWords("sequence")
    }

    /** Inside emits arrow styles, a shortcut, a cycle frame, side lists and child icons. */
    @Test
    fun `inside key lists its exact drawn sets`() {
        val ids = ids("inside")

        assertEquals(
            listOf(
                "plain", "green", "dashed", "heavy", "shortcut", "loose", "others", "cycle", "undeclared", "tests",
                "repository", "group", "module", "source-set", "directory", "file", "root-files", "libraries",
                "library-group", "library",
            ),
            ids,
        )
        assertEquals(InsideCodes.styles, ids.take(4))
        assertEquals(20, InsideCodes.HEAVY_FROM)
        assertEquals("20 uses or more.", pictures.getValue("inside").single { it.id == "heavy" }.sentence)
        assertEquals(InsideCodes.modes, ids.filter { it in InsideCodes.modes })
        assertEquals(explorerKinds.drop(1), ids.drop(10))
        assertEquals(InsideCodes.sets, listOf("plain", "test", "shortcut"))
    }

    /** Uses rows emit dependency and structural tags plus peer icons and outside groups. */
    @Test
    fun `uses key lists its exact peer vocabulary`() {
        val ids = ids("uses")

        assertEquals(
            listOf(
                "undeclared", "tests", "extends", "implements", "overrides",
                "repository", "module", "file", "root-files", "libraries", "library", "outside",
            ),
            ids,
        )
        assertEquals(usesStructuralKinds.map { it.name.lowercase() }, ids.slice(2..4))
    }

    /** Hierarchy boxes emit family words, override words, likelihood and outside library icons. */
    @Test
    fun `hierarchy key lists its exact family vocabulary`() {
        val ids = ids("hierarchy")

        assertEquals(listOf("outside", "likely", "extends", "implements", "overrides", "library"), ids)
        assertEquals(usesStructuralKinds.map { it.name.lowercase() }, ids.slice(2..4))
    }

    /** Affects emits certainty tags on headings and file rows. */
    @Test
    fun `affects key has certainty tags and the file icon`() {
        val ids = ids("affects")

        assertEquals(listOf("probable", "heuristic", "file"), ids)
        assertEquals(CertaintyTags.entries.map { it.tag }, ids.take(2))
    }

    /** Task rows emit mapped signal reasons and a file icon. */
    @Test
    fun `tasks key lists each reason in producer order`() {
        val ids = ids("tasks")

        assertEquals(
            listOf(
                "declaration matches", "file text matches", "linked to matches", "kind matches", "changed often",
                "exact mention", "tests matching code", "uses matching code", "matches the task", "similar meaning",
                "file",
            ),
            ids,
        )
        assertEquals(SignalKind.entries.map { describe(it).reason }, ids.dropLast(1))
        SignalKind.entries.forEach { kind ->
            val reason = describe(kind)
            val entry = pictures.getValue("tasks").single { it.id == reason.reason }
            assertEquals(reason.reason, entry.name)
            assertEquals(reason.meaning, entry.sentence)
        }
    }

    /** Every exposed picture has unique IDs and complete explanations. */
    @Test
    fun `key has every tab with complete unique entries`() {
        assertEquals(tabTitles.keys + "tasks", pictures.keys)
        pictures.values.forEach { entries ->
            assertEquals(entries.size, entries.map { it.id }.distinct().size)
            assertTrue(entries.all { it.name.isNotBlank() && it.sentence.endsWith('.') })
        }
    }

    private fun ids(picture: String): List<String> = pictures.getValue(picture).map { it.id }

    private fun assertArrowWords(picture: String) {
        val entries = pictures.getValue(picture).associateBy { it.id }
        FlowStepKind.entries.forEach { kind ->
            assertEquals(FlowWords.of(kind), entries.getValue(emittedCode(kind)).name)
        }
    }

    private inline fun <reified T> emittedCode(value: T): String =
        Json.parseToJsonElement(MapJson.encode(value)).jsonPrimitive.content
}
