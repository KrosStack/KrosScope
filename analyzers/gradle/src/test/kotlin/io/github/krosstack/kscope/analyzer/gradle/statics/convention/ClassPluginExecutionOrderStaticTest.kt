package io.github.krosstack.kscope.analyzer.gradle.statics.convention

import io.github.krosstack.kscope.analyzer.gradle.statics.StaticWorkspace
import io.github.krosstack.kscope.analyzer.gradle.statics.block
import io.github.krosstack.kscope.analyzer.gradle.statics.literalCall
import io.github.krosstack.kscope.analyzer.gradle.statics.module
import io.github.krosstack.kscope.analyzer.gradle.statics.writeKotlinScript
import io.github.krosstack.kscope.model.KscopeJson
import io.github.krosstack.kscope.model.TextRange
import io.github.krosstack.kscope.spi.worker.PluginClassOutline
import io.github.krosstack.kscope.spi.worker.ScriptArgument
import io.github.krosstack.kscope.spi.worker.ScriptCall
import io.github.krosstack.kscope.spi.worker.ScriptOutline
import kotlin.test.Test
import kotlin.test.assertEquals

class ClassPluginExecutionOrderStaticTest {
    private fun configuration(line: Int, assignments: Map<String, String>, vararg features: ScriptCall): ScriptCall =
        block("configure", *features, assignments = assignments).copy(
            receiver = "extensions",
            range = TextRange(line, 1, line, 80),
            typeArguments = listOf("LibraryExtension"),
        )

    @Test
    fun `plugin defaults execute before an override at an earlier source line`() {
        StaticWorkspace("class-conventions").use { tree ->
            val application = block("apply").copy(
                arguments = listOf(ScriptArgument("plugin", "com.android.library", "\"com.android.library\"")),
            )
            val defaults = configuration(
                80,
                mapOf("namespace" to "\"acme.defaults\"", "compileSdk" to "35"),
                block("buildFeatures", assignments = mapOf("compose" to "true", "viewBinding" to "false")),
            )
            val overrides = configuration(
                10,
                mapOf("compileSdk" to "36"),
                block("buildFeatures", assignments = mapOf("viewBinding" to "true")),
            )
            val plugin = PluginClassOutline(
                "AndroidLibraryPlugin",
                listOf(application, defaults, overrides),
                TextRange(1, 1, 90, 1),
            )
            tree.write(
                "${ClassConventionTree.LOGIC}/AndroidLibraryPlugin.kt.outline.json",
                KscopeJson.encodeToString(ScriptOutline.serializer(), ScriptOutline(emptyList(), listOf(plugin))),
            )
            tree.writeKotlinScript("lib/build.gradle.kts", block("plugins", literalCall("id", "acme.android.library")))

            val library = tree.provided().module(":lib")

            assertEquals("36", library.attributes["android.compileSdk"])
            assertEquals("acme.defaults", library.androidNamespace)
            assertEquals("true", library.attributes["android.buildFeatures.compose"])
            assertEquals("true", library.attributes["android.buildFeatures.viewBinding"])
        }
    }
}
