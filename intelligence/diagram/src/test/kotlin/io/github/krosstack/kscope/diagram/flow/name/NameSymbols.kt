package io.github.krosstack.kscope.diagram.flow.name

import io.github.krosstack.kscope.diagram.fixture.SymbolWorld
import io.github.krosstack.kscope.model.ArtifactRef
import io.github.krosstack.kscope.model.DescriptorSegment
import io.github.krosstack.kscope.model.ModuleId
import io.github.krosstack.kscope.model.RepoPath
import io.github.krosstack.kscope.model.Symbol
import io.github.krosstack.kscope.model.SymbolCategory
import io.github.krosstack.kscope.model.SymbolDescriptor
import io.github.krosstack.kscope.model.SymbolId
import io.github.krosstack.kscope.model.SymbolIdentity
import io.github.krosstack.kscope.model.SymbolKind
import io.github.krosstack.kscope.model.SymbolOrigin

internal class NameSymbols {
    private val world = SymbolWorld()
    private val seed = world.symbols.getValue(world.function("storedName"))

    fun symbol(
        descriptor: SymbolDescriptor,
        kind: String = "kotlin.function",
        owner: SymbolId? = typeContainer(descriptor),
        file: String? = "src/main/Foo.kt",
        origin: SymbolOrigin = SymbolOrigin.Source,
    ): Symbol {
        val category = when (kind) {
            "kotlin.function" -> SymbolCategory.CALLABLE
            "kotlin.property" -> SymbolCategory.VARIABLE
            else -> SymbolCategory.TYPE
        }
        val location = checkNotNull(seed.declaration)
        return seed.copy(
            id = SymbolIdentity.workspace(ModuleId("alpha//:app"), "main", descriptor).toSymbolId(),
            kind = SymbolKind(kind, category),
            name = descriptor.segments.last().name,
            container = owner,
            declaration = file?.let {
                location.copy(artifact = ArtifactRef(location.artifact.repository, RepoPath(it)))
            },
            origin = origin,
            qualifiedName = "unrelated.QualifiedName",
        )
    }
}

private fun typeContainer(descriptor: SymbolDescriptor): SymbolId? {
    val parent = descriptor.segments.dropLast(1)
    val type = parent.lastOrNull() as? DescriptorSegment.Type
    return type?.takeUnless { it.name.endsWith("Kt") }?.let {
        SymbolIdentity.workspace(ModuleId("alpha//:app"), "main", SymbolDescriptor(parent)).toSymbolId()
    }
}
