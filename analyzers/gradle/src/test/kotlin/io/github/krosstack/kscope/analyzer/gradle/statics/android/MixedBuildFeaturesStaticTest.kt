package io.github.krosstack.kscope.analyzer.gradle.statics.android

import io.github.krosstack.kscope.analyzer.gradle.statics.StaticWorkspace
import io.github.krosstack.kscope.analyzer.gradle.statics.block
import io.github.krosstack.kscope.analyzer.gradle.statics.literalCall
import io.github.krosstack.kscope.analyzer.gradle.statics.module
import io.github.krosstack.kscope.analyzer.gradle.statics.writeKotlinScript
import kotlin.test.Test
import kotlin.test.assertEquals

class MixedBuildFeaturesStaticTest {
    @Test
    fun `mixed Groovy features use main precedence without assignment positions`() {
        StaticWorkspace("minimal").use { tree ->
            tree.write("settings.gradle", "include ':lib'\n")
            tree.write(
                "lib/build.gradle",
                "plugins { id 'com.android.library' }\n" +
                    "android { buildFeatures { compose = true }; buildFeatures { buildConfig = false }; " +
                    "buildFeatures.buildConfig = true }\n",
            )

            val attributes = tree.provided().module(":lib").attributes

            assertEquals("true", attributes["android.buildFeatures.buildConfig"])
            assertEquals("true", attributes["android.buildFeatures.compose"])
        }
    }

    @Test
    fun `mixed Kotlin features use main precedence without assignment positions`() {
        StaticWorkspace("minimal").use { tree ->
            tree.write("settings.gradle", "include ':lib'\n")
            tree.writeKotlinScript(
                "lib/build.gradle.kts",
                block("plugins", literalCall("id", "com.android.library")),
                block(
                    "android",
                    block("buildFeatures", assignments = mapOf("compose" to "true")),
                    block("buildFeatures", assignments = mapOf("buildConfig" to "false")),
                    assignments = mapOf("buildFeatures.buildConfig" to "true"),
                ),
            )

            val attributes = tree.provided().module(":lib").attributes

            assertEquals("true", attributes["android.buildFeatures.buildConfig"])
            assertEquals("true", attributes["android.buildFeatures.compose"])
        }
    }

    @Test
    fun `a first feature block keeps main precedence over a dotted assignment`() {
        StaticWorkspace("minimal").use { tree ->
            tree.write("settings.gradle", "include ':lib'\n")
            tree.write(
                "lib/build.gradle",
                "plugins { id 'com.android.library' }\n" +
                    "android { buildFeatures { buildConfig = false }; buildFeatures { buildConfig = true }; " +
                    "buildFeatures.buildConfig = true }\n",
            )

            val attributes = tree.provided().module(":lib").attributes

            assertEquals(null, attributes["android.buildFeatures.buildConfig"])
        }
    }
}
