package io.github.krosstack.kscope.analyzer.gradle.statics.android

import io.github.krosstack.kscope.analyzer.gradle.statics.StaticWorkspace
import io.github.krosstack.kscope.analyzer.gradle.statics.module
import kotlin.test.Test
import kotlin.test.assertEquals

class RepeatedBuildFeaturesProbeTest {
    private fun featuresOf(later: String): Map<String, String> = StaticWorkspace("minimal").use { tree ->
        tree.write("settings.gradle", "include ':lib'\n")
        tree.write(
            "lib/build.gradle",
            "plugins { id 'com.android.library' }\n" +
                "android {\n    buildFeatures { buildConfig = true; viewBinding = true }\n    $later\n}\n",
        )
        tree.provided().module(":lib").attributes.filterKeys { it.startsWith("android.buildFeatures.") }
    }

    @Test
    fun `a later feature block disables build config in the same android block`() {
        assertEquals(
            mapOf("android.buildFeatures.viewBinding" to "true"),
            featuresOf("buildFeatures { buildConfig = false }"),
        )
    }

    @Test
    fun `a later computed feature clears the earlier literal in the same android block`() {
        assertEquals(
            mapOf("android.buildFeatures.viewBinding" to "true"),
            featuresOf("buildFeatures { buildConfig = enabled() }"),
        )
    }

    @Test
    fun `a later feature block retains features it does not assign`() {
        assertEquals(
            mapOf("android.buildFeatures.buildConfig" to "true", "android.buildFeatures.viewBinding" to "true"),
            featuresOf("buildFeatures { compose = false }"),
        )
    }
}
