package io.github.krosstack.kscope.benchmark.schema

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse

class OmissionDescriptionsTest {
    private val reasons = listOf(
        "withoutNode",
        "withinNode",
        "shortcuts",
        "testOnly",
        "unresolved",
        "insideGroups",
        "intoGroup",
        "outOfGroup",
        "linkLimit",
        "characterLimit",
    )

    @Test
    fun `every reason of the diagram omissions carries a description`() {
        val properties = omissionProperties()
        val described = properties.filter { "description" in it.value.jsonObject }.keys

        assertEquals(reasons.sorted(), described.sorted())
        reasons.forEach {
            val description = properties.getValue(it).jsonObject.getValue("description").jsonPrimitive.content
            assertFalse(description.isBlank(), it)
        }
    }

    @Test
    fun `endpoint descriptions distinguish indexed ownership from displayed scope`() {
        val properties = omissionProperties()

        assertEquals(
            "Links whose source cannot map to an indexed module or repository, or whose resolved target cannot " +
                "map to one; indexed nodes excluded by depth or drawing limits do not count. " +
                "Unresolved and not analysed targets map to reason nodes instead.",
            properties.getValue("withoutNode").jsonObject.getValue("description").jsonPrimitive.content,
        )
        assertEquals(
            "Links whose ends map to the same indexed module or repository: a node has no edge to itself.",
            properties.getValue("withinNode").jsonObject.getValue("description").jsonPrimitive.content,
        )
    }

    @Test
    fun `the counts of nodes and drawn states stay without a description`() {
        val properties = omissionProperties()

        assertFalse("description" in properties.getValue("nodes").jsonObject)
        assertFalse("description" in properties.getValue("linksByState").jsonObject)
    }

    @Test
    fun `only diagram and flow schemas carry descriptions`() {
        ApiSchemas.documents().filterKeys { it !in setOf("diagram", "flow") }.forEach { (name, document) ->
            assertFalse("\"description\"" in document, name)
        }
    }

    private fun omissionProperties(): JsonObject {
        val document = Json.parseToJsonElement(ApiSchemas.documents().getValue("diagram")).jsonObject
        val definitions = document.getValue("\$defs").jsonObject
        return definitions.getValue("io_github_krosstack_kscope_diagram_Omission").jsonObject
            .getValue("properties").jsonObject
    }
}
