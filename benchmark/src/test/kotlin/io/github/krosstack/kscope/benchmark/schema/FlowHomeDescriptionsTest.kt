package io.github.krosstack.kscope.benchmark.schema

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse

internal class FlowHomeDescriptionsTest {
    @Test
    fun `home identity and kind are described and optional in the generated flow schema`() {
        val document = Json.parseToJsonElement(ApiSchemas.documents().getValue("flow")).jsonObject
        val box = document.getValue("\$defs").jsonObject
            .getValue("io_github_krosstack_kscope_diagram_flow_FlowBox").jsonObject
        val fields = box.getValue("properties").jsonObject
        val required = box.getValue("required").jsonArray.map { it.jsonPrimitive.content }
        for (name in listOf("homeKey", "homeKind")) {
            assertFalse(fields.getValue(name).jsonObject.getValue("description").jsonPrimitive.content.isBlank())
            assertFalse(name in required)
        }
        val kind = fields.getValue("homeKind").jsonObject.getValue("anyOf").jsonArray.first().jsonObject
        val names = kind.getValue("enum").jsonArray.map { it.jsonPrimitive.content }
        assertEquals(listOf("TYPE", "FILE", "GENERATOR"), names)
    }
}
