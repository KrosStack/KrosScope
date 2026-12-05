package io.github.krosstack.kscope.analyzer.gradle.statics.structure

import io.github.krosstack.kscope.analyzer.gradle.statics.StaticWorkspace
import io.github.krosstack.kscope.analyzer.gradle.statics.block
import io.github.krosstack.kscope.analyzer.gradle.statics.literalCall
import io.github.krosstack.kscope.analyzer.gradle.statics.module
import io.github.krosstack.kscope.analyzer.gradle.statics.sourceSets
import io.github.krosstack.kscope.analyzer.gradle.statics.writeKotlinScript
import io.github.krosstack.kscope.spi.SourceRootConfiguration
import io.github.krosstack.kscope.spi.worker.ScriptArgument
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ClearedGeneratorKindsTest {
    @Test
    fun `adding generator directories does not clear the conventional inputs`() {
        StaticWorkspace("roots").use { tree ->
            tree.writeKotlinScript(
                "wire/build.gradle.kts",
                block("plugins", literalCall("id", "java")),
                block("sourceSets", block("main", block("proto", literalCall("srcDir", "extra")))),
            )
            val result = tree.provided()
            val main = result.sourceSets(":wire").getValue("main")
            assertEquals(emptyList(), SourceRootConfiguration.configuredKinds(result.module(":wire"), "main"))
            assertTrue(main.roots.any { it.kind.value == "proto" })
        }
    }

    @Test
    fun `an explicit clearing suppresses generator defaults`() {
        StaticWorkspace("roots").use { tree ->
            tree.writeKotlinScript(
                "wire/build.gradle.kts",
                block("plugins", literalCall("id", "java")),
                block("sourceSets", block("main", assignments = mapOf("proto.srcDirs" to "emptyList()"))),
            )
            val result = tree.provided()
            val main = result.sourceSets(":wire").getValue("main")
            assertEquals(
                listOf("proto"),
                SourceRootConfiguration.configuredKinds(result.module(":wire"), "main").map { it.value },
            )
            assertTrue(result.diagnostics.none { it.code.value == "gradle.static.source-directories-unresolved" })
            assertTrue(main.roots.none { it.kind.value == "proto" })
        }
    }

    @Test
    fun `unconfigured modules have no source kind attributes`() {
        StaticWorkspace("roots").use { tree ->
            assertTrue(
                tree.provided().model.modules.all { module ->
                    module.attributes.keys.none { it.startsWith("kscope.source-kinds.") }
                },
            )
        }
    }

    @Test
    fun `an explicit conventional value has no attribute whether the directory exists or not`() {
        StaticWorkspace("roots").use { tree ->
            for (kind in listOf("proto", "resources")) {
                tree.writeKotlinScript(
                    "wire/build.gradle.kts",
                    block("plugins", literalCall("id", "java")),
                    block(
                        "sourceSets",
                        block("main", assignments = mapOf("$kind.srcDirs" to "listOf(\"src/main/$kind\")")),
                    ),
                )
                assertEquals(emptyList(), tree.configuredKinds())
                tree.directory("wire/src/main/$kind")
                assertEquals(emptyList(), tree.configuredKinds())
            }
        }
    }

    @Test
    fun `a replacement keeps the conventional root and only a clearing is recorded`() {
        StaticWorkspace("roots").use { tree ->
            for (expression in listOf("listOf(\"missing\")", "listOf(\"build/generated/proto\")")) {
                tree.directory("wire/build/generated/proto")
                tree.writeKotlinScript(
                    "wire/build.gradle.kts",
                    block("plugins", literalCall("id", "java")),
                    block("sourceSets", block("main", assignments = mapOf("proto.srcDirs" to expression))),
                )
                assertEquals(emptyList(), tree.configuredKinds())
            }
            tree.directory("wire/inputs")
            tree.writeKotlinScript(
                "wire/build.gradle.kts",
                block("plugins", literalCall("id", "java")),
                block(
                    "sourceSets",
                    block("main", assignments = mapOf("proto.srcDirs" to "listOf(\"missing\", \"inputs\")")),
                ),
            )
            assertEquals(emptyList(), tree.configuredKinds())
            tree.writeKotlinScript(
                "wire/build.gradle.kts",
                block("plugins", literalCall("id", "java")),
                block(
                    "sourceSets",
                    block("main", assignments = mapOf("proto.srcDirs" to "listOf(\"src/main/proto\", \"extra\")")),
                ),
            )
            assertEquals(emptyList(), tree.configuredKinds())
        }
    }

    @Test
    fun `a setter clearing records its kind but a setter restating the convention does not`() {
        StaticWorkspace("roots").use { tree ->
            val setter = block("setSrcDirs").copy(
                receiver = "proto",
                arguments = listOf(ScriptArgument(null, null, "emptyList()")),
            )
            for ((call, expected) in listOf(
                setter to listOf("proto"),
                block(
                    "proto",
                    block("setFrom").copy(receiver = "srcDirs", arguments = setter.arguments),
                ) to listOf("proto"),
                setter.copy(
                    arguments = listOf(ScriptArgument(null, null, "listOf(\"src/main/proto\")")),
                ) to emptyList(),
            )) {
                tree.writeKotlinScript(
                    "wire/build.gradle.kts",
                    block("plugins", literalCall("id", "java")),
                    block("sourceSets", block("main", call)),
                )
                assertEquals(expected, tree.configuredKinds())
            }
        }
    }

    @Test
    fun `unresolved replacements diagnose uncertainty without claiming an explicit difference`() {
        StaticWorkspace("roots").use { tree ->
            tree.writeKotlinScript(
                "wire/build.gradle.kts",
                block("plugins", literalCall("id", "java")),
                block("sourceSets", block("main", assignments = mapOf("proto.srcDirs" to "sourceDirectories()"))),
            )
            val result = tree.provided()
            assertEquals(emptyList(), SourceRootConfiguration.configuredKinds(result.module(":wire"), "main"))
            assertTrue(result.diagnostics.any { it.code.value == "gradle.static.source-directories-unresolved" })
        }
    }

    @Test
    fun `Groovy replacements distinguish a clearing from the conventional value`() {
        StaticWorkspace("roots").use { tree ->
            for ((expression, expected) in listOf("[]" to listOf("proto"), "['src/main/proto']" to emptyList())) {
                tree.write(
                    "wire/build.gradle",
                    "plugins { id 'java' }; sourceSets { main { proto.srcDirs = $expression } }",
                )
                assertEquals(expected, tree.configuredKinds())
            }
        }
    }

    @Test
    fun `directories added after a clearing prevent a rootless attribute`() {
        StaticWorkspace("roots").use { tree ->
            tree.directory("wire/inputs")
            tree.writeKotlinScript(
                "wire/build.gradle.kts",
                block("plugins", literalCall("id", "java")),
                block(
                    "sourceSets",
                    block(
                        "main",
                        literalCall("srcDir", "inputs").copy(receiver = "proto"),
                        assignments = mapOf("proto.srcDirs" to "emptyList()"),
                    ),
                ),
            )
            assertEquals(emptyList(), tree.configuredKinds())
        }
    }

    private fun StaticWorkspace.configuredKinds(): List<String> =
        SourceRootConfiguration.configuredKinds(provided().module(":wire"), "main").map { it.value }
}
