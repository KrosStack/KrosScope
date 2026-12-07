package io.github.krosstack.kscope.analyzer.gradle.statics.android

import io.github.krosstack.kscope.analyzer.gradle.statics.StaticWorkspace
import io.github.krosstack.kscope.analyzer.gradle.statics.module
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class ComputedAndroidOverrideStaticTest {
    private val tree = StaticWorkspace("minimal")

    @AfterTest
    fun cleanUp() {
        tree.close()
    }

    private fun libraryWith(vararg androidBlocks: String) = tree.run {
        write("settings.gradle", "include ':lib'\n")
        write("lib/build.gradle", "plugins {\n    id 'com.android.library'\n}\n" + androidBlocks.joinToString("\n"))
        provided().module(":lib")
    }

    private val earlier =
        "android {\n    namespace = 'old.pkg'\n    compileSdk = 35\n    buildFeatures {\n        viewBinding = true\n    }\n}\n"

    @Test
    fun `a later computed namespace and compile sdk replace the earlier literal ones`() {
        val library = libraryWith(earlier, "android {\n    namespace = pkgName()\n    compileSdk = sdk()\n}\n")

        assertNull(library.androidNamespace)
        assertNull(library.attributes["android.compileSdk"])
    }

    @Test
    fun `a later computed build feature replaces the earlier literal one`() {
        val later = "android {\n    buildFeatures {\n        viewBinding = enabled()\n    }\n}\n"
        val library = libraryWith(earlier, later)

        assertNull(library.attributes["android.buildFeatures.viewBinding"])
    }

    @Test
    fun `a later literal namespace replaces the earlier one`() {
        val library = libraryWith(earlier, "android {\n    namespace = 'new.pkg'\n}\n")

        assertEquals("new.pkg", library.androidNamespace)
        assertEquals("35", library.attributes["android.compileSdk"])
    }
}
