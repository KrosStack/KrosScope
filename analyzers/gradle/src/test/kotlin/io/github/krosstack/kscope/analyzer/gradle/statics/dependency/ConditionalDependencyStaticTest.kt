package io.github.krosstack.kscope.analyzer.gradle.statics.dependency

import io.github.krosstack.kscope.analyzer.gradle.statics.StaticWorkspace
import io.github.krosstack.kscope.analyzer.gradle.statics.block
import io.github.krosstack.kscope.analyzer.gradle.statics.edgesOf
import io.github.krosstack.kscope.analyzer.gradle.statics.literalCall
import io.github.krosstack.kscope.analyzer.gradle.statics.writeKotlinScript
import io.github.krosstack.kscope.model.Certainty
import io.github.krosstack.kscope.model.Resolution
import io.github.krosstack.kscope.model.TextRange
import io.github.krosstack.kscope.spi.worker.ScriptArgument
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

class ConditionalDependencyStaticTest {
    @Test
    fun `groovy branches and loops weaken only their dependency declarations`() {
        StaticWorkspace("dependencies-groovy").use { tree ->
            tree.write(
                "app/build.gradle",
                """
                dependencies {
                    if (enabled) { implementation 'a:b:1' } else { implementation 'c:d:2' }
                    for (n in names) { implementation 'e:f:3' }
                    implementation 'g:h:4'
                }
                """.trimIndent(),
            )
            val edges = tree.provided().edgesOf(":app").sortedBy { it.site?.range?.startLine }

            assertEquals(4, edges.size)
            assertEquals(listOf("true", "true", "true", null), edges.map { it.attributes["conditional"] })
            assertEquals(
                listOf(Certainty.HEURISTIC, Certainty.HEURISTIC, Certainty.HEURISTIC, Certainty.EXACT),
                edges.map { assertIs<Resolution.Resolved>(it.resolution).certainty },
            )
        }
    }

    @Test
    fun `a groovy throw or return in a branch weakens the declarations after it`() {
        listOf("throw new GradleException('off')", "return").forEach { exit ->
            StaticWorkspace("dependencies-groovy").use { tree ->
                tree.write(
                    "app/build.gradle",
                    "dependencies {\n    implementation 'a:b:1'\n    if (!enabled) { $exit }\n" +
                        "    implementation 'c:d:2'\n}\n",
                )
                val edges = tree.provided().edgesOf(":app").sortedBy { it.site?.range?.startLine }

                assertEquals(listOf(null, "true"), edges.map { it.attributes["conditional"] }, exit)
            }
        }
        StaticWorkspace("dependencies-groovy").use { tree ->
            tree.write("app/build.gradle", "dependencies {\n    return implementation('a:b:1')\n}\n")

            assertEquals(listOf(null), tree.provided().edgesOf(":app").map { it.attributes["conditional"] })
        }
    }

    @Test
    fun `a conditional dependency block weakens project file and unknown notations`() {
        StaticWorkspace("dependencies-groovy").use { tree ->
            tree.write(
                "app/build.gradle",
                """
                if (enabled) {
                    dependencies {
                        implementation project(':core')
                        implementation files('libs/local.jar')
                        implementation computedNotation
                    }
                }
                dependencies { implementation 'g:h:4' }
                """.trimIndent(),
            )
            val edges = tree.provided().edgesOf(":app").sortedBy { it.site?.range?.startLine }

            assertEquals(4, edges.size)
            assertEquals(listOf("true", "true", "true", null), edges.map { it.attributes["conditional"] })
            assertEquals(
                List(2) { Certainty.HEURISTIC },
                edges.take(2).map {
                    assertIs<Resolution.Resolved>(it.resolution).certainty
                },
            )
            assertIs<Resolution.Unresolved>(edges[2].resolution)
            assertEquals(Certainty.EXACT, assertIs<Resolution.Resolved>(edges.last().resolution).certainty)
        }
    }

