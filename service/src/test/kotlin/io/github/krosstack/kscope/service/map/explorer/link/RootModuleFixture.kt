package io.github.krosstack.kscope.service.map.explorer.link

import io.github.krosstack.kscope.model.NodeRef
import io.github.krosstack.kscope.model.RelationKind
import io.github.krosstack.kscope.model.SymbolDescriptor
import io.github.krosstack.kscope.model.SymbolIdentity
import io.github.krosstack.kscope.service.map.artifactAt
import io.github.krosstack.kscope.service.map.edge
import io.github.krosstack.kscope.service.map.moduleOf
import io.github.krosstack.kscope.service.map.sampleFacts
import io.github.krosstack.kscope.service.map.sourceSetOf
import io.github.krosstack.kscope.service.map.structureOf
import io.github.krosstack.kscope.service.map.symbolOf

internal class RootModuleFixture {
    private val root = moduleOf(":", "")
    private val peer = moduleOf(":peer", "peer")
    private val rootSources = sourceSetOf(root, "main")
    private val peerSources = sourceSetOf(peer, "main")
    val rootType = symbolOf(
        SymbolIdentity.workspace(root.id, "main", SymbolDescriptor().type("Root")).toSymbolId().value,
        "Root.kt",
    ).copy(name = "Root")
    val peerType = symbolOf(
        SymbolIdentity.workspace(peer.id, "main", SymbolDescriptor().type("Peer")).toSymbolId().value,
        "peer/Peer.kt",
    ).copy(name = "Peer")

    fun facts() = sampleFacts().copy(
        structure = structureOf(listOf(root, peer), listOf(rootSources, peerSources)),
        artifacts = listOf(artifactAt("Root.kt", rootSources), artifactAt("peer/Peer.kt", peerSources)),
        symbols = listOf(rootType, peerType),
        relationships = listOf(
            edge(NodeRef.OfSymbol(rootType.id), NodeRef.OfSymbol(peerType.id), RelationKind.EXTENDS),
        ),
    )
}
