package io.github.krosstack.kscope.diagram.flow.walk

import io.github.krosstack.kscope.diagram.DiagramBuilder
import io.github.krosstack.kscope.diagram.fixture.Declaration
import io.github.krosstack.kscope.diagram.fixture.SymbolWorld
import io.github.krosstack.kscope.diagram.flow.Flow
import io.github.krosstack.kscope.diagram.flow.FlowRequest
import io.github.krosstack.kscope.diagram.flow.FlowResult
import io.github.krosstack.kscope.model.Certainty
import io.github.krosstack.kscope.model.EvidenceClass
import io.github.krosstack.kscope.model.ModuleId
import io.github.krosstack.kscope.model.NodeRef
import io.github.krosstack.kscope.model.ParsedSymbolId
import io.github.krosstack.kscope.model.RelationKind
import io.github.krosstack.kscope.model.Relationship
import io.github.krosstack.kscope.model.Resolution
import io.github.krosstack.kscope.model.Scope
import io.github.krosstack.kscope.model.SourceLocation
import io.github.krosstack.kscope.model.SymbolCategory
import io.github.krosstack.kscope.model.SymbolDescriptor
import io.github.krosstack.kscope.model.SymbolId
import io.github.krosstack.kscope.model.SymbolIdentity
import io.github.krosstack.kscope.model.SymbolKind
import io.github.krosstack.kscope.model.TextRange

internal class FlowWorld {
    val world = SymbolWorld()

    fun type(name: String, module: String = "app", kind: String = "kotlin.class"): SymbolId =
        world.type(name, module = module, kind = kind)

    fun qualifiedType(namespace: String, name: String, module: String = "app"): SymbolId {
        val descriptor = SymbolDescriptor().namespace(namespace).type(name)
        val id = SymbolIdentity.workspace(ModuleId("alpha//:$module"), "main", descriptor).toSymbolId()
        val declaration = Declaration(
            name,
            SymbolKind("kotlin.class", SymbolCategory.TYPE),
            null,
            module,
            "src/main/$namespace/$name.kt",
        )
        return world.enroll(id, declaration, "$namespace.$name")
    }

    fun function(
        name: String,
        owner: SymbolId? = null,
        module: String = "app",
        line: Int = 1,
        parameters: String = "",
    ): SymbolId {
        val home = owner?.let { world.modules.getValue(it) } ?: module
        val parent = (owner?.identity() as? ParsedSymbolId.Valid)
            ?.identity?.descriptor ?: SymbolDescriptor()
        val descriptor = parent.method(name, parameters)
        val id = SymbolIdentity.workspace(ModuleId("alpha//:$home"), "main", descriptor).toSymbolId()
        val file = owner?.let { world.files.getValue(it) } ?: "src/main/$name.kt"
        val declaration = Declaration(name, SymbolKind("kotlin.function", SymbolCategory.CALLABLE), owner, home, file)
        world.enroll(id, declaration, name)
        val symbol = world.symbols.getValue(id)
        world.symbols[id] = symbol.copy(declaration = symbol.declaration?.copy(range = TextRange(line, 1, line + 1, 1)))
        return id
    }

    fun call(from: SymbolId, to: SymbolId, line: Int = 1, column: Int = 1) {
        val artifact = world.symbols.getValue(from).declaration?.artifact
        world.relationships += Relationship(
            NodeRef.OfSymbol(from),
            RelationKind.CALLS,
            null,
            Resolution.Resolved(NodeRef.OfSymbol(to), Certainty.EXACT),
            EvidenceClass.COMPILER,
            artifact?.let { SourceLocation(it, TextRange(line, column, line, column + 1)) },
            Scope(),
        )
    }

    fun jniFunction(name: String): SymbolId {
        val descriptor = SymbolDescriptor().namespace("jni").method(name)
        val id = SymbolIdentity.workspace(ModuleId("alpha//:app"), "main", descriptor).toSymbolId()
        val declaration = Declaration(
            name,
            SymbolKind("jni.function", SymbolCategory.CONTRACT),
            null,
            "app",
            "src/main/Contracts.kt",
        )
        return world.enroll(id, declaration, name)
    }

    fun step(from: SymbolId, to: SymbolId, kind: RelationKind, subKind: String? = null, line: Int = 1) {
        call(from, to, line)
        val index = world.relationships.lastIndex
        world.relationships[index] = world.relationships[index].copy(kind = kind, subKind = subKind)
    }

    fun flow(root: SymbolId, mix: Int = 0, request: FlowRequest = FlowRequest(root.value)): Flow =
        (DiagramBuilder(FlowGraph(world, mix)).flow(request) as FlowResult.Built).flow

    fun depthShortcut(root: SymbolId): Map<String, SymbolId> {
        val nodes = listOf("a", "b", "c", "d", "t", "e").associateWith { function(it, type(it.uppercase())) }
        step(root, nodes.getValue("a"), RelationKind.REFERENCES, "callable-reference")
        call(root, nodes.getValue("b"), 2)
        call(nodes.getValue("b"), nodes.getValue("c"))
        call(nodes.getValue("b"), nodes.getValue("t"), 2)
        call(nodes.getValue("c"), nodes.getValue("d"))
        call(nodes.getValue("t"), nodes.getValue("a"))
        call(nodes.getValue("a"), nodes.getValue("d"))
        call(nodes.getValue("d"), nodes.getValue("e"))
        return nodes
    }
}
