package io.github.krosstack.kscope.diagram.emit.flow

import io.github.krosstack.kscope.diagram.flow.Flow
import kotlinx.serialization.json.Json
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

internal class FlowJsonTest {
    @Test
    fun `JSON round trips and leaves out defaults`() {
        val flow = FlowFixture.function()
        val text = FlowJson.render(flow)
        assertEquals(flow, Json.decodeFromString<Flow>(text))
        assertFalse("\"state\"" in text)
        assertFalse("\"isRepeat\"" in text)
        assertTrue(text.indexOf("\"bands\"") < text.indexOf("\"boxes\""))
        assertTrue("\"order\"" in text)
        assertTrue("\"homeKey\": \"kscope gradle sample//:0 main ForYouViewModel#\"" in text)
        assertTrue("\"homeKind\": \"TYPE\"" in text)
    }

    @Test
    fun `state is encoded after counts and round trips with its arrows`() {
        val flow = FlowFixture.state()
        val text = FlowJson.render(flow)
        assertEquals(flow, Json.decodeFromString<Flow>(text))
        assertTrue(text.indexOf("\"counts\"") < text.indexOf("\"state\""))
        assertTrue("\"reads\"" in text)
    }
}
