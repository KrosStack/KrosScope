package io.github.krosstack.kscope.analyzer.gradle.statics.android

import io.github.krosstack.kscope.analyzer.gradle.statics.StaticWorkspace
import io.github.krosstack.kscope.analyzer.gradle.statics.sourceSets
import io.github.krosstack.kscope.analyzer.gradle.statics.variantsOf
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals

class AndroidUnitTestVariantsStaticTest {
    private val tree = StaticWorkspace("minimal")
    private val provided = run {
        tree.write("settings.gradle", "include ':lib'\n")
        val script = "plugins {\n    id 'com.android.library'\n}\nandroid {\n    namespace = 'a.b'\n}\n"
        tree.write("lib/build.gradle", script)
        listOf("test", "testRelease", "androidTest").forEach { tree.directory("lib/src/$it/kotlin") }
        tree.provided()
    }

    @AfterTest
    fun cleanUp() {
        tree.close()
    }

    @Test
    fun `unit tests are built for the release variant as well as the debug one`() {
        assertEquals(listOf("debug", "release"), provided.variantsOf(":lib", "test"))
        assertEquals(listOf("release"), provided.variantsOf(":lib", "testRelease"))
    }

    @Test
    fun `instrumented tests belong to the debug variant only`() {
        assertEquals(listOf("debug"), provided.variantsOf(":lib", "androidTest"))
        assertEquals(setOf("androidTest", "main", "test", "testRelease"), provided.sourceSets(":lib").keys.toSet())
    }
}
