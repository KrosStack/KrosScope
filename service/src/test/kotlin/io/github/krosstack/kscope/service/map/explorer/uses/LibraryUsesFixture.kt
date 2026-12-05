package io.github.krosstack.kscope.service.map.explorer.uses

import io.github.krosstack.kscope.model.NodeRef
import io.github.krosstack.kscope.model.ParsedSymbolId
import io.github.krosstack.kscope.model.RelationKind
import io.github.krosstack.kscope.model.Repository
import io.github.krosstack.kscope.model.RepositoryId
import io.github.krosstack.kscope.model.SymbolDescriptor
import io.github.krosstack.kscope.model.SymbolEcosystem
import io.github.krosstack.kscope.model.SymbolIdentity
import io.github.krosstack.kscope.service.map.WorkspaceMap
import io.github.krosstack.kscope.service.map.WorkspaceMapBuilder
import io.github.krosstack.kscope.service.map.edge
import io.github.krosstack.kscope.service.map.explorer.RelationsWorld

internal class LibraryUsesFixture {
    val world = RelationsWorld()
    val worker = world.symbol(":app", "Worker", "kotlin.class")
    private val run = world.symbol(":app", "run", owner = worker)

    init {
        val descriptor = SymbolDescriptor().namespace("java").namespace("lang").type("Runnable")
        val runnable = SymbolIdentity.library(SymbolEcosystem.JDK, null, descriptor).toSymbolId()
        val method = SymbolIdentity.library(SymbolEcosystem.JDK, null, descriptor.method("run")).toSymbolId()
        world.links += edge(NodeRef.OfSymbol(worker.id), NodeRef.OfSymbol(runnable), RelationKind.IMPLEMENTS)
            .copy(scope = worker.scope)
        world.links += edge(NodeRef.OfSymbol(run.id), NodeRef.OfSymbol(method), RelationKind.OVERRIDES)
            .copy(scope = run.scope)
    }

    fun map(): WorkspaceMap {
        val facts = world.facts()
        val structure = facts.structure.copy(
            modules = facts.structure.modules.map { if (it.path == ":app") it.copy(path = ":nested:app") else it },
            repositories = facts.structure.repositories + Repository(RepositoryId("other"), "Other", null, null),
        )
        return WorkspaceMapBuilder(facts.copy(structure = structure)).build()
    }

    fun addComparable() {
        val descriptor = SymbolDescriptor().namespace("kotlin").type("Comparable")
        val type = SymbolIdentity.library(SymbolEcosystem.MAVEN, "org.jetbrains.kotlin:kotlin-stdlib", descriptor)
        val target = type.copy(descriptor = descriptor.method("compareTo", "T")).toSymbolId()
        val original = world.symbol(":app", "compareTo", owner = worker)
        val identity = (worker.id.identity() as ParsedSymbolId.Valid).identity
        val member = original.copy(
            id = identity.copy(descriptor = identity.descriptor.method("compareTo", "Worker")).toSymbolId(),
        )
        world.symbols[world.symbols.indexOf(original)] = member
        world.links += edge(NodeRef.OfSymbol(worker.id), NodeRef.OfSymbol(type.toSymbolId()), RelationKind.IMPLEMENTS)
            .copy(scope = worker.scope)
        world.links += edge(NodeRef.OfSymbol(member.id), NodeRef.OfSymbol(target), RelationKind.OVERRIDES)
            .copy(scope = member.scope)
    }
}
