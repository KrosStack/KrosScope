package io.github.krosstack.kscope.analyzer.kotlin.worker.outline.control

import io.github.krosstack.kscope.analyzer.kotlin.worker.outline.OutlineFixture
import io.github.krosstack.kscope.spi.worker.ScriptExpression
import io.github.krosstack.kscope.spi.worker.ScriptLiteralKind
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

class ExpressionOutlineTest {
    private val fixture = OutlineFixture()

    @AfterTest
    fun closeFixture() {
        fixture.close()
    }

    @Test
    fun `a catalog computation is unknown while its commented provider chain is structured`() {
        val outline = fixture.ofText(
            "build.gradle.kts",
            """
            android {
                compileSdk = libs.versions.sdk.get(/* outer /* inner */ done */).toInt() + 1
                minSdk(libs.versions.sdk.asProvider().get(/* unwrap */).orNull)
            }
            """.trimIndent(),
        ).calls.single()

        assertIs<ScriptExpression.Unknown>(outline.assignedValues.getValue("compileSdk").value.structure)
        assertTrue(outline.body.single().arguments.single().structure is ScriptExpression.Access)
    }

    @Test
    fun `a computed map entry retains no literal directory`() {
        val argument = fixture.ofText(
            "build.gradle.kts",
            """
            implementation(fileTree(mapOf("dir" to "libs/" + flavor, "include" to listOf("*.jar"))))
            """.trimIndent(),
        ).calls.single().arguments.single()
        val tree = assertIs<ScriptExpression.Call>(argument.structure).call
        val map = assertIs<ScriptExpression.Call>(tree.arguments.single().structure).call
        val directory = assertIs<ScriptExpression.Entry>(map.arguments.first().structure)

        assertEquals(ScriptExpression.Unknown, directory.value)
    }

    @Test
    fun `expression lambdas preserve conditional and loop markers`() {
        val controls = listOf(
            "if (useAll) { exclude(\"old.jar\") }" to "if",
            "when (mode) { else -> exclude(\"old.jar\") }" to "when",
            "for (name in names) { exclude(\"old.jar\") }" to "for",
            "while (useAll) { exclude(\"old.jar\") }" to "while",
            "do { exclude(\"old.jar\") } while (useAll)" to "do",
            "try { exclude(\"old.jar\") } finally { include(\"*.jar\") }" to "try",
            "guard@ if (useAll) { exclude(\"old.jar\") }" to "if",
        )
        val markers = controls.map { (statement, _) ->
            val argument = fixture.ofText(
                "build.gradle.kts",
                "implementation(fileTree(\"libs\") { $statement })",
            ).calls.single().arguments.single()
            assertIs<ScriptExpression.Call>(argument.structure).call.body.single()
        }

        assertTrue(markers.all { it.receiver == null && it.arguments.isEmpty() && it.body.isEmpty() && !it.hasLambda })
        assertEquals(controls.map { it.second }, markers.map { it.name })
    }

    @Test
    fun `an assignment the outline cannot represent leaves an unknown marker in an expression lambda`() {
        val statements = listOf(
            "captured[\"tree\"] = exclude(\"old.jar\")",
            "captured[\"tree\"] += exclude(\"old.jar\")",
        )
        val bodies = statements.map { statement ->
            val argument = fixture.ofText(
                "build.gradle.kts",
                "implementation(fileTree(\"libs\") { $statement })",
            ).calls.single().arguments.single()
            assertIs<ScriptExpression.Call>(argument.structure).call.body
        }

        assertEquals(listOf(listOf("unknown"), listOf("unknown")), bodies.map { body -> body.map { it.name } })
    }

    @Test
    fun `script statement lambdas announce flattened conditionals`() {
        val dependencies = fixture.ofText(
            "build.gradle.kts",
            "dependencies { if (enabled) { implementation(\"org.example:lib:1\") } }",
        ).calls.single()

        assertEquals(listOf("if", "implementation"), dependencies.body.map { it.name })
    }

    @Test
    fun `a complete literal is decoded with its kind by the Kotlin parser`() {
        val block = fixture.ofText(
            "build.gradle.kts",
            """
            resources { publicResClass = true; packageOfResClass = "acme.resources" }
            """.trimIndent(),
        ).calls.single()
        val visibility = block.assignedValues.getValue("publicResClass").value.structure

        assertEquals(ScriptExpression.Literal("true", ScriptLiteralKind.BOOLEAN), visibility)
        assertEquals("acme.resources", block.assignedValues.getValue("packageOfResClass").value.literal)
    }
}
