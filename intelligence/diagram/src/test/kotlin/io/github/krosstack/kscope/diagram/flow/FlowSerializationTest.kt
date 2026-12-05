package io.github.krosstack.kscope.diagram.flow

import io.github.krosstack.kscope.diagram.flow.walk.FlowWorld
import kotlinx.serialization.json.Json
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

private val encodingDefaults = Json { encodeDefaults = true }

internal class FlowSerializationTest {
    @Test
    fun `flow defaults remain absent even when the encoder asks for defaults`() {
        val world = FlowWorld()
        val root = world.function("alone")
        val flow = world.flow(root)
        val json = encodingDefaults
        val encoded = json.encodeToString(Flow.serializer(), flow)
        assertFalse(encoded.contains("\"outside\""))
        assertFalse(encoded.contains("\"moreCalls\""))
        assertFalse(encoded.contains("\"state\""))
        assertFalse(encoded.contains("\"isStarter\""))
        assertFalse(encoded.contains("\"repository\""))
        assertEquals(flow, json.decodeFromString(Flow.serializer(), encoded))
    }

    @Test
    fun `request and step kinds round trip with fixed defaults and wire names`() {
        val request = FlowRequest("start")
        assertEquals("{\"symbol\":\"start\"}", Json.encodeToString(FlowRequest.serializer(), request))
        val names = listOf(
            "calls",
            "passes",
            "native",
            "serves",
            "loads",
            "generates",
            "from",
            "implemented",
            "reads",
            "queries",
        )
        assertEquals(
            names.map { "\"$it\"" },
            FlowStepKind.entries.map {
                Json.encodeToString(FlowStepKind.serializer(), it)
            },
        )
        assertEquals(request, Json.decodeFromString(FlowRequest.serializer(), "{\"symbol\":\"start\"}"))
        assertEquals(FlowStepKind.QUERIES, Json.decodeFromString(FlowStepKind.serializer(), "\"queries\""))
    }

    @Test
    fun `a nontrivial flow result round trips through its sealed public result`() {
        val world = FlowWorld()
        val root = world.function("start")
        world.call(root, world.function("end"))
        val result: FlowResult = FlowResult.Built(world.flow(root))
        val encoded = Json.encodeToString(FlowResult.serializer(), result)
        assertTrue(encoded.contains("\"calls\""))
        assertEquals(result, Json.decodeFromString(FlowResult.serializer(), encoded))
    }

    @Test
    fun `a home identity and its kind are written by name and read back`() {
        val world = FlowWorld()
        val owner = world.qualifiedType("a", "Store")
        val root = world.function("read", owner)
        val flow = world.flow(root)
        val encoded = Json.encodeToString(Flow.serializer(), flow)
        assertTrue(encoded.contains("\"homeKey\":\"${owner.value}\""))
        assertTrue(encoded.contains("\"homeKind\":\"TYPE\""))
        assertEquals(flow, Json.decodeFromString(Flow.serializer(), encoded))
    }

    @Test
    fun `a box without a home writes neither home fact even when defaults are encoded`() {
        val world = FlowWorld()
        val root = world.function("root")
        world.world.symbols[root] = world.world.symbols.getValue(root).copy(declaration = null)
        val flow = world.flow(root)
        val encoded = encodingDefaults.encodeToString(Flow.serializer(), flow)
        assertFalse(encoded.contains("\"homeKey\""))
        assertFalse(encoded.contains("\"homeKind\""))
        assertEquals(flow, Json.decodeFromString(Flow.serializer(), encoded))
    }
}
