package io.github.krosstack.kscope.model

import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFalse

class UnresolvedSettingsTest {
    @Test
    fun `unresolved settings round trip separately from absent settings with sorted reasons`() {
        val module = Samples.module.copy(
            unresolvedSettings = linkedMapOf("z.setting" to "computed", "a.setting" to "unknown"),
        )
        val encoded = KscopeJson.encodeToString(Module.serializer(), module)

        assertContains(encoded, "\"unresolvedSettings\":{\"a.setting\":\"unknown\",\"z.setting\":\"computed\"}")
        assertEquals(module, KscopeJson.decodeFromString(Module.serializer(), encoded))
    }

    @Test
    fun `old modules keep their bytes and have no unresolved settings`() {
        val encoded = KscopeJson.encodeToString(Module.serializer(), Samples.module)
        val decoded = KscopeJson.decodeFromString(Module.serializer(), encoded)

        assertFalse("unresolvedSettings" in encoded)
        assertEquals(emptyMap(), decoded.unresolvedSettings)
    }
}
