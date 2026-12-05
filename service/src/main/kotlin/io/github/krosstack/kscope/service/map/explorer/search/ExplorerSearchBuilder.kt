package io.github.krosstack.kscope.service.map.explorer.search

import io.github.krosstack.kscope.diagram.flow.name.parameterSuffixes
import io.github.krosstack.kscope.diagram.relation.relationCount
import io.github.krosstack.kscope.service.map.explorer.ExplorerIndex
import io.github.krosstack.kscope.service.map.explorer.declaration.ExplorerDeclaration
import io.github.krosstack.kscope.service.map.explorer.key.describe
import io.github.krosstack.kscope.service.map.explorer.link.RowLimit
import io.github.krosstack.kscope.service.map.explorer.link.moreRows
import io.github.krosstack.kscope.service.map.explorer.link.shownRows
import io.github.krosstack.kscope.service.map.explorer.tree.ExplorerBranch

internal class ExplorerSearchBuilder(private val index: ExplorerIndex) {
    fun build(text: String, limit: RowLimit): ExplorerSearch {
        val typed = text.take(MAX_QUERY_CHARACTERS).trim()
        val task = taskSearch(text)
        if (typed.isEmpty()) return ExplorerSearch(task = task)
        return ExplorerSearch(
            listOf(
                declarations(typed, limit),
                nodes(typed, setOf("file"), "Files", limit),
                nodes(typed, setOf("module", "group", "repository"), "Modules", limit),
            ).filter { it.hits.isNotEmpty() },
            task = task,
        )
    }

    private fun declarations(typed: String, limit: RowLimit): SearchGroup {
        val matches = index.declarations.candidates.mapNotNull { declaration ->
            closeness(declaration.name.name, typed).takeIf { it >= 0 }?.let { SearchCandidate(it, declaration) }
        }
        val found = matches.asSequence().bestMatches(GROUP_LIMIT, SearchOrder).map { it.declaration }
        val suffixes = parameterSuffixes(found.map { it.name })
        val hits = found.mapIndexed { position, declaration -> declarationHit(declaration, suffixes[position]) }
        return group("Code", SearchPlaces(found).distinguish(hits), matches.size, limit)
    }

    private fun declarationHit(declaration: ExplorerDeclaration, suffix: String): SearchHit {
        val branch = checkNotNull(declaration.branch)
        val owner = declaration.name.owner?.let { "$it." }.orEmpty()
        val destination = if (declaration.symbol.declaration == null) branch.module() else branch
        return SearchHit(
            label = "$owner${declaration.name.displayName}$suffix",
            what = describe(declaration.role.role).name,
            where = place(declaration),
            node = destination.id,
            role = declaration.role.role,
            symbol = declaration.symbol.id.value,
        )
    }

    private fun place(declaration: ExplorerDeclaration): String {
        val branch = checkNotNull(declaration.branch)
        val module = branch.module()
        val location = declaration.symbol.declaration
        val file = location?.artifact?.path?.value?.substringAfterLast('/')
        val line = location?.range?.startLine
        return buildList {
            branch.trail().firstOrNull { it.kind == "repository" }?.let { add(it.label) }
            add(if (module.kind == "module") module.raw?.label ?: module.label else "root")
            add(fileAndLine(file, line))
        }.joinToString(", ")
    }

    private fun fileAndLine(file: String?, line: Int?): String = when {
        file == null -> "generated"
        line != null && line > 0 -> "$file:$line"
        else -> file
    }

    private fun nodes(typed: String, kinds: Set<String>, title: String, limit: RowLimit): SearchGroup {
        val matches = index.tree.nodes.values.filter { it.kind in kinds && nodeRank(it, typed) >= 0 }
        val order = compareBy<ExplorerBranch> { nodeRank(it, typed) }
            .thenBy(String.CASE_INSENSITIVE_ORDER) { nodeName(it) }.thenBy { it.id }
        val hits = matches.asSequence().bestMatches(GROUP_LIMIT, order).map { branch ->
            SearchHit(
                label = nodeName(branch),
                what = nodeWord(branch.kind),
                where = branch.pathLabel().takeUnless { branch.kind == "repository" },
                node = branch.id,
                icon = branch.kind,
            )
        }
        return group(title, hits, matches.size, limit)
    }

    private fun group(title: String, hits: List<SearchHit>, total: Int, limit: RowLimit): SearchGroup {
        val shown = hits.shownRows(limit)
        return SearchGroup(
            title = title,
            hits = shown,
            more = moreRows(total - shown.size).takeIf { limit == RowLimit.FIRST },
            cut = "The list was cut at ${relationCount(GROUP_LIMIT, "hit")}.".takeIf { total > GROUP_LIMIT },
        )
    }

    private fun nodeName(branch: ExplorerBranch): String =
        if (branch.kind == "module") branch.raw?.label ?: branch.label else branch.label

    private fun nodeRank(branch: ExplorerBranch, typed: String): Int {
        val name = nodeName(branch)
        val at = name.indexOf(typed, ignoreCase = true)
        return if (at < 0) -1 else at * MATCH_POSITION_WEIGHT + name.length
    }

    private fun closeness(name: String, typed: String): Int = when {
        name == typed -> 0
        name.equals(typed, ignoreCase = true) -> 1
        name.startsWith(typed, ignoreCase = true) -> 2
        name.contains(typed, ignoreCase = true) -> CONTAINS_MATCH
        else -> -1
    }

    private companion object {
        const val MAX_QUERY_CHARACTERS = 200
        const val GROUP_LIMIT = 200
        const val MATCH_POSITION_WEIGHT = 100
        const val CONTAINS_MATCH = 3
    }
}

private fun nodeWord(kind: String): String = when (kind) {
    "group" -> "Folder"
    else -> kind.replaceFirstChar { it.uppercaseChar() }
}
