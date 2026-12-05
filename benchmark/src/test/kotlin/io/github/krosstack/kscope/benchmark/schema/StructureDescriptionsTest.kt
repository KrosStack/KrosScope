package io.github.krosstack.kscope.benchmark.schema

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlin.test.Test
import kotlin.test.assertTrue

class StructureDescriptionsTest {
    @Test
    fun `structural fields and picture text have schema descriptions`() {
        val document = Json.parseToJsonElement(ApiSchemas.documents().getValue("diagram")).jsonObject
        val definitions = document.getValue("\$defs").jsonObject
        val fields = mapOf(
            "Diagram" to listOf("title", "legend"),
            "DiagramEdge" to listOf("label", "isTest", "isShortcut", "isCycle", "words"),
            "DiagramNode" to listOf("label", "kind", "modules"),
        )
        fields.forEach { (type, names) ->
            val properties = definitions.getValue("io_github_krosstack_kscope_diagram_$type")
                .jsonObject.getValue("properties").jsonObject
            names.forEach { name ->
                val description = properties.getValue(name).jsonObject.getValue("description").jsonPrimitive.content
                assertTrue(description.isNotBlank(), "$type.$name")
            }
        }
    }
}
