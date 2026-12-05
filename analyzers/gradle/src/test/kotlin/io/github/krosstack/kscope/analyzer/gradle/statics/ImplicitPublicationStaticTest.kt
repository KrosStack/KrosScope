package io.github.krosstack.kscope.analyzer.gradle.statics

import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals

class ImplicitPublicationStaticTest {
    private val tree = StaticWorkspace("minimal")

    @AfterTest
    fun cleanUp() {
        tree.close()
    }

    private fun attributesOf(plugins: String): Map<String, String> {
        tree.write("settings.gradle", "rootProject.name = 'pub'\ninclude ':lib'\n")
        tree.write("lib/build.gradle", "plugins {\n$plugins}\ngroup = 'org.example'\nversion = '1.0.0'\n")
        return tree.provided().module(":lib").attributes.filterKeys { it.startsWith("maven.") }
    }

    @Test
    fun `a plugin that publishes without a declared publication gives an exact entry`() {
        val attributes = attributesOf("    id 'com.vanniktech.maven.publish'\n")

        assertEquals(mapOf("maven.publications" to "org.example:lib:1.0.0"), attributes)
    }

    @Test
    fun `the multiplatform plugin publishes its targets without a declared publication`() {
        val attributes = attributesOf("    id 'org.jetbrains.kotlin.multiplatform'\n    id 'maven-publish'\n")

        assertEquals(mapOf("maven.publications" to "org.example:lib:1.0.0"), attributes)
    }
}
