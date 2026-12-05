package io.github.krosstack.kscope.analyzer.gradle.statics.convention

import io.github.krosstack.kscope.analyzer.gradle.statics.StaticWorkspace
import io.github.krosstack.kscope.analyzer.gradle.statics.block
import io.github.krosstack.kscope.analyzer.gradle.statics.literalCall
import io.github.krosstack.kscope.analyzer.gradle.statics.module
import io.github.krosstack.kscope.analyzer.gradle.statics.problems
import io.github.krosstack.kscope.analyzer.gradle.statics.writeKotlinScript
import io.github.krosstack.kscope.model.KscopeJson
import io.github.krosstack.kscope.model.TextRange
import io.github.krosstack.kscope.spi.worker.PluginClassOutline
import io.github.krosstack.kscope.spi.worker.ScriptCall
import io.github.krosstack.kscope.spi.worker.ScriptOutline
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ClassPluginEntryPointStaticTest {
    @Test
    fun `an unknown entry point reports uncertainty and contributes no guessed plugins`() {
        val provided = provision(listOf("apply"))
        val diagnostic = provided.problems("gradle.static.convention-plugin-partially-analysed")
            .single { "AndroidLibraryPlugin" in it.message }

        assertEquals(listOf("acme.android.library"), provided.module(":lib").plugins)
        assertTrue("the Plugin.apply entry point cannot be established" in diagnostic.message)
    }

    @Test
    fun `an unknown entry point retains additional unread helper diagnostics`() {
        val provided = provision(listOf("apply", "setup"))
        val diagnostic = provided.problems("gradle.static.convention-plugin-partially-analysed")
            .single { "AndroidLibraryPlugin" in it.message }

        assertEquals(listOf("acme.android.library"), provided.module(":lib").plugins)
        assertTrue("the Plugin.apply entry point cannot be established" in diagnostic.message)
        assertTrue("calls functions that are not read (setup)" in diagnostic.message)
    }

    @Test
    fun `an external qualified apply contributes its plugin without a partly analysed diagnostic`() {
        val target = literalCall("val", "target").copy(typeArguments = listOf("Project"))
        val application = literalCall("apply", "java").copy(receiver = "target.plugins")
        val provided = provision(emptyList(), listOf(target, application))

        assertEquals(listOf("acme.android.library", "java"), provided.module(":lib").plugins)
        assertEquals(
            emptyList(),
            provided.problems("gradle.static.convention-plugin-partially-analysed")
                .filter { "AndroidLibraryPlugin" in it.message },
        )
    }

    private fun provision(unread: List<String>, calls: List<ScriptCall> = emptyList()) =
        StaticWorkspace("class-conventions").use { tree ->
            val plugin = PluginClassOutline(
                "AndroidLibraryPlugin",
                calls,
                TextRange(1, 1, 8, 1),
                unread,
            )
            tree.write(
                "${ClassConventionTree.LOGIC}/AndroidLibraryPlugin.kt.outline.json",
                KscopeJson.encodeToString(ScriptOutline.serializer(), ScriptOutline(emptyList(), listOf(plugin))),
            )
            tree.writeKotlinScript("lib/build.gradle.kts", block("plugins", literalCall("id", "acme.android.library")))
            tree.provided()
        }
}
