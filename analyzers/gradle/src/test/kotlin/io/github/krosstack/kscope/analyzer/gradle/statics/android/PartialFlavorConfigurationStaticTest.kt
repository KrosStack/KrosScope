package io.github.krosstack.kscope.analyzer.gradle.statics.android

import io.github.krosstack.kscope.analyzer.gradle.statics.StaticWorkspace
import io.github.krosstack.kscope.analyzer.gradle.statics.block
import io.github.krosstack.kscope.analyzer.gradle.statics.literalCall
import io.github.krosstack.kscope.analyzer.gradle.statics.sourceSets
import io.github.krosstack.kscope.analyzer.gradle.statics.variantsOf
import io.github.krosstack.kscope.analyzer.gradle.statics.writeKotlinScript
import io.github.krosstack.kscope.model.TextRange
import io.github.krosstack.kscope.spi.BuildModelResult
import io.github.krosstack.kscope.spi.worker.ScriptArgument
import io.github.krosstack.kscope.spi.worker.ScriptCall
import kotlin.test.Test
import kotlin.test.assertEquals

class PartialFlavorConfigurationStaticTest {
    private fun provided(vararg later: ScriptCall): BuildModelResult.Provided = StaticWorkspace("minimal").use { tree ->
        tree.write("settings.gradle", "include ':app'\n")
        tree.directory("app/src/free")
        tree.directory("app/src/freePlay")
        val dimensions = block("flavorDimensions").copy(
            arguments = listOf("tier", "channel").map { ScriptArgument(null, it, "\"$it\"") },
        )
        tree.writeKotlinScript(
            "app/build.gradle.kts",
            block("plugins", literalCall("id", "com.android.application")),
            block(
                "android",
                dimensions,
                block(
                    "productFlavors",
                    flavor("create", "free", "\"tier\""),
                    flavor("create", "paid", "\"tier\""),
                    flavor("create", "play", "\"channel\""),
                ),
            ).copy(range = TextRange(2, 1, 2, 80)),
            block("android", block("productFlavors", *later)).copy(range = TextRange(3, 1, 3, 80)),
        )
        tree.provided()
    }

    private fun flavor(operation: String, name: String, dimension: String): ScriptCall =
        literalCall(operation, name).copy(assignments = mapOf("dimension" to dimension))

    private fun suffix(): ScriptCall =
        literalCall("named", "free").copy(assignments = mapOf("applicationIdSuffix" to "\".free\""))

    @Test
    fun `a later flavor configuration without a dimension keeps its variants and source sets`() {
        val result = provided(suffix())

        assertEquals(
            listOf("freePlayDebug", "freePlayRelease", "paidPlayDebug", "paidPlayRelease"),
            result.model.variants.map { it.name },
        )
        assertEquals(listOf("free", "freePlay", "main"), result.sourceSets(":app").keys.toList())
        assertEquals(listOf("freePlayDebug", "freePlayRelease"), result.variantsOf(":app", "free"))
        assertEquals(listOf("freePlayDebug", "freePlayRelease"), result.variantsOf(":app", "freePlay"))
    }

    @Test
    fun `an unrelated flavor setting preserves the last explicitly assigned dimension`() {
        val result = provided(flavor("named", "free", "\"channel\""), suffix())

        assertEquals(
            listOf("paidFreeDebug", "paidFreeRelease", "paidPlayDebug", "paidPlayRelease"),
            result.model.variants.map { it.name },
        )
        assertEquals(listOf("paidFreeDebug", "paidFreeRelease"), result.variantsOf(":app", "free"))
    }

    @Test
    fun `a computed dimension keeps the last literal dimension of its flavor`() {
        val result = provided(flavor("named", "free", "flavorDimension()"), suffix())

        assertEquals(
            listOf("freePlayDebug", "freePlayRelease", "paidPlayDebug", "paidPlayRelease"),
            result.model.variants.map { it.name },
        )
        assertEquals(listOf("free", "freePlay", "main"), result.sourceSets(":app").keys.toList())
    }
}
