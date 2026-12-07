package io.github.krosstack.kscope.analyzer.kotlin.worker.outline.selection

import io.github.krosstack.kscope.analyzer.kotlin.worker.outline.MainResolutionCases
import io.github.krosstack.kscope.analyzer.kotlin.worker.outline.OutlineFixture
import kotlin.test.Test
import kotlin.test.assertEquals

class MainHelperSelectionTest {
    @Test
    fun `an override and its base remain ambiguous`() {
        assertAmbiguous(0)
    }

    @Test
    fun `an alias competes with declarations of its written name`() {
        assertAmbiguous(1)
    }

    @Test
    fun `functions in equally named bases remain ambiguous`() {
        assertAmbiguous(2)
    }

    private fun assertAmbiguous(case: Int) {
        val plugin = OutlineFixture().use {
            it.ofSourceTexts(
                MainResolutionCases.all[case].sources,
            ).getValue("ConventionPlugin.kt").pluginClasses.single()
        }
        val call = plugin.apply.single { it.name == "setup" }

        assertEquals(false, call.inlined)
        assertEquals(emptyList(), call.body)
        assertEquals(listOf("setup"), plugin.notInlined)
    }
}
