package io.github.krosstack.kscope.analyzer.android.aidl.linking

import io.github.krosstack.kscope.analyzer.android.DroidModel
import io.github.krosstack.kscope.analyzer.android.aidl.AidlWorkspace
import io.github.krosstack.kscope.analyzer.android.linking.DependencyVariants
import io.github.krosstack.kscope.analyzer.android.linking.FakeGraph
import io.github.krosstack.kscope.model.Certainty
import io.github.krosstack.kscope.model.Fact
import io.github.krosstack.kscope.model.NodeRef
import io.github.krosstack.kscope.model.RepoPath
import io.github.krosstack.kscope.model.Resolution
import io.github.krosstack.kscope.model.SourceRoot
import io.github.krosstack.kscope.model.SourceRootKind
import io.github.krosstack.kscope.spi.BuildModel
import io.github.krosstack.kscope.spi.graph.GraphReader
import kotlin.test.Test
import kotlin.test.assertEquals

class CrossModuleParcelableTest {
    @Test
    fun `debug parcelables retain release dependency classes as on main`() {
        val model = model()
        val workspace = AidlWorkspace(
            mapOf("app/src/debug/aidl/p/Status.aidl" to "package p; parcelable Status;"),
            model,
        )
        val code = CodeSide(":lib", "release")
        val target = code.symbol("p.Status")
        val facts = workspace.produce().flatMap { it.facts } + code.facts +
            model.dependencies.map { Fact.OfRelationship(it) }
        val graph = object : GraphReader by AidlGraph(facts) {
            override fun structure() = FakeGraph(facts, model).structure()
        }
        val out = mutableListOf<Fact>()
        AidlLinker().link(graph) { out += it.facts }
        val answer = out.filterIsInstance<Fact.OfRelationship>().single { it.value.subKind == "parcelable-class" }
        assertEquals(Resolution.Resolved(NodeRef.OfSymbol(target.id), Certainty.EXACT), answer.value.resolution)
    }

    @Test
    fun `debug parcelables bind debug dependency classes with module scoped variant ids`() {
        val model = model()
        val workspace = AidlWorkspace(
            mapOf("app/src/debug/aidl/p/Status.aidl" to "package p; parcelable Status;"),
            model,
        )
        val code = CodeSide(":lib", "debug")
        val target = code.symbol("p.Status")
        val facts = workspace.produce().flatMap { it.facts } + code.facts +
            model.dependencies.map { Fact.OfRelationship(it) }
        val graph = object : GraphReader by AidlGraph(facts) {
            override fun structure() = FakeGraph(facts, model).structure()
        }
        val out = mutableListOf<Fact>()
        AidlLinker().link(graph) { out += it.facts }
        val answer = out.filterIsInstance<Fact.OfRelationship>().single { it.value.subKind == "parcelable-class" }
        assertEquals(Resolution.Resolved(NodeRef.OfSymbol(target.id), Certainty.EXACT), answer.value.resolution)
    }

    @Test
    fun `flavored debug parcelables bind unflavored dependency debug classes`() {
        val model = model(listOf("free"))
        val workspace = AidlWorkspace(
            mapOf("app/src/debug/aidl/p/Status.aidl" to "package p; parcelable Status;"),
            model,
        )
        val code = CodeSide(":lib", "debug")
        val target = code.symbol("p.Status")
        val facts = workspace.produce().flatMap { it.facts } + code.facts +
            model.dependencies.map { Fact.OfRelationship(it) }
        val graph = object : GraphReader by AidlGraph(facts) {
            override fun structure() = FakeGraph(facts, model).structure()
        }
        val out = mutableListOf<Fact>()
        AidlLinker().link(graph) { out += it.facts }
        val answer = out.filterIsInstance<Fact.OfRelationship>().single { it.value.subKind == "parcelable-class" }
        assertEquals(Resolution.Resolved(NodeRef.OfSymbol(target.id), Certainty.EXACT), answer.value.resolution)
    }

    @Test
    fun `an extra app dimension keeps dependency parcelable bindings`() {
        val model = model(base = DependencyVariants.extraDimensionModel())
        val workspace = AidlWorkspace(
            mapOf("app/src/debug/aidl/p/Status.aidl" to "package p; parcelable Status;"),
            model,
        )
        val code = CodeSide(":lib", "debug")
        val target = code.symbol("p.Status")
        val facts = workspace.produce().flatMap { it.facts } + code.facts +
            model.dependencies.map { Fact.OfRelationship(it) }
        val graph = object : GraphReader by AidlGraph(facts) {
            override fun structure() = FakeGraph(facts, model).structure()
        }
        val out = mutableListOf<Fact>()
        AidlLinker().link(graph) { out += it.facts }
        val answer = out.filterIsInstance<Fact.OfRelationship>().single { it.value.subKind == "parcelable-class" }
        assertEquals(Resolution.Resolved(NodeRef.OfSymbol(target.id), Certainty.EXACT), answer.value.resolution)
    }

    private fun model(
        flavors: List<String> = emptyList(),
        base: BuildModel = DependencyVariants.model(flavors = flavors, dependencyFlavors = emptyList()),
    ): BuildModel = base.copy(
        sourceSets = base.sourceSets.map {
            if (it.id == DroidModel.sourceSetId(":app", "debug")) {
                it.copy(
                    roots = it.roots + SourceRoot(
                        RepoPath("app/src/debug/aidl"),
                        SourceRootKind("aidl"),
                        false,
                    ),
                )
            } else {
                it
            }
        },
    )
}
