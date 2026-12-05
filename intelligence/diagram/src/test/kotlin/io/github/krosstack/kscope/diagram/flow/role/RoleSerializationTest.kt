package io.github.krosstack.kscope.diagram.flow.role

import kotlinx.serialization.json.Json
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals

internal class RoleSerializationTest {
    @Test
    fun `roles serialize with their public wire names`() {
        val names = listOf(
            "ui-function", "view-model", "database", "interface", "class", "function", "property", "test", "generated",
        )
        assertEquals(names.map { "\"$it\"" }, Role.entries.map { Json.encodeToString(Role.serializer(), it) })
    }
}
