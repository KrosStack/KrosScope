package io.github.krosstack.kscope.cli.text

import io.github.krosstack.kscope.cli.text.card.UnitCards
import io.github.krosstack.kscope.cli.text.card.UnitFacts
import io.github.krosstack.kscope.model.ArtifactRef
import io.github.krosstack.kscope.model.Certainty
import io.github.krosstack.kscope.model.EvidenceClass
import io.github.krosstack.kscope.model.ModuleId
import io.github.krosstack.kscope.model.NodeRef
import io.github.krosstack.kscope.model.RelationKind
import io.github.krosstack.kscope.model.Relationship
import io.github.krosstack.kscope.model.RepoPath
import io.github.krosstack.kscope.model.RepositoryId
import io.github.krosstack.kscope.model.Resolution
import io.github.krosstack.kscope.model.Scope
import io.github.krosstack.kscope.model.SymbolDescriptor
import io.github.krosstack.kscope.model.SymbolIdentity
import io.github.krosstack.kscope.model.WorkspaceLocations
import io.github.krosstack.kscope.retrieval.ChangeScope
import io.github.krosstack.kscope.retrieval.ImpactResult
import io.github.krosstack.kscope.service.UnitNeighbourhood
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class UnitCardLinksTest {
    private val api = NodeRef.OfArtifact(ArtifactRef(RepositoryId("repo"), RepoPath("api/Api.kt")))

    private fun caller(module: String, repository: String = "repo", sourceSet: String = "main"): NodeRef.OfSymbol {
        val descriptor = SymbolDescriptor().namespace("example").type("Main").method("run", "")
        val identity = SymbolIdentity.workspace(ModuleId("$repository//$module"), sourceSet, descriptor)
        return NodeRef.OfSymbol(identity.toSymbolId())
    }

    private fun call(from: NodeRef) = Relationship(
        from,
        RelationKind.CALLS,
        null,
        Resolution.Resolved(api, Certainty.EXACT),
        EvidenceClass.COMPILER,
        null,
        Scope(),
    )

    @Test
    fun `places that share a label stay separate rows told apart by their module`() {
        val calls = listOf(call(caller(":app")), call(caller(":tool")))
        val neighbourhood = UnitNeighbourhood(null, emptyList(), emptyList(), calls)
        val scope = ChangeScope(emptyList(), emptyList(), emptyList(), emptyList(), emptyList(), false)
        val impact = ImpactResult("Api", emptyList(), emptyList(), scope, emptyList(), emptyList())

        val card = UnitCards.of(UnitFacts("Api", neighbourhood, impact, emptyList(), WorkspaceLocations.SINGLE))

        assertEquals(2, card.referredBy.size, card.referredBy.toString())
        assertEquals(2, card.referredBy.map { it.node }.distinct().size)
        assertTrue(card.referredBy.any { it.node.contains(":app") }, card.referredBy.toString())
        assertTrue(card.referredBy.any { it.node.contains(":tool") }, card.referredBy.toString())
    }

    @Test
    fun `same module callers in different repositories retain their repository`() {
        assertCallers(
            listOf(caller(":app", repository = "first"), caller(":app", repository = "second")),
            listOf("example.Main.run() (first//:app@main)", "example.Main.run() (second//:app@main)"),
        )
    }

    @Test
    fun `same module callers in different source sets retain their source set`() {
        assertCallers(
            listOf(caller(":app", sourceSet = "main"), caller(":app", sourceSet = "test")),
            listOf("example.Main.run() (repo//:app@main)", "example.Main.run() (repo//:app@test)"),
        )
    }

    private fun assertCallers(callers: List<NodeRef>, names: List<String>) {
        val calls = callers.map(::call)
        val neighbourhood = UnitNeighbourhood(null, emptyList(), emptyList(), calls)
        val scope = ChangeScope(emptyList(), emptyList(), emptyList(), emptyList(), emptyList(), false)
        val impact = ImpactResult("Api", emptyList(), emptyList(), scope, emptyList(), emptyList())

        val card = UnitCards.of(UnitFacts("Api", neighbourhood, impact, emptyList(), WorkspaceLocations.SINGLE))

        assertEquals(names, card.referredBy.map { it.node })
    }
}
