package io.github.krosstack.kscope.analyzer.gradle.statics.android

import io.github.krosstack.kscope.analyzer.gradle.statics.StaticWorkspace
import io.github.krosstack.kscope.analyzer.gradle.statics.block
import io.github.krosstack.kscope.analyzer.gradle.statics.literalCall
import io.github.krosstack.kscope.analyzer.gradle.statics.module
import io.github.krosstack.kscope.analyzer.gradle.statics.writeKotlinScript
import io.github.krosstack.kscope.model.TextRange
import io.github.krosstack.kscope.spi.worker.ScriptCall
import kotlin.test.Test
import kotlin.test.assertEquals

class AndroidBlockOrderProbeTest {
    private fun configured(line: Int, namespace: String, sdk: String): ScriptCall = block(
        "configure",
        block("defaultConfig", assignments = mapOf("minSdk" to "24")),
        assignments = mapOf("namespace" to "\"$namespace\"", "compileSdk" to sdk),
    ).copy(
        receiver = "extensions",
        range = TextRange(line, 1, line, 80),
        typeArguments = listOf("LibraryExtension"),
    )

    private fun android(line: Int, namespace: String, sdk: String): ScriptCall =
        block("android", assignments = mapOf("namespace" to "\"$namespace\"", "compileSdk" to sdk)).copy(
            range = TextRange(line, 1, line, 80),
        )

    private fun configurationOf(vararg calls: ScriptCall): Pair<String?, String?> =
        StaticWorkspace("minimal").use { tree ->
            tree.write("settings.gradle", "include ':lib'\n")
            tree.writeKotlinScript(
                "lib/build.gradle.kts",
                block("plugins", literalCall("id", "com.android.library")),
                *calls,
            )
            val library = tree.provided().module(":lib")
            library.androidNamespace to library.attributes["android.compileSdk"]
        }

    @Test
    fun `a later android block overrides an earlier configured extension`() {
        assertEquals("new.pkg" to "36", configurationOf(configured(2, "old.pkg", "35"), android(3, "new.pkg", "36")))
    }

    @Test
    fun `a later configured extension overrides an earlier android block`() {
        assertEquals("new.pkg" to "36", configurationOf(android(2, "old.pkg", "35"), configured(3, "new.pkg", "36")))
    }

    @Test
    fun `a later android block overrides an earlier kotlin android block`() {
        val nested = block("kotlin", android(2, "old.pkg", "35"))

        assertEquals("new.pkg" to "36", configurationOf(nested, android(3, "new.pkg", "36")))
    }

    @Test
    fun `a configured extension containing only assignments still overrides earlier values`() {
        val later = configured(3, "new.pkg", "36").copy(body = emptyList())

        assertEquals("new.pkg" to "36", configurationOf(android(2, "old.pkg", "35"), later))
    }

    @Test
    fun `an android override executes after defaults whose source line is later`() {
        assertEquals(
            "new.pkg" to "36",
            configurationOf(configured(80, "old.pkg", "35"), android(10, "new.pkg", "36")),
        )
    }

    @Test
    fun `a configured override executes after defaults whose source line is later`() {
        assertEquals(
            "new.pkg" to "36",
            configurationOf(android(80, "old.pkg", "35"), configured(10, "new.pkg", "36")),
        )
    }
}
