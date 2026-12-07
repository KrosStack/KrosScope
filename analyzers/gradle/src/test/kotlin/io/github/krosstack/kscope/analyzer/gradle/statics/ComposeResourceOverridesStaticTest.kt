package io.github.krosstack.kscope.analyzer.gradle.statics

import io.github.krosstack.kscope.model.TextRange
import io.github.krosstack.kscope.spi.worker.ScriptArgument
import io.github.krosstack.kscope.spi.worker.ScriptCall
import io.github.krosstack.kscope.spi.worker.ScriptExpression
import io.github.krosstack.kscope.spi.worker.ScriptLiteralKind
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ComposeResourceOverridesStaticTest {
    private val tree = StaticWorkspace("minimal")

    @AfterTest
    fun cleanUp() {
        tree.close()
    }

    private fun attributesOf(script: String): Map<String, String> {
        tree.write("settings.gradle", "rootProject.name = 'cmp'\ninclude ':app'\n")
        tree.write("app/build.gradle", "plugins {\n    id 'org.jetbrains.compose'\n}\n$script")
        return tree.provided().module(":app").attributes.filterKeys { it.startsWith("compose.resources.") }
    }

    @Test
    fun `a later package, visibility and group override the earlier ones`() {
        val script = "group = 'old.group'\ncompose.resources {\n    packageOfResClass = 'old.resources'\n" +
            "    publicResClass = true\n}\n" +
            "group = 'new.group'\ncompose.resources {\n    packageOfResClass = 'new.resources'\n" +
            "    publicResClass = false\n}\n"

        assertEquals(
            mapOf(
                "compose.resources.group" to "new.group",
                "compose.resources.packageOfResClass" to "new.resources",
            ),
            attributesOf(script),
        )
    }

    @Test
    fun `a group written as a number is the group as Gradle prints it`() {
        assertEquals(mapOf("compose.resources.group" to "123"), attributesOf("group = 123\n"))
    }

    @Test
    fun `a group written with another number spelling is not read as its spelling`() {
        tree.write("settings.gradle", "rootProject.name = 'cmp'\ninclude ':app'\n")
        val long = ScriptArgument(null, null, "42L", ScriptExpression.Literal("42L", ScriptLiteralKind.NUMBER))
        tree.writeKotlinScript(
            "app/build.gradle.kts",
            block("plugins", literalCall("id", "org.jetbrains.compose")),
            ScriptCall("=", "group", listOf(long), emptyList(), emptyMap(), TextRange(1, 1, 1, 1)),
        )

        val module = tree.provided().module(":app")

        assertEquals(null, module.attributes["compose.resources.group"])
        assertTrue(module.unresolvedSettings.isNotEmpty())
    }

    @Test
    fun `source order decides between nested and dotted resource blocks`() {
        val script = "compose {\n    resources {\n        packageOfResClass = 'old.resources'\n" +
            "        publicResClass = true\n    }\n}\n" +
            "compose.resources {\n    packageOfResClass = 'new.resources'\n    publicResClass = false\n}\n"

        assertEquals(
            mapOf("compose.resources.group" to "cmp", "compose.resources.packageOfResClass" to "new.resources"),
            attributesOf(script),
        )
    }
}
