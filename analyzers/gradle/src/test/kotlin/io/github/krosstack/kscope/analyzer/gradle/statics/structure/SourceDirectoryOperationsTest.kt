package io.github.krosstack.kscope.analyzer.gradle.statics.structure

import io.github.krosstack.kscope.analyzer.gradle.statics.StaticWorkspace
import io.github.krosstack.kscope.analyzer.gradle.statics.block
import io.github.krosstack.kscope.analyzer.gradle.statics.literalCall
import io.github.krosstack.kscope.analyzer.gradle.statics.module
import io.github.krosstack.kscope.analyzer.gradle.statics.sourceSets
import io.github.krosstack.kscope.analyzer.gradle.statics.writeKotlinScript
import io.github.krosstack.kscope.spi.BuildModelResult
import io.github.krosstack.kscope.spi.SourceRootConfiguration
import io.github.krosstack.kscope.spi.worker.ScriptArgument
import io.github.krosstack.kscope.spi.worker.ScriptCall
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class SourceDirectoryOperationsTest {
    @Test
    fun `Groovy assignments mixed with calls preserve roots and diagnose missing order`() {
        for (kind in kinds) {
            for (operations in listOf(
                "$kind.setSrcDirs(['missing']); $kind.srcDirs = ['src/main/$kind']",
                "$kind.srcDirs = []; $kind.srcDirs += ['src/main/$kind']",
                "$kind.srcDirs = []; $kind.srcDir('src/main/$kind')",
                "$kind { setSrcDirs(['missing']); srcDirs = ['src/main/$kind'] }",
            )) {
                StaticWorkspace("roots").use { tree ->
                    tree.directory("wire/src/main/$kind")
                    tree.write(
                        "wire/build.gradle",
                        "plugins { id 'java' }; sourceSets { main { $operations } }",
                    )
                    assertUnreadable(tree.provided(), kind)
                }
            }
        }
    }

    @Test
    fun `Kotlin assignments mixed with calls cannot establish the final directories`() {
        for (kind in kinds) {
            for (name in listOf("setSrcDirs", "+=", "srcDir", "srcDirs")) {
                StaticWorkspace("roots").use { tree ->
                    tree.directory("wire/src/main/$kind")
                    tree.configure(
                        block(
                            "main",
                            operation(name, kind, "listOf(\"missing\")"),
                            assignments = mapOf("$kind.srcDirs" to "listOf(\"src/main/$kind\")"),
                        ),
                    )
                    assertUnreadable(tree.provided(), kind)
                }
            }
        }
    }

    @Test
    fun `ordered setter and supported additions restore conventional roots`() {
        for (kind in kinds) {
            for ((name, receiver) in listOf(
                "+=" to "$kind.srcDirs",
                "srcDir" to kind,
                "srcDirs" to kind,
                "from" to "$kind.srcDirs",
            )) {
                StaticWorkspace("roots").use { tree ->
                    tree.directory("wire/src/main/$kind")
                    tree.configure(
                        block(
                            "main",
                            operation("setSrcDirs", kind, "emptyList()"),
                            operation(name, receiver, "\"src/main/$kind\""),
                        ),
                    )
                    val result = tree.provided()
                    assertConventionalRoot(result, kind)
                    assertTrue(result.diagnostics.none { it.code.value == UNRESOLVED })
                }
            }
        }
    }

    @Test
    fun `Groovy compound additions preserve their order inside directory blocks`() {
        StaticWorkspace("roots").use { tree ->
            tree.write(
                "wire/build.gradle",
                "plugins { id 'java' }; sourceSets { main { proto { " +
                    "setSrcDirs([]); srcDirs += ['src/main/proto'] } } }",
            )
            val result = tree.provided()
            assertConventionalRoot(result, "proto")
            assertTrue(result.diagnostics.none { it.code.value == UNRESOLVED })
        }
    }

    @Test
    fun `ordered replacements after additions still clear roots`() {
        StaticWorkspace("roots").use { tree ->
            tree.configure(
                block(
                    "main",
                    operation("+=", "proto.srcDirs", "listOf(\"src/main/proto\")"),
                    operation("setSrcDirs", "proto", "emptyList()"),
                ),
            )
            val result = tree.provided()
            assertEquals(
                listOf("proto"),
                SourceRootConfiguration.configuredKinds(result.module(":wire"), "main").map { it.value },
            )
            assertTrue(result.sourceSets(":wire").getValue("main").roots.none { it.kind.value == "proto" })
            assertTrue(result.diagnostics.none { it.code.value == UNRESOLVED })
        }
    }

    @Test
    fun `unrecognized operations cannot be discarded before or after a replacement`() {
        for (unknown in listOf(
            operation("clear", "proto.srcDirs", ""),
            operation("-=", "proto.srcDirs", "listOf(\"missing\")"),
            operation("customize", "proto", ""),
            block("proto", operation("customize", null, "")),
        )) {
            val setter = operation("setSrcDirs", "proto", "emptyList()")
            for (calls in listOf(listOf(unknown, setter), listOf(setter, unknown), listOf(unknown))) {
                StaticWorkspace("roots").use { tree ->
                    tree.configure(block("main").copy(body = calls))
                    assertUnreadable(tree.provided(), "proto")
                }
            }
        }
    }

    @Test
    fun `an unresolved addition is not hidden by a later replacement`() {
        StaticWorkspace("roots").use { tree ->
            tree.configure(
                block(
                    "main",
                    operation("srcDir", "proto", "configuredDirectory()"),
                    operation("setSrcDirs", "proto", "emptyList()"),
                ),
            )
            assertUnreadable(tree.provided(), "proto")
        }
    }

    @Test
    fun `unsupported directory arguments cannot be read as an empty list`() {
        val named = operation("srcDirs", "proto", "\"src/main/proto\"").copy(
            arguments = listOf(ScriptArgument("directories", null, "\"src/main/proto\"")),
        )
        for (call in listOf(
            named,
            operation("setSrcDirs", "proto", ""),
            operation("+=", "proto.srcDirs", ""),
            operation("srcDir", "proto", ""),
        )) {
            StaticWorkspace("roots").use { tree ->
                tree.configure(block("main", operation("setSrcDirs", "proto", "emptyList()"), call))
                assertUnreadable(tree.provided(), "proto")
            }
        }
    }

    private fun operation(name: String, receiver: String?, expression: String): ScriptCall = block(name).copy(
        receiver = receiver,
        arguments = expression.takeIf { it.isNotEmpty() }?.let {
            listOf(ScriptArgument(null, null, it))
        }.orEmpty(),
    )

    private fun assertUnreadable(result: BuildModelResult.Provided, kind: String) {
        assertConventionalRoot(result, kind)
        val storedKind = rootKinds[kind] ?: kind
        assertTrue(
            result.diagnostics.any {
                it.code.value == UNRESOLVED && it.message.contains("could not be read") &&
                    it.message.contains("'$storedKind'") && it.message.contains("'main'")
            },
        )
    }

    private fun assertConventionalRoot(result: BuildModelResult.Provided, kind: String) {
        val storedKind = rootKinds[kind] ?: kind
        assertTrue(
            SourceRootConfiguration.configuredKinds(result.module(":wire"), "main").none { it.value == storedKind },
        )
        assertTrue(result.sourceSets(":wire").getValue("main").roots.any { it.kind.value == storedKind })
    }

    private companion object {
        val kinds = listOf("proto", "sqldelight", "aidl", "kotlin", "java", "resources", "res", "assets")
        val rootKinds = mapOf("res" to "android.res", "assets" to "android.assets")
        const val UNRESOLVED = "gradle.static.source-directories-unresolved"
    }
}

private fun StaticWorkspace.configure(main: ScriptCall) {
    writeKotlinScript(
        "wire/build.gradle.kts",
        block("plugins", literalCall("id", "java")),
        block("sourceSets", main),
    )
}
