package io.github.krosstack.kscope.analyzer.gradle.statics.android

import io.github.krosstack.kscope.analyzer.gradle.statics.StaticWorkspace
import io.github.krosstack.kscope.analyzer.gradle.statics.block
import io.github.krosstack.kscope.analyzer.gradle.statics.literalCall
import io.github.krosstack.kscope.analyzer.gradle.statics.writeKotlinScript
import io.github.krosstack.kscope.model.TextRange
import io.github.krosstack.kscope.spi.worker.ScriptArgument
import io.github.krosstack.kscope.spi.worker.ScriptCall
import kotlin.test.Test
import kotlin.test.assertEquals

class FlavorOverrideStaticTest {
    private fun configuration(name: String, line: Int, vararg flavors: ScriptCall): ScriptCall = block(
        name,
        block("flavorDimensions").copy(
            arguments = listOf("tier", "channel").map { ScriptArgument(null, it, "\"$it\"") },
        ),
        block("productFlavors", *flavors),
    ).copy(
        receiver = "extensions".takeIf { name == "configure" },
        range = TextRange(line, 1, line, 80),
        typeArguments = if (name == "configure") listOf("LibraryExtension") else emptyList(),
    )

    private fun flavor(operation: String, name: String, dimension: String): ScriptCall =
        literalCall(operation, name).copy(assignments = mapOf("dimension" to "\"$dimension\""))

    private fun variantsOf(first: String, last: String): List<String> = StaticWorkspace("minimal").use { tree ->
        tree.write("settings.gradle", "include ':app'\n")
        tree.writeKotlinScript(
            "app/build.gradle.kts",
            block("plugins", literalCall("id", "com.android.library")),
            configuration(first, 2, flavor("create", "free", "tier"), flavor("create", "play", "channel")),
            configuration(last, 3, flavor("named", "free", "channel"), flavor("create", "paid", "tier")),
        )
        tree.provided().model.variants.map { it.name }
    }

    @Test
    fun `a later android block decides the dimension of an existing flavor`() {
        assertEquals(
            listOf("paidFreeDebug", "paidFreeRelease", "paidPlayDebug", "paidPlayRelease"),
            variantsOf("configure", "android"),
        )
    }

    @Test
    fun `a later configured extension decides the dimension of an existing flavor`() {
        assertEquals(
            listOf("paidFreeDebug", "paidFreeRelease", "paidPlayDebug", "paidPlayRelease"),
            variantsOf("android", "configure"),
        )
    }

    @Test
    fun `a computed dimension override preserves the variants of the literal dimensions`() {
        StaticWorkspace("minimal").use { tree ->
            tree.write("settings.gradle", "include ':app'\n")
            tree.writeKotlinScript(
                "app/build.gradle.kts",
                block("plugins", literalCall("id", "com.android.library")),
                configuration("android", 2, flavor("create", "free", "tier"), flavor("create", "play", "channel")),
                configuration(
                    "android",
                    3,
                    literalCall("named", "free").copy(assignments = mapOf("dimension" to "dimensionFor()")),
                ),
            )

            assertEquals(listOf("freePlayDebug", "freePlayRelease"), tree.provided().model.variants.map { it.name })
        }
    }

    @Test
    fun `a declaration without a dimension preserves the known dimension`() {
        StaticWorkspace("minimal").use { tree ->
            tree.write("settings.gradle", "include ':app'\n")
            tree.writeKotlinScript(
                "app/build.gradle.kts",
                block("plugins", literalCall("id", "com.android.library")),
                configuration("android", 2, flavor("create", "free", "tier"), flavor("create", "play", "channel")),
                configuration("android", 3, literalCall("named", "free")),
            )

            assertEquals(listOf("freePlayDebug", "freePlayRelease"), tree.provided().model.variants.map { it.name })
        }
    }
}
