package io.github.krosstack.kscope.analyzer.gradle.statics.android

import io.github.krosstack.kscope.analyzer.gradle.statics.StaticWorkspace
import io.github.krosstack.kscope.analyzer.gradle.statics.block
import io.github.krosstack.kscope.analyzer.gradle.statics.literalCall
import io.github.krosstack.kscope.analyzer.gradle.statics.module
import io.github.krosstack.kscope.analyzer.gradle.statics.problems
import io.github.krosstack.kscope.analyzer.gradle.statics.writeKotlinScript
import io.github.krosstack.kscope.spi.BuildModelResult
import kotlin.test.Test
import kotlin.test.assertEquals

class CatalogSdkProbeTest {
    private fun provided(expression: String): BuildModelResult.Provided = StaticWorkspace("minimal").use { tree ->
        tree.write("settings.gradle", "include ':lib'\n")
        tree.write("gradle/libs.versions.toml", "[versions]\nsdk = \"35\"\n")
        tree.writeKotlinScript(
            "lib/build.gradle.kts",
            block("plugins", literalCall("id", "com.android.library")),
            block("android", assignments = mapOf("compileSdk" to expression)),
        )
        tree.provided()
    }

    @Test
    fun `a catalog sdk converted with toInteger stays readable`() {
        val result = provided("libs.versions.sdk.get().toInteger()")

        assertEquals("35", result.module(":lib").attributes["android.compileSdk"])
        assertEquals(emptyList(), result.problems("gradle.static.value-not-analysed"))
    }

    @Test
    fun `a Groovy catalog sdk read with getOrNull stays readable`() {
        StaticWorkspace("minimal").use { tree ->
            tree.write("settings.gradle", "include ':lib'\n")
            tree.write("gradle/libs.versions.toml", "[versions]\nsdk = \"35\"\n")
            tree.write(
                "lib/build.gradle",
                "plugins { id 'com.android.library' }\n" +
                    "android { compileSdk = libs.versions.sdk.getOrNull().toInteger() }\n",
            )

            val provided = tree.provided()

            assertEquals("35", provided.module(":lib").attributes["android.compileSdk"])
            assertEquals(emptyList(), provided.problems("gradle.static.value-not-analysed"))
        }
    }

    @Test
    fun `a catalog sdk changed by a call without arguments is not read as its catalog value`() {
        val result = provided("libs.versions.sdk.get().toInt().dec()")

        assertEquals(null, result.module(":lib").attributes["android.compileSdk"])
        assertEquals(1, result.problems("gradle.static.value-not-analysed").size)
    }

    @Test
    fun `an unmodified catalog sdk converted to an integer is readable`() {
        StaticWorkspace("minimal").use { tree ->
            tree.write("settings.gradle", "include ':lib'\n")
            tree.write("gradle/libs.versions.toml", "[versions]\nsdk = \"35\"\n")
            tree.writeKotlinScript(
                "lib/build.gradle.kts",
                block("plugins", literalCall("id", "com.android.library")),
                block("android", assignments = mapOf("compileSdk" to "libs.versions.sdk.get().toInt()")),
            )

            val provided = tree.provided()

            assertEquals("35", provided.module(":lib").attributes["android.compileSdk"])
            assertEquals(emptyList(), provided.problems("gradle.static.value-not-analysed"))
        }
    }
}
