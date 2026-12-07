package io.github.krosstack.kscope.diagram

import io.github.krosstack.kscope.diagram.emit.DiagramJson
import io.github.krosstack.kscope.model.KscopeJson
import kotlinx.serialization.json.Json
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

internal class KindIsolationTest {
    private val encodingDefaults = Json(KscopeJson) { prettyPrint = true }

    private fun existing(kind: DiagramKind): Diagram =
        (DiagramBuilder(DiagramGraph()).build(DiagramRequest(kind)) as DiagramResult.Built).diagram

    private fun Diagram.encodedWithDefaults(): String =
        encodingDefaults.encodeToString(Diagram.serializer(), this) + "\n"

    @Test
    fun `module and component json is byte identical when defaults and nulls are encoded`() {
        for (kind in listOf(DiagramKind.MODULES, DiagramKind.COMPONENTS)) {
            val golden = requireNotNull(javaClass.getResource("/${kind.name.lowercase()}.json")).readText()
            assertEquals(golden, existing(kind).encodedWithDefaults())
            assertEquals(golden, DiagramJson.render(existing(kind)))
        }
    }

    @Test
    fun `projection counts belong to modules and components and disappear when zero`() {
        for (kind in listOf(DiagramKind.MODULES, DiagramKind.COMPONENTS)) {
            val diagram = existing(kind)
            val counted = diagram.copy(omitted = diagram.omitted.copy(withoutNode = 2, withinNode = 3))
            assertTrue(counted.encodedWithDefaults().contains("\"withoutNode\": 2"))
            assertTrue(counted.encodedWithDefaults().contains("\"withinNode\": 3"))
            val quiet = diagram.copy(omitted = diagram.omitted.copy(withoutNode = 0, withinNode = 0))
            assertFalse(quiet.encodedWithDefaults().contains("\"withoutNode\""))
            assertFalse(quiet.encodedWithDefaults().contains("\"withinNode\""))
        }
    }

    @Test
    fun `structure flags and selected modules survive json while their defaults stay absent`() {
        val diagram = (
            DiagramBuilder(DiagramGraph()).build(
                DiagramRequest(
                    DiagramKind.MODULES,
                    node = ":module0",
                    depth = 2,
                    withTests = true,
                    withShortcuts = true,
                ),
            ) as DiagramResult.Built
            ).diagram
        val text = diagram.encodedWithDefaults()
        assertTrue("\"selected\": true" in text)
        assertTrue("\"isCycle\": true" in text)
        assertTrue("\"isTest\": true" in text)
        assertTrue("\"isShortcut\": true" in text)
        assertFalse("\"words\"" in text)
        assertFalse("\"modules\"" in text)
    }
}
