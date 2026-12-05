package io.github.krosstack.kscope.analyzer.gradle.statics.dependency

import io.github.krosstack.kscope.analyzer.gradle.script.ParsedExpressions
import io.github.krosstack.kscope.analyzer.gradle.statics.StaticWorkspace
import io.github.krosstack.kscope.analyzer.gradle.statics.block
import io.github.krosstack.kscope.analyzer.gradle.statics.edgesOf
import io.github.krosstack.kscope.analyzer.gradle.statics.literalCall
import io.github.krosstack.kscope.analyzer.gradle.statics.problems
import io.github.krosstack.kscope.analyzer.gradle.statics.writeKotlinScript
import io.github.krosstack.kscope.model.Certainty
import io.github.krosstack.kscope.model.NodeRef
import io.github.krosstack.kscope.model.Resolution
import io.github.krosstack.kscope.spi.BuildModelResult
import io.github.krosstack.kscope.spi.worker.ScriptExpression
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

class TreeFilterSafetyTest {
    @Test
    fun `a local declaration hiding an exclude leaves the dependency unresolved`() {
        assertUnresolved("fileTree('libs') { def ignored = exclude('old.jar') }")
    }

    @Test
    fun `an unrepresented statement leaves the dependency unresolved`() {
        assertUnresolved("fileTree('libs') { assert exclude('old.jar') }")
    }

    @Test
    fun `a filter call with a computed name leaves the dependency unresolved`() {
        assertUnresolved("fileTree('libs') { \"\${'exclude'}\"('old.jar') }")
    }

    @Test
    fun `an explicit return ends what the filters of a tree can prove`() {
        assertUnresolved("fileTree('libs') { return include('*.jar'); exclude('old.jar') }")
    }

    @Test
    fun `decoded newlines cannot become additional include patterns`() {
        assertUnresolved("fileTree('libs') { include('nomatch\\n*.jar') }")
        assertUnresolved("fileTree(dir: 'libs', include: ['nomatch\\n*.jar'])")
    }

    @Test
    fun `control characters in either filter make a tree unreadable`() {
        val controls = listOf("\\n", "\\r", "\\t", "\\b", "\\f", "\\u0000", "\\u007f", "\\u0085")
        for (control in controls) {
            for (filter in listOf("include", "exclude")) {
                val expression = "fileTree('libs') { $filter('nomatch$control*.jar') }"
                assertEquals(emptyList(), FileNotations.parse(ParsedExpressions.groovy(expression).structure))
            }
        }
    }

    @Test
    fun `a truly empty configuration block remains exact`() {
        val expression = ParsedExpressions.groovy("fileTree('libs') { }")

        val file = FileNotations.parse(expression.structure)?.single()

        assertEquals("libs", file?.path)
        assertTrue(file?.tree == true)
        assertEquals(emptyList(), file.include)
        assertEquals(emptyList(), file.exclude)
    }

    @Test
    fun `a Kotlin local declaration hiding an exclude leaves the dependency unresolved`() {
        val provided = kotlinTree("fileTree(\"libs\") { val ignored = exclude(\"old.jar\") }")

        assertIs<Resolution.Unresolved>(provided.edgesOf(":app").single().resolution)
        assertEquals(1, provided.problems("gradle.static.dependency-not-analysed").size)
    }

    @Test
    fun `a truly empty Kotlin configuration block remains exact`() {
        val provided = kotlinTree("fileTree(\"libs\") { }")

        assertEquals(
            listOf(Resolution.Resolved(NodeRef.OfExternal("file:app/libs/"), Certainty.EXACT)),
            provided.edgesOf(":app").map { it.resolution },
        )
        assertEquals(emptyList(), provided.problems("gradle.static.dependency-not-analysed"))
    }

    private fun kotlinTree(expression: String): BuildModelResult.Provided = StaticWorkspace("minimal").use { tree ->
        val argument = ParsedExpressions.of(expression)
        assertIs<ScriptExpression.Call>(argument.structure)
        tree.write("settings.gradle", "include ':app'\n")
        tree.writeKotlinScript(
            "app/build.gradle.kts",
            block("plugins", literalCall("id", "java-library")),
            block(
                "dependencies",
                block("implementation").copy(arguments = listOf(argument)),
            ),
        )
        tree.write("app/libs/old.jar")
        tree.write("app/libs/normal.jar")
        tree.provided()
    }

    private fun assertUnresolved(expression: String) {
        StaticWorkspace("dependencies-groovy").use { tree ->
            tree.write("app/build.gradle", "dependencies { implementation($expression) }")
            tree.write("app/libs/old.jar")
            tree.write("app/libs/normal.jar")

            val provided = tree.provided()

            assertIs<Resolution.Unresolved>(provided.edgesOf(":app").single().resolution)
            assertEquals(1, provided.problems("gradle.static.dependency-not-analysed").size)
        }
    }
}