    @Test
    fun `kotlin ranges mark only declarations enclosed by the control statement`() {
        StaticWorkspace("dependencies-kotlin").use { tree ->
            val marker = block("if").copy(range = TextRange(2, 5, 4, 6))
            val guarded = literalCall("implementation", "a:b:1").copy(range = TextRange(3, 9, 3, 32))
            val plain = literalCall("implementation", "c:d:2").copy(range = TextRange(5, 5, 5, 28))
            tree.writeKotlinScript(
                "app/build.gradle.kts",
                block("dependencies", marker, guarded, plain).copy(range = TextRange(1, 1, 6, 2)),
            )
            tree.write(
                "app/build.gradle.kts",
                """
                dependencies {
                    if (x) {
                        implementation("a:b:1")
                    }
                    implementation("c:d:2")
                }
                """.trimIndent(),
            )
            val edges = tree.provided().edgesOf(":app").sortedBy { it.site?.range?.startLine }

            assertEquals(2, edges.size)
            assertEquals(listOf("true", null), edges.map { it.attributes["conditional"] })
            assertEquals(
                listOf(Certainty.HEURISTIC, Certainty.EXACT),
                edges.map {
                    assertIs<Resolution.Resolved>(it.resolution).certainty
                },
            )
        }
    }

    @Test
    fun `a placeholder marker guards only later siblings of its body`() {
        assertSiblingFallback("if")
    }

    @Test
    fun `a leave in a nested body guards what follows in every enclosing body, a throw only its own body`() {
        mapOf("leave" to listOf("true", "true"), "throw" to listOf(null, null)).forEach { (keyword, expected) ->
            StaticWorkspace("dependencies-kotlin").use { tree ->
                val nested = block("run", block(keyword))
                tree.writeKotlinScript(
                    "app/build.gradle.kts",
                    block("dependencies", nested, literalCall("implementation", "a:b:1")),
                    block("dependencies", literalCall("api", "c:d:2")),
                )
                val edges = tree.provided().edgesOf(":app")

                assertEquals(expected, edges.map { it.attributes["conditional"] }, keyword)
            }
        }
    }

    @Test
    fun `a return guards later siblings without leaking into other bodies`() {
        assertSiblingFallback("return")
    }

    @Test
    fun `conditional library aliases and bundle members all retain heuristic certainty`() {
        StaticWorkspace("dependencies-kotlin").use { tree ->
            val library = literalCall("implementation", "unused").copy(
                arguments = listOf(ScriptArgument(null, null, "libs.kotlin.test")),
            )
            val bundle = library.copy(arguments = listOf(ScriptArgument(null, null, "libs.bundles.testing")))
            tree.writeKotlinScript("app/build.gradle.kts", block("dependencies", block("if"), library, bundle))
            val edges = tree.provided().edgesOf(":app").sortedBy { it.site?.range?.startLine }

            assertEquals(3, edges.size)
            assertEquals(List(3) { "true" }, edges.map { it.attributes["conditional"] })
            assertEquals(
                List(3) { Certainty.HEURISTIC },
                edges.map {
                    assertIs<Resolution.Resolved>(it.resolution).certainty
                },
            )
        }
    }

    @Test
    fun `a placeholder before a dependency block guards its descendants`() {
        StaticWorkspace("dependencies-kotlin").use { tree ->
            tree.writeKotlinScript(
                "app/build.gradle.kts",
                block("kotlin", block("if"), block("dependencies", literalCall("implementation", "a:b:1"))),
                block("dependencies", literalCall("implementation", "c:d:2")),
            )
            val edges = tree.provided().edgesOf(":app").sortedBy { it.site?.range?.startLine }

            assertEquals(2, edges.size)
            assertEquals(listOf("true", null), edges.map { it.attributes["conditional"] })
            assertEquals(
                listOf(Certainty.HEURISTIC, Certainty.EXACT),
                edges.map {
                    assertIs<Resolution.Resolved>(it.resolution).certainty
                },
            )
        }
    }

    private fun assertSiblingFallback(keyword: String) {
        StaticWorkspace("dependencies-kotlin").use { tree ->
            val marker = if (keyword == "return") {
                block(keyword).copy(range = TextRange(2, 1, 2, 7))
            } else {
                block(keyword)
            }
            val guarded = literalCall("implementation", "a:b:1")
            val plain = guarded.copy()
            val before = literalCall("api", "c:d:2")
            tree.writeKotlinScript(
                "app/build.gradle.kts",
                block("dependencies", before, marker, guarded),
                block("dependencies", plain),
            )
            val edges = tree.provided().edgesOf(":app").sortedByDescending { it.attributes["conditional"] == "true" }

            assertEquals(3, edges.size)
            assertEquals(listOf("true", null, null), edges.map { it.attributes["conditional"] })
            assertEquals(
                listOf(Certainty.HEURISTIC, Certainty.EXACT, Certainty.EXACT),
                edges.map {
                    assertIs<Resolution.Resolved>(it.resolution).certainty
                },
            )
        }
    }
}
