package io.github.krosstack.kscope.analyzer.gradle.statics.structure

import io.github.krosstack.kscope.analyzer.gradle.statics.StaticWorkspace
import io.github.krosstack.kscope.analyzer.gradle.statics.block
import io.github.krosstack.kscope.analyzer.gradle.statics.literalCall
import io.github.krosstack.kscope.analyzer.gradle.statics.module
import io.github.krosstack.kscope.analyzer.gradle.statics.sourceSets
import io.github.krosstack.kscope.analyzer.gradle.statics.writeKotlinScript
import io.github.krosstack.kscope.model.TextRange
import io.github.krosstack.kscope.spi.BuildModelResult
import io.github.krosstack.kscope.spi.worker.ScriptArgument
import io.github.krosstack.kscope.spi.worker.ScriptAssignment
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class SourceDirectorySoundnessTest {
    @Test
    fun `typed Kotlin literals clear existing Java conventions`() {
        for (expression in listOf("emptyList<String>()", "listOf<String>()")) {
            StaticWorkspace("roots").use { tree ->
                tree.directory("wire/src/main/java")
                val setter = block("setSrcDirs").copy(
                    receiver = "java",
                    arguments = listOf(ScriptArgument(null, null, expression)),
                )
                tree.writeKotlinScript(
                    "wire/build.gradle.kts",
                    block("plugins", literalCall("id", "java")),
                    block("sourceSets", block("main", setter)),
                )
                assertCleared(tree.provided(), "main", "java")
            }
        }
    }

    @Test
    fun `Groovy clears Kotlin conventions but conditional clearing stays unresolved`() {
        StaticWorkspace("roots").use { tree ->
            tree.directory("wire/src/main/kotlin")
            tree.write("wire/build.gradle", "plugins { id 'java' }; sourceSets { main { kotlin.srcDirs = [] } }")
            assertCleared(tree.provided(), "main", "kotlin")
            tree.write(
                "wire/build.gradle",
                "plugins { id 'java' }; sourceSets { main { if (x) { kotlin.srcDirs = [] } } }",
            )
            assertUnresolved(tree.provided(), "kotlin")
        }
    }

    @Test
    fun `Kotlin conditions guard setter calls and assigned value ranges`() {
        StaticWorkspace("roots").use { tree ->
            tree.directory("wire/src/main/java")
            val marker = block("if").copy(range = TextRange(3, 1, 5, 2))
            val setter = block("setSrcDirs").copy(
                receiver = "java",
                arguments = listOf(ScriptArgument(null, null, "emptyList<String>()")),
                range = TextRange(4, 3, 4, 43),
            )
            val assignment = ScriptAssignment(setter.arguments.single(), setter.range)
            val main = block("main", marker, setter).copy(range = TextRange(2, 1, 6, 2))
            val assigned = main.copy(
                body = listOf(marker),
                assignments = mapOf("java.srcDirs" to "emptyList<String>()"),
                assignedValues = mapOf("java.srcDirs" to assignment),
            )
            val exit = block("leave").copy(range = TextRange(3, 9, 3, 30))
            val leave = block("run", exit).copy(range = TextRange(3, 1, 3, 32))
            val leaving = assigned.copy(body = listOf(leave))
            for (configuration in listOf(main, assigned, leaving)) {
                tree.writeKotlinScript(
                    "wire/build.gradle.kts",
                    block("plugins", literalCall("id", "java")),
                    block("sourceSets", configuration).copy(range = TextRange(1, 1, 7, 2)),
                )
                assertUnresolved(tree.provided(), "java")
            }
        }
    }

    @Test
    fun `unfiltered all and configureEach clear every module source set`() {
        for (form in listOf(
            "sourceSets.all { java.srcDirs = [] }",
            "sourceSets.configureEach { java.srcDirs = [] }",
            "sourceSets { all { java.srcDirs = [] } }",
            "sourceSets { configureEach { java.srcDirs = [] } }",
        )) {
            StaticWorkspace("roots").use { tree ->
                tree.directory("wire/src/main/java")
                tree.directory("wire/src/test/java")
                tree.write("wire/build.gradle", "plugins { id 'java' }; $form")
                val result = tree.provided()
                assertEquals(setOf("main", "test"), result.sourceSets(":wire").keys)
                result.sourceSets(":wire").keys.forEach { assertCleared(result, it, "java") }
            }
        }
        StaticWorkspace("roots").use { tree ->
            tree.directory("wire/src/main/java")
            tree.directory("wire/src/test/java")
            tree.write(
                "wire/build.gradle",
                "plugins { id 'java' }; sourceSets { all { java.srcDirs = [] }; main { java.srcDir 'src/main/java' } }",
            )
            val result = tree.provided()
            assertCleared(result, "test", "java")
            assertTrue(result.sourceSets(":wire").getValue("main").roots.any { it.kind.value == "java" })
        }
    }

    @Test
    fun `filtered indexed named and qualified forms warn without clearing`() {
        for (form in listOf(
            "sourceSets { matching { true }.all { java.srcDirs = [] } }",
            "sourceSets { withType(Object) { java.srcDirs = [] } }",
            "sourceSets { forEach { java.srcDirs = [] } }",
            "sourceSets { each { java.srcDirs = [] } }",
            "sourceSets { named('main') { java.srcDirs = [] } }",
            "sourceSets.named('main') { java.srcDirs = [] }",
            "sourceSets['main'].java.srcDirs = []",
            "sourceSets.main.java.srcDirs = []",
            "sourceSets.all(filter) { java.srcDirs = [] }",
            "sourceSets { main { java.srcDirs = []; manifest.srcFile 'AndroidManifest.xml' } }",
            "sourceSets { main { java.srcDirs = []; compileClasspath += files('lib') } }",
            "sourceSets { main { java.srcDirs = []; java.source(sourceSets.test.java) } }",
            "sourceSets { main { java.srcDirs = []; root 'src/main' } }",
            "sourceSets { main { java.srcDirs = []; setRoot('src/main') } }",
            "sourceSets { main { java.srcDirs = []; dependencies { java.source(sourceSets.test.java) } } }",
            "sourceSets { main { java.srcDirs = []; dependencies { java { source(sourceSets.test.java) } } } }",
            "sourceSets { main { java.srcDirs = []; dependencies { def r = java.source(sourceSets.test.java) } } }",
            "sourceSets { main { java.srcDirs = []; dependencies { def d = java; d.source(sourceSets.test.java) } } }",
            "def dirs = sourceSets.main.java; sourceSets { main { java.srcDirs = [] } }; dirs.source(files('x'))",
            "sourceSets { main { java.srcDirs = [] } }; restore(sourceSets.main)",
            "sourceSets { main { java.srcDirs = []; dependencies { configure([java]) { source(resources) } } } }",
            "sourceSets { main { java.setSrcDirs([]); setRoot('src/main') } }",
            "sourceSets { main { java.setSrcDirs([]); root 'src/main' } }",
            "sourceSets { configure(listOf(flag ? main : test)) { java.srcDirs = [] } }",
            "sourceSets { configure(listOf(otherSets.getByName('main'))) { java.srcDirs = [] } }",
            "sourceSets { configure(listOf(main)) { java.srcDirs = [] } }",
            "android { sourceSets.all { java.srcDirs = [] } }",
            "kotlin { sourceSets { all { java.srcDirs = [] } } }",
        )) {
            StaticWorkspace("roots").use { tree ->
                tree.directory("wire/src/main/java")
                tree.write("wire/build.gradle", "plugins { id 'java' }; $form")
                assertUnresolved(tree.provided(), "java")
            }
        }
    }

    @Test
    fun `unknown directory calls and assignment keys trigger the backstop`() {
        for (form in listOf(
            "custom.srcDir('x')",
            "custom.srcDirs = []",
            "custom.setSrcDirs([])",
            "sourceSets { main { custom.srcDirs = [] } }",
            "sourceSets { main { java.srcDirs = [] } }; custom.srcDir('x')",
            "sourceSets { main { java.setSrcDirs([]); println(java.srcDir('src/main/java')) } }",
            "sourceSets { main { java.setSrcDirs([]); ext.restored = java.srcDir('src/main/java') } }",
            "sourceSets { main { java.setSrcDirs([]); println(true ? java.srcDir('src/main/java') : null) } }",
            "sourceSets { main { java.setSrcDirs([]); println([true ? java.srcDir('src/main/java') : null]) } }",
            "sourceSets { main { java.setSrcDirs([]); def restored = java.srcDir('src/main/java') } }",
            "sourceSets { main { java.srcDirs = [] } }; def restored = sourceSets.main.java.srcDir('src/main/java')",
            "sourceSets { main { java.setSrcDirs([]); if (java.srcDir('src/main/java') != null) { println 'x' } } }",
            "sourceSets { main { resources.include('**'); java.setSrcDirs([]); if (java.srcDir('a') != null) { } } }",
            "sourceSets { main { java.setSrcDirs([]); resources.srcDirs.collect { java.srcDir('a') }.size() } }",
            "sourceSets { main { java.setSrcDirs([]); if (setRoot('src/main') != null) { } } }",
            "sourceSets { main { java.setSrcDirs([]) } }; sourceSets.main.java.source(sourceSets.test.java)",
            "sourceSets { main { java.srcDirs = [] } }; sourceSets.main.output.dir('generated')",
            "sourceSets { main { java.srcDirs = [] } }; sourceSets.getByName('main').java.setFrom([])",
            "sourceSets { main { java.srcDirs = [] } }; sourceSets.main.java.from('src/main/java')",
            "sourceSets { main { java.srcDirs = [] } }; sourceSets.main.java.srcDirs.add(file('src/main/java'))",
        )) {
            StaticWorkspace("roots").use { tree ->
                tree.directory("wire/src/main/java")
                tree.write("wire/build.gradle", "plugins { id 'java' }; $form")
                assertUnresolved(tree.provided(), "java")
            }
        }
    }

    @Test
    fun `control flow and conditional enclosing blocks never establish clearing`() {
        for (form in listOf(
            "sourceSets { main { for (x in names) { java.setSrcDirs([]) } } }",
            "sourceSets { main { try { java.srcDirs = [] } finally {} } }",
            "sourceSets { main { return; java.srcDirs = [] } }",
            "sourceSets { main { if (x) { java.setSrcDirs([]) } } }",
            "sourceSets { main { java { if (x) { setSrcDirs([]) } } } }",
            "if (x) { sourceSets { main { java.srcDirs = [] } } }",
            "if (x) { sourceSets.all { java.srcDirs = [] } }",
        )) {
            StaticWorkspace("roots").use { tree ->
                tree.directory("wire/src/main/java")
                tree.write("wire/build.gradle", "plugins { id 'java' }; $form")
                assertUnresolved(tree.provided(), "java")
            }
        }
    }

    @Test
    fun `assignments outside branch ranges remain readable`() {
        StaticWorkspace("roots").use { tree ->
            tree.directory("wire/src/main/java")
            tree.write(
                "wire/build.gradle",
                "plugins { id 'java' }; sourceSets { main { if (x) { }" +
                    "; java.srcDirs = []; dependencies { implementation 'g:a:1' } } }",
            )
            assertCleared(tree.provided(), "main", "java")
        }
    }

    private fun assertCleared(result: BuildModelResult.Provided, name: String, kind: String) {
        assertEquals("[\"$kind\"]", result.module(":wire").attributes["kscope.source-kinds.$name"])
        assertTrue(result.sourceSets(":wire").getValue(name).roots.none { it.kind.value == kind })
        assertTrue(result.diagnostics.none { it.code.value == UNRESOLVED })
    }

    private fun assertUnresolved(result: BuildModelResult.Provided, kind: String) {
        assertTrue(result.module(":wire").attributes.keys.none { it.startsWith("kscope.source-kinds.") })
        assertTrue(result.sourceSets(":wire").getValue("main").roots.any { it.kind.value == kind })
        assertTrue(result.diagnostics.any { it.code.value == UNRESOLVED })
    }

    private companion object {
        const val UNRESOLVED = "gradle.static.source-directories-unresolved"
    }
}
