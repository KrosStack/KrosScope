package io.github.krosstack.kscope.analyzer.gradle.statics.convention

import io.github.krosstack.kscope.analyzer.gradle.statics.StaticWorkspace
import io.github.krosstack.kscope.analyzer.gradle.statics.block
import io.github.krosstack.kscope.analyzer.gradle.statics.edgesOf
import io.github.krosstack.kscope.analyzer.gradle.statics.literalCall
import io.github.krosstack.kscope.analyzer.gradle.statics.writeKotlinScript
import io.github.krosstack.kscope.model.Certainty
import io.github.krosstack.kscope.model.KscopeJson
import io.github.krosstack.kscope.model.NodeRef
import io.github.krosstack.kscope.model.RelationKind
import io.github.krosstack.kscope.model.Resolution
import io.github.krosstack.kscope.model.TextRange
import io.github.krosstack.kscope.spi.worker.PluginClassOutline
import io.github.krosstack.kscope.spi.worker.ScriptArgument
import io.github.krosstack.kscope.spi.worker.ScriptExpression
import io.github.krosstack.kscope.spi.worker.ScriptOutline
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class FunctionDefaultDependencyStaticTest {
    @Test
    fun `an inlined literal default produces a heuristic dependency edge`() {
        StaticWorkspace("class-conventions").use { tree ->
            val receiver = literalCall("val", "this").copy(typeArguments = listOf("Project"))
            val notation = literalCall("val", "notation").copy(
                typeArguments = listOf("String"),
                arguments = literalCall("val", "notation").arguments +
                    ScriptArgument(null, "g:a:1", "\"g:a:1\"", ScriptExpression.Literal("g:a:1")),
            )
            val dependency = literalCall("add", "implementation").copy(
                arguments = literalCall("add", "implementation").arguments +
                    ScriptArgument(null, null, "notation", ScriptExpression.Access("notation")),
            )
            val helper = block("addDeps", receiver, notation, block("dependencies", dependency)).copy(inlined = true)
            val plugin = PluginClassOutline(
                "AndroidLibraryPlugin",
                listOf(helper),
                TextRange(1, 1, 10, 1),
            )
            tree.write(
                "${ClassConventionTree.LOGIC}/AndroidLibraryPlugin.kt.outline.json",
                KscopeJson.encodeToString(ScriptOutline.serializer(), ScriptOutline(emptyList(), listOf(plugin))),
            )
            tree.writeKotlinScript("lib/build.gradle.kts", block("plugins", literalCall("id", "acme.android.library")))

            val edges = tree.provided().edgesOf(":lib")
            val edge = edges.single()
            val resolution = edge.resolution as Resolution.Resolved

            assertEquals(RelationKind.DEPENDS_ON, edge.kind)
            assertEquals("maven:g:a", (resolution.target as NodeRef.OfExternal).coordinate)
            assertEquals("1", edge.attributes["version"])
            assertEquals("implementation", edge.attributes["configuration"])
            assertEquals(Certainty.HEURISTIC, resolution.certainty)
            assertTrue(edge.site?.artifact?.path?.value?.endsWith("/AndroidLibraryPlugin.kt") == true)
        }
    }
}
