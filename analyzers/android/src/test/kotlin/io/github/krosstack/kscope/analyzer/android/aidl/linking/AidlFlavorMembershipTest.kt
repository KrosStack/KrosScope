package io.github.krosstack.kscope.analyzer.android.aidl.linking

import io.github.krosstack.kscope.analyzer.android.aidl.AidlModel
import io.github.krosstack.kscope.analyzer.android.aidl.AidlWorkspace
import io.github.krosstack.kscope.analyzer.android.linking.FakeGraph
import io.github.krosstack.kscope.model.Fact
import io.github.krosstack.kscope.model.ReasonCode
import io.github.krosstack.kscope.model.RepoPath
import io.github.krosstack.kscope.model.Resolution
import io.github.krosstack.kscope.model.Variant
import io.github.krosstack.kscope.model.VariantId
import io.github.krosstack.kscope.spi.BuildModel
import io.github.krosstack.kscope.spi.graph.GraphReader
import kotlin.test.Test
import kotlin.test.assertEquals

class AidlFlavorMembershipTest {
    @Test
    fun `disjoint flavor memberships exclude parcelable classes without recorded dimensions`() {
        val model = model()
        val workspace = AidlWorkspace(
            mapOf("svc/src/free/aidl/p/Status.aidl" to "package p; parcelable Status;"),
            model,
        )
        val code = CodeSide(":svc", "paid").also { it.symbol("p.Status") }
        val facts = workspace.produce().flatMap { it.facts } + code.facts
        val graph = object : GraphReader by AidlGraph(facts) {
            override fun structure() = FakeGraph(facts, model).structure()
        }
        val out = mutableListOf<Fact>()
        AidlLinker().link(graph) { out += it.facts }
        val answer = out.filterIsInstance<Fact.OfRelationship>().single { it.value.subKind == "parcelable-class" }
        assertEquals(
            Resolution.Unresolved("p.Status", ReasonCode("aidl.parcelable-class-not-found")),
            answer.value.resolution,
        )
    }

    private fun model(): BuildModel {
        val base = AidlModel.standard()
        val main = base.sourceSets.first()
        val variants = listOf("free", "paid").map { flavor ->
            val name = "${flavor}Debug"
            Variant(VariantId("${main.module.value}#variant/$name"), main.module, name, "debug", listOf(flavor))
        }
        val flavors = listOf("free", "paid").map { name ->
            main.copy(
                id = AidlModel.sourceSetId(":svc", name),
                name = name,
                roots = main.roots.map {
                    it.copy(directory = RepoPath(it.directory.value.replace("/main/", "/$name/")))
                },
                variants = variants.filter { name in it.flavors }.map { it.id },
            )
        }
        return base.copy(
            sourceSets = base.sourceSets.map {
                if (it.id == main.id) it.copy(variants = variants.map { variant -> variant.id }) else it
            } + flavors,
            variants = variants,
        )
    }
}
