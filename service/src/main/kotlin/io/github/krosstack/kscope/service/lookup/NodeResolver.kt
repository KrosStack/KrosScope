package io.github.krosstack.kscope.service.lookup

import io.github.krosstack.kscope.model.Symbol
import io.github.krosstack.kscope.service.KrosScope
import io.github.krosstack.kscope.service.NodeResolution
import io.github.krosstack.kscope.service.WorkspacePathException
import io.github.krosstack.kscope.service.graph.PointLookups

/** Resolves names and locations to declarations by the one rule of [resolveNode]. */
public class NodeResolver internal constructor(private val scope: KrosScope, private val lookups: PointLookups) {
    private val filesAt = mutableMapOf<String, Boolean>()
    private val declaredAt = mutableMapOf<String, List<Symbol>>()

    public fun resolve(query: String, askedFrom: String? = null): NodeResolution {
        val split = query.lastIndexOf(':')
        val line = query.substring(split + 1).toIntOrNull()
        val path = if (split >= 0) query.substring(0, split) else query
        val isLocation = line != null && line > 0 && namesFile(path)
        val named = if (isLocation) {
            symbolsAtLine(declaredAt(path), checkNotNull(line))
        } else {
            lookups.symbolsNamed(query)
        }
        val matches = named.ifEmpty { membersAfterMiss(query, path, line) }
        val candidates = matches.map { it.id.value }.distinct().sorted()
        return askedFrom?.let { scope.chosen(query, matches, it) }
            ?: NodeResolution(query, candidates.ifEmpty { listOf(query) })
    }

    private fun namesFile(path: String): Boolean = filesAt.getOrPut(path) { lookups.artifactsAt(path).isNotEmpty() }

    private fun declaredAt(path: String): List<Symbol> = declaredAt.getOrPut(path) { lookups.declaredAtPath(path) }

    private fun membersAfterMiss(query: String, path: String, line: Int?): List<Symbol> {
        requireWorkspacePath(lookups, path)
        if (line != null || namesFile(path) || lookups.namesModule(query)) return emptyList()
        return lookups.membersNamed(query)
    }
}

private fun KrosScope.chosen(query: String, matches: List<Symbol>, askedFrom: String): NodeResolution? =
    repositoryAt(askedFrom)?.let { repository ->
        val declared = matches.filter { it.declaration?.artifact?.repository == repository.id }
        val inside = declared.map { it.id.value }.toSet()
        val elsewhere = matches.any { it.id.value !in inside }
        inside.singleOrNull()?.takeIf { elsewhere }
            ?.let { NodeResolution(query, listOf(it), repository.listedName()) }
    }

private fun symbolsAtLine(declared: List<Symbol>, line: Int): List<Symbol> {
    val containing = declared.filter { symbol ->
        val declaration = checkNotNull(symbol.declaration)
        line >= declaration.range.startLine &&
            (line < declaration.range.endLine || (line == declaration.range.endLine && declaration.range.endColumn > 1))
    }
    val shortest = containing.minOfOrNull {
        checkNotNull(it.declaration).range.let { range -> range.endLine - range.startLine }
    }
    return containing.filter {
        checkNotNull(it.declaration).range.let { range -> range.endLine - range.startLine == shortest }
    }
}

private fun requireWorkspacePath(lookups: PointLookups, path: String) {
    val inside = lookups.artifactsWithoutDirectory(path)
    if (inside.isEmpty()) return
    val names = inside.joinToString(", ") { lookups.locations.pathOf(it.ref) }
    throw WorkspacePathException("$path does not name a file of this workspace. Name it with its directory: $names.")
}
