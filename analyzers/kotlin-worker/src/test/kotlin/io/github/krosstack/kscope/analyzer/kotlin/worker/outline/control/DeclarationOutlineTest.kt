package io.github.krosstack.kscope.analyzer.kotlin.worker.outline.control

import io.github.krosstack.kscope.analyzer.kotlin.worker.outline.OutlineFixture
import io.github.krosstack.kscope.spi.worker.ScriptExpression
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

class DeclarationOutlineTest {
    @Test
    fun `expression lambdas announce omitted declarations instead of appearing empty`() {
        OutlineFixture().use { fixture ->
            val statements = listOf(
                "val ignored = exclude(\"old.jar\")",
                "var ignored = exclude(\"old.jar\")",
                "val ignored by exclude(\"old.jar\")",
                "fun ignored() = exclude(\"old.jar\")",
                "42",
            )
            for (statement in statements) {
                val argument = fixture.ofText(
                    "build.gradle.kts",
                    "implementation(fileTree(\"libs\") { $statement })",
                ).calls.single().arguments.single()
                val body = assertIs<ScriptExpression.Call>(argument.structure).call.body

                assertEquals(1, body.size, statement)
                assertTrue(body.single().name !in setOf("include", "exclude"), statement)
            }
        }
    }

    @Test
    fun `a truly empty expression lambda has an empty outline body`() {
        OutlineFixture().use { fixture ->
            val argument = fixture.ofText(
                "build.gradle.kts",
                "implementation(fileTree(\"libs\") { })",
            ).calls.single().arguments.single()

            assertEquals(emptyList(), assertIs<ScriptExpression.Call>(argument.structure).call.body)
        }
    }

    @Test
    fun `a local declaration in a statement lambda leaves a marker while a delegated one stays a call`() {
        OutlineFixture().use { fixture ->
            val sourceSets = fixture.ofText(
                "build.gradle.kts",
                "sourceSets {\n    val restored = java.srcDir(\"src\")\n    val main by getting { }\n}",
            ).calls.single()

            assertEquals(listOf("declaration", "getting"), sourceSets.body.map { it.name })
            assertEquals(setOf("restored"), sourceSets.body.first().assignedValues.keys)
        }
    }
}
