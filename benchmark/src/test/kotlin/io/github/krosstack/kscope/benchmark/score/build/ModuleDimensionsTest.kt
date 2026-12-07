package io.github.krosstack.kscope.benchmark.score.build

import io.github.krosstack.kscope.benchmark.gold.GoldBuildModel
import io.github.krosstack.kscope.benchmark.graph.GraphIndex
import io.github.krosstack.kscope.benchmark.score.FakeGraph
import io.github.krosstack.kscope.benchmark.score.Graphs
import io.github.krosstack.kscope.model.ModuleTrait
import kotlin.test.Test
import kotlin.test.assertEquals

class ModuleDimensionsTest {
    private val root = Graphs.buildRoot("build-logic")

    private val graph = FakeGraph(
        buildRoots = listOf(root),
        modules = listOf(
            Graphs.module(":android", "build-logic/android", root.id, setOf(ModuleTrait.BUILD_LOGIC)),
            Graphs.module(":kotlin", "build-logic/kotlin", root.id, setOf(ModuleTrait.BUILD_LOGIC)),
        ),
    )

    @Test
    fun `an included build with several projects is one included build`() {
        val dimensions = ModuleDimensions(GraphIndex(graph)).dimensions(
            GoldBuildModel(workspace = "w", gradleVersion = "8", includedBuilds = listOf("build-logic")),
        )

        val included = dimensions.single { it.name == "included builds" }
        assertEquals(listOf("build-logic"), included.expected.map { it.key })
        assertEquals(listOf("build-logic"), included.produced.map { it.key })
    }
}
