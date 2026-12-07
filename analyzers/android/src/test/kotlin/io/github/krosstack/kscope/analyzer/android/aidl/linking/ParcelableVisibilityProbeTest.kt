package io.github.krosstack.kscope.analyzer.android.aidl.linking

import io.github.krosstack.kscope.analyzer.android.aidl.AidlModel
import io.github.krosstack.kscope.analyzer.android.aidl.AidlWorkspace
import io.github.krosstack.kscope.analyzer.android.linking.FakeGraph
import io.github.krosstack.kscope.model.Fact
import io.github.krosstack.kscope.model.ReasonCode
import io.github.krosstack.kscope.model.RepoPath
import io.github.krosstack.kscope.model.Resolution
import io.github.krosstack.kscope.model.SourceSetRole
import io.github.krosstack.kscope.model.Variant
import io.github.krosstack.kscope.model.VariantId
import io.github.krosstack.kscope.spi.BuildModel
import io.github.krosstack.kscope.spi.graph.GraphReader
import kotlin.test.Test
import kotlin.test.assertEquals

class ParcelableVisibilityProbeTest {
    @Test
    fun `release parcelables cannot bind debug only classes`() {
        assertEquals(
            Resolution.Unresolved("p.Status", ReasonCode("aidl.parcelable-class-not-found")),
            binding("debug", SourceSetRole.MAIN),
        )
    }

    @Test
    fun `release parcelables cannot bind unit test classes`() {
        assertEquals(
            Resolution.Unresolved("p.Status", ReasonCode("aidl.parcelable-class-not-found")),
            binding("testRelease", SourceSetRole.UNIT_TEST),
        )
    }

    private fun binding(name: String, role: SourceSetRole): Resolution {
        val model = model(name, role)
        val workspace = AidlWorkspace(
            mapOf("svc/src/release/aidl/p/Status.aidl" to "package p; parcelable Status;"),
            model,
        )
        val code = CodeSide(":svc", name).also { it.symbol("p.Status") }
        val facts = workspace.produce().flatMap { it.facts } + code.facts
        val graph = object : GraphReader by AidlGraph(facts) {
            override fun structure() = FakeGraph(facts, model).structure()
        }
        val out = mutableListOf<Fact>()
        AidlLinker().link(graph) { out += it.facts }
        return out.filterIsInstance<Fact.OfRelationship>().single { it.value.subKind == "parcelable-class" }
            .value.resolution
    }

    private fun model(name: String, role: SourceSetRole): BuildModel {
        val base = AidlModel.standard()
        val main = base.sourceSets.first()
        val variants = listOf("debug", "release").map {
            Variant(VariantId("repo//:svc#variant/$it"), main.module, it, it, emptyList())
        }
        val release = main.copy(
            id = AidlModel.sourceSetId(":svc", "release"),
            name = "release",
            roots = main.roots.map { it.copy(directory = RepoPath(it.directory.value.replace("/main/", "/release/"))) },
            variants = listOf(variants.last().id),
        )
        val candidate = main.copy(
            id = AidlModel.sourceSetId(":svc", name),
            name = name,
            role = role,
            variants = listOf(if (role == SourceSetRole.MAIN) variants.first().id else variants.last().id),
        )
        return base.copy(sourceSets = base.sourceSets + release + candidate, variants = variants)
    }
}
