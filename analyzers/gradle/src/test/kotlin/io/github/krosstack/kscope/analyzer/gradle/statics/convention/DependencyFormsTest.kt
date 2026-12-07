package io.github.krosstack.kscope.analyzer.gradle.statics.convention

import io.github.krosstack.kscope.analyzer.gradle.catalog.CatalogLookup
import io.github.krosstack.kscope.analyzer.gradle.catalog.CatalogParser
import io.github.krosstack.kscope.analyzer.gradle.catalog.CatalogResolver
import io.github.krosstack.kscope.analyzer.gradle.catalog.RegisteredCatalog
import io.github.krosstack.kscope.analyzer.gradle.script.ParsedExpressions
import io.github.krosstack.kscope.analyzer.gradle.statics.dependency.FileNotations
import io.github.krosstack.kscope.model.ArtifactRef
import io.github.krosstack.kscope.model.BuildRootId
import io.github.krosstack.kscope.model.RepoPath
import io.github.krosstack.kscope.model.RepositoryId
import io.github.krosstack.kscope.model.TextRange
import io.github.krosstack.kscope.spi.worker.ScriptArgument
import io.github.krosstack.kscope.spi.worker.ScriptCall
import io.github.krosstack.kscope.spi.worker.ScriptExpression
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

class DependencyFormsTest {
    private val anywhere = TextRange(1, 1, 1, 1)
    private val resolver = CatalogResolver(
        mapOf(
            "libs" to RegisteredCatalog(
                CatalogParser(
                    "libs",
                    ArtifactRef(RepositoryId("r"), RepoPath("gradle/libs.versions.toml")),
                    "[libraries]\njunit = \"junit:junit:4.13.2\"\n",
                ).parse().catalog,
                BuildRootId("r//"),
            ),
        ),
    )

    private fun call(name: String, vararg arguments: ScriptArgument) =
        ScriptCall(name, null, arguments.toList(), emptyList(), emptyMap(), anywhere)

    private fun literal(text: String) = ScriptArgument(null, text, "\"$text\"")

    private fun read(notation: String): DependencyBlock {
        val env = Env.none.declare(call("val", literal("alias"), literal("junit")))
        val statement = call("add", literal("implementation"), ParsedExpressions.groovy(notation))
        return DependencyForms.read(call("dependencies").copy(body = listOf(statement)), env)
    }

    @Test
    fun `a parameter inside the receiver of an alias lookup is replaced by its value`() {
        val block = read("libs.findLibrary(alias).get()")

        val notation = block.declarations.single().arguments[1].structure
        val found = assertIs<CatalogLookup.Found>(resolver.lookupByName(notation))
        assertEquals(emptyList(), block.reasons)
        assertEquals("junit:junit", found.reference.entry.value)
    }

    @Test
    fun `a parameter inside a wrapped alias lookup is replaced by its value`() {
        val block = read("platform(libs.findLibrary(alias).get())")

        val wrapped = block.declarations.single().arguments[1].structure
        val inner = assertIs<ScriptExpression.Call>(wrapped)
            .call.arguments.single().structure

        assertEquals(emptyList(), block.reasons)
        assertIs<CatalogLookup.Found>(resolver.lookupByName(inner))
    }

    @Test
    fun `a local directory in a Kotlin map entry remains readable after substitution`() {
        val entry = ScriptArgument(
            null,
            null,
            "\"dir\" to directory",
            ScriptExpression.Entry(ScriptExpression.Literal("dir"), ScriptExpression.Access("directory")),
        )
        val mapping = ScriptArgument(
            null,
            null,
            "mapOf(\"dir\" to directory)",
            ScriptExpression.Call(call("mapOf", entry)),
        )
        val notation = ScriptArgument(
            null,
            null,
            "fileTree(mapOf(\"dir\" to directory))",
            ScriptExpression.Call(call("fileTree", mapping)),
        )
        val env = Env.none.declare(call("val", literal("directory"), literal("libs")))
        val block = call("dependencies").copy(body = listOf(call("implementation", notation)))
        val result = DependencyForms.read(block, env).declarations.single().arguments.single()

        assertEquals("fileTree(mapOf(\"dir\" to \"libs\"))", result.expression)
        assertEquals("libs", FileNotations.parse(result.structure)?.singleOrNull()?.path)
    }

    @Test
    fun `locals in Groovy map and sequence nodes remain readable after substitution`() {
        val env = Env.none.declare(call("val", literal("directory"), literal("libs")))
            .declare(call("val", literal("pattern"), literal("*.jar")))
        val notation = ParsedExpressions.groovy("fileTree([dir: directory, include: [pattern]])")
        val block = call("dependencies").copy(body = listOf(call("implementation", notation)))
        val result = DependencyForms.read(block, env).declarations.single().arguments.single()
        val tree = FileNotations.parse(result.structure)?.singleOrNull()

        assertEquals("libs" to listOf("*.jar"), tree?.let { it.path to it.include })
    }

    @Test
    fun `a local root accessor in a template remains readable after substitution`() {
        val root = ScriptArgument(null, null, "rootDir", ScriptExpression.Access("rootDir"))
        val env = Env.none.declare(call("val", literal("root"), root))
        val notation = ParsedExpressions.groovy("files(\"${'$'}{root}/libs/a.jar\")")
        val block = call("dependencies").copy(body = listOf(call("implementation", notation)))
        val result = DependencyForms.read(block, env).declarations.single().arguments.single()
        val file = FileNotations.parse(result.structure)?.singleOrNull()

        assertEquals("libs/a.jar" to true, file?.let { it.path to it.fromRoot })
    }
}
