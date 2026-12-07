package io.github.krosstack.kscope.analyzer.android.modules

import io.github.krosstack.kscope.analyzer.android.DroidModel
import io.github.krosstack.kscope.analyzer.android.linking.DependencyVariants
import io.github.krosstack.kscope.model.Certainty
import io.github.krosstack.kscope.model.EvidenceClass
import io.github.krosstack.kscope.model.SourceSet
import io.github.krosstack.kscope.model.SourceSetRole
import io.github.krosstack.kscope.model.Variant
import io.github.krosstack.kscope.model.VariantId
import kotlin.test.Test
import kotlin.test.assertEquals

internal class EdgeScopedSelectionTest {
    private val modules = listOf(":app", ":mid", ":lib", ":x")
    private val variants = modules.flatMap { path -> listOf("debug", "release").map { variant(path, it) } }
    private val sourceSets = modules.flatMap { path ->
        listOf(sourceSet(path, "main", listOf("debug", "release"))) +
            listOf("debug", "release").map { sourceSet(path, it, listOf(it)) }
    }

    @Test
    fun `a dependency reached through a debug edge selects only its debug variant`() {
        val graph = ModuleGraph(
            sourceSets,
            listOf(
                DependencyVariants.dependency(":app", ":mid"),
                DependencyVariants.dependency(":mid", ":lib", DroidModel.sourceSetId(":mid", "debug")),
                DependencyVariants.dependency(":lib", ":x", DroidModel.sourceSetId(":lib", "release")),
            ),
            variants,
        )

        val closure = graph.closure(DroidModel.moduleId(":app"), setOf(id(":app", "debug"), id(":app", "release")))

        assertEquals(listOf(":mid", ":lib").map(DroidModel::moduleId), closure)
    }

    @Test
    fun `a dependency reached through an edge of every variant keeps the edges of each build type`() {
        val graph = ModuleGraph(
            sourceSets,
            listOf(
                DependencyVariants.dependency(":app", ":mid"),
                DependencyVariants.dependency(":mid", ":lib", DroidModel.sourceSetId(":mid", "main")),
                DependencyVariants.dependency(":lib", ":x", DroidModel.sourceSetId(":lib", "release")),
            ),
            variants,
        )

        val closure = graph.closure(DroidModel.moduleId(":app"), setOf(id(":app", "debug"), id(":app", "release")))

        assertEquals(listOf(":mid", ":lib", ":x").map(DroidModel::moduleId), closure)
    }

    private fun id(path: String, name: String) = VariantId("${DroidModel.moduleId(path).value}#variant/$name")

    private fun variant(path: String, name: String) =
        Variant(id(path, name), DroidModel.moduleId(path), name, name, emptyList())

    private fun sourceSet(path: String, name: String, held: List<String>) = SourceSet(
        id = DroidModel.sourceSetId(path, name),
        module = DroidModel.moduleId(path),
        name = name,
        role = SourceSetRole.MAIN,
        dependsOn = emptyList(),
        roots = emptyList(),
        targets = emptyList(),
        variants = held.map { id(path, it) },
        evidenceClass = EvidenceClass.BUILD_MODEL,
        certainty = Certainty.EXACT,
    )
}
