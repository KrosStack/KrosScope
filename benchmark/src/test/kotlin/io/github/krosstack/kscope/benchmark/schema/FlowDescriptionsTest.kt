package io.github.krosstack.kscope.benchmark.schema

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlin.test.Test
import kotlin.test.assertTrue

class FlowDescriptionsTest {
    @Test
    fun `every field of every flow definition has a description`() {
        val document = Json.parseToJsonElement(ApiSchemas.documents().getValue("flow")).jsonObject
        val definitions = document.getValue("\$defs").jsonObject
        assertTrue(definitions.keys.any { it.endsWith("Flow") })
        definitions.forEach { (name, definition) ->
            val fields = definition.jsonObject["properties"]?.jsonObject.orEmpty()
            val own = fields.filterKeys { it !in setOf("schemaVersion", "indexLevel", "indexLocation") }
            own.forEach { (field, shape) ->
                val description = shape.jsonObject["description"]?.jsonPrimitive?.content
                assertTrue(!description.isNullOrBlank(), "$name.$field")
            }
        }
    }
}
