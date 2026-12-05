package io.github.krosstack.kscope.analyzer.gradle.statics.dependency

import io.github.krosstack.kscope.analyzer.gradle.groovy.GroovyScriptOutliner
import io.github.krosstack.kscope.analyzer.gradle.script.ParsedExpressions
import io.github.krosstack.kscope.analyzer.gradle.statics.StaticWorkspace
import io.github.krosstack.kscope.analyzer.gradle.statics.module
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class GroovyTreeBlockTest {
    private fun treeOf(text: String) = FileNotations.parse(ParsedExpressions.groovy(text).structure)

    @Test
    fun `a Groovy file tree with a conditional exclude is not an exact tree`() {
        assertEquals(emptyList(), treeOf("fileTree('libs') { if (useAll) { exclude 'old.jar' } }"))
        assertEquals(emptyList(), treeOf("fileTree('libs') { include '*.jar'; for (n in names) { exclude n } }"))
    }

    @Test
    fun `a Groovy file tree block of only include and exclude statements is still an exact tree`() {
        val tree = treeOf("fileTree('libs') { include '*.jar'; exclude 'old/**' }")?.single()

        assertEquals(listOf("*.jar") to listOf("old/**"), tree?.let { it.include to it.exclude })
    }

    @Test
    fun `the outline announces a conditional by an empty call before its calls`() {
        val calls = GroovyScriptOutliner().outlineOf("if (a) { foo 'x' } else { bar 'y' }")?.calls.orEmpty()

        assertEquals(listOf("if", "foo", "bar"), calls.map { it.name })
        assertTrue(calls.first().let { it.arguments.isEmpty() && it.body.isEmpty() && it.receiver == null })
    }

    @Test
    fun `a plugin applied inside a Groovy conditional at script level is still read`() {
        StaticWorkspace("minimal").use { tree ->
            tree.write("settings.gradle", "include ':app'\n")
            tree.write("app/build.gradle", "if (true) {\n    apply plugin: 'java-library'\n}\n")

            assertTrue("java-library" in tree.provided().module(":app").plugins)
        }
    }
}
