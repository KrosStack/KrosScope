package io.github.krosstack.kscope.analyzer.gradle.script

import io.github.krosstack.kscope.model.TextRange
import io.github.krosstack.kscope.spi.worker.ScriptArgument
import io.github.krosstack.kscope.spi.worker.ScriptAssignment
import io.github.krosstack.kscope.spi.worker.ScriptCall
import io.github.krosstack.kscope.spi.worker.ScriptExpression
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class OutlineSettingsTest {
    private val range = TextRange(8, 3, 8, 20)

    private fun setter(value: String, at: TextRange = range) = ScriptCall(
        "compileSdk",
        null,
        listOf(ScriptArgument(null, value, value)),
        emptyList(),
        emptyMap(),
        at,
    )

    private fun block(value: String, calls: List<ScriptCall>) = ScriptCall(
        "android",
        null,
        emptyList(),
        calls,
        mapOf("compileSdk" to value),
        range,
        assignedValues = mapOf("compileSdk" to ScriptAssignment(ScriptArgument(null, value, value), range)),
    )

    @Test
    fun `different values at the latest position are unresolved`() {
        val value = block("35", listOf(setter("34"), setter("36"))).settingArgument("compileSdk")

        assertNull(value?.literal)
        assertEquals(ScriptExpression.Unknown, value?.structure)
    }

    @Test
    fun `equal values at the latest position resolve`() {
        assertEquals("35", block("35", listOf(setter("35"))).settingArgument("compileSdk")?.literal)
    }

    @Test
    fun `an earlier conflicting value does not affect agreement at the latest position`() {
        val earlier = setter("34", TextRange(7, 3, 7, 20))

        assertEquals("35", block("35", listOf(earlier, setter("35"))).settingArgument("compileSdk")?.literal)
    }

    @Test
    fun `a later column still wins`() {
        val later = setter("34", TextRange(8, 21, 8, 40))

        assertEquals("34", block("35", listOf(later)).settingArgument("compileSdk")?.literal)
    }
}
