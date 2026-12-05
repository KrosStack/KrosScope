package io.github.krosstack.kscope.service.map.explorer.key

import io.github.krosstack.kscope.diagram.flow.role.Role
import io.github.krosstack.kscope.service.map.sampleMap
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ExplorerKeyTest {
    @Test
    fun `key defines the nine roles in drawing order with evidence`() {
        val key = sampleMap().explorerKey()

        assertEquals(Role.entries, key.roles.map { it.role })
        val names = listOf(
            "UI function",
            "View model",
            "Database access",
            "Interface",
            "Class",
            "Function",
            "Property",
            "Test",
            "Generated or native",
        )
        assertEquals(names, key.roles.map { it.name })
        assertTrue(key.roles.all { it.proof.isNotBlank() })
    }

    @Test
    fun `key defines dependency and uncertainty tags with their meanings`() {
        val tags = sampleMap().explorerKey().pictures.getValue("inside").filter {
            it.id in setOf("undeclared", "tests")
        } + sampleMap().explorerKey().pictures.getValue("affects").filter {
            it.id in setOf("probable", "heuristic")
        }

        assertEquals(listOf("undeclared", "tests", "probable", "heuristic"), tags.map { it.id })
        assertEquals(
            listOf(
                "The code uses it, and no build file declares the dependency.",
                "Only test code needs it.",
                "The index found this link without an exact match; it is likely.",
                "The index guessed this link from names.",
            ),
            tags.map { it.sentence },
        )
    }
}
