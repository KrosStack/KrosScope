package io.github.krosstack.kscope.diagram.flow.name

import io.github.krosstack.kscope.model.ParsedSymbolId
import io.github.krosstack.kscope.model.RepoPath
import io.github.krosstack.kscope.model.SymbolCategory
import io.github.krosstack.kscope.model.SymbolDescriptor
import io.github.krosstack.kscope.model.SymbolId
import io.github.krosstack.kscope.model.SymbolKind
import kotlin.test.assertIs

internal class ProducerNameSymbols {
    private val seed = NameSymbols().symbol(SymbolDescriptor().method("seed"))
    private val site = checkNotNull(seed.declaration)

    fun symbol(id: String, name: String, kind: String, container: String? = null, file: String? = "Source.kt") =
        seed.copy(
            id = SymbolId(id).also { assertIs<ParsedSymbolId.Valid>(it.identity()) },
            name = name,
            kind = SymbolKind(kind, category(kind)),
            container = container?.let(::SymbolId),
            declaration = file?.let { site.copy(artifact = site.artifact.copy(path = RepoPath(it))) },
        )

    private fun category(kind: String): SymbolCategory = when (kind) {
        "kotlin.function", "java.method" -> SymbolCategory.CALLABLE
        "openapi.operation", "jni.function", "ktor.route" -> SymbolCategory.CONTRACT
        "android.resource.string" -> SymbolCategory.RESOURCE
        else -> SymbolCategory.SCHEMA
    }
}
