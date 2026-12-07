package io.github.krosstack.kscope.service.map.explorer.selection

import io.github.krosstack.kscope.model.SymbolOrigin
import io.github.krosstack.kscope.service.map.MapNode
import io.github.krosstack.kscope.service.map.explorer.ExplorerIndex
import io.github.krosstack.kscope.service.map.explorer.declaration.ExplorerDeclaration
import io.github.krosstack.kscope.service.map.explorer.declaration.memberSuffixes
import io.github.krosstack.kscope.service.map.explorer.tree.ExplorerBranch

internal class SelectionSubjects(private val index: ExplorerIndex) {
    private val totals = mutableMapOf<String, SelectionCounts>()

    init {
        index.tree.rawNodes.forEachIndexed { position, raw ->
            val branch = index.tree.placements[position]
            totals[branch.id] = (totals[branch.id] ?: SelectionCounts()) + counts(raw, branch)
        }
        aggregate(index.tree.root)
    }

    fun node(branch: ExplorerBranch): SelectionSubject = SelectionSubject(
        title = branch.raw?.label?.takeIf { branch.kind == "module" } ?: branch.label,
        facts = facts(branch),
        icon = branch.kind,
        path = branch.raw?.path,
    )

    fun quietFact(branch: ExplorerBranch): String? {
        val counts = totals.getValue(branch.id)
        return when (branch.kind) {
            "libraries", "library-group" -> quantity(counts.libraries, "library", "libraries")
            "library" -> null
            "file" -> branch.raw?.lines?.takeIf { it > 0 }?.let { quantity(it.toLong(), "line") }
            "group" -> quantity(counts.modules, "module")
            "repository" -> repositoryFact(counts)
            else -> quantity(counts.files, "file")
        }
    }

    private fun repositoryFact(counts: SelectionCounts): String? =
        if (counts.modules > 0) quantity(counts.modules, "module") else quantity(counts.files, "file")

    fun isTestOnly(branch: ExplorerBranch): Boolean = totals.getValue(branch.id).let { it.code == 0L && it.tests > 0L }

    fun declaration(declaration: ExplorerDeclaration): SelectionSubject {
        val symbol = declaration.symbol
        val peers = index.declarations.byNode[declaration.branch?.id].orEmpty()
        val suffix = memberSuffixes(peers)[symbol.id.value].orEmpty()
        return SelectionSubject(
            title = displayName(declaration.name.displayName) + suffix,
            facts = listOf(declarationFact(declaration)),
            role = declaration.role.role,
            proof = declaration.role.proof,
            signature = symbol.signature,
        )
    }

    private fun aggregate(branch: ExplorerBranch): SelectionCounts {
        val total = branch.children.fold(totals[branch.id] ?: SelectionCounts()) { sum, child ->
            sum + aggregate(child)
        }
        totals[branch.id] = total
        return total
    }

    private fun counts(raw: MapNode, branch: ExplorerBranch): SelectionCounts {
        val sourceLines = if (raw.category == "source") raw.lines.toLong() else 0L
        return SelectionCounts(
            files = if (raw.type == "file") 1 else 0,
            code = if (branch.isTest()) 0 else sourceLines,
            tests = if (branch.isTest()) sourceLines else 0,
            declarations = raw.symbols.toLong(),
            modules = if (raw.type == "module" && branch.kind == "module") 1 else 0,
            libraries = if (raw.type == "library") 1 else 0,
        )
    }

    private fun facts(branch: ExplorerBranch): List<String> {
        val counts = totals.getValue(branch.id)
        return buildList {
            add(kindWords(branch))
            if (branch.kind != "file") addCount(counts.files, "file")
            if (branch.kind == "file" && branch.raw?.category != "source") {
                addCount(branch.raw?.lines?.toLong() ?: 0, "line")
            }
            addCount(counts.code, "line of code", "lines of code")
            addCount(counts.tests, "line of tests", "lines of tests")
            addCount(counts.declarations, "declaration")
        }
    }

    private fun kindWords(branch: ExplorerBranch): String = when (branch.kind) {
        "workspace" -> workspaceWords()

        "module" -> if (branch.children.any { it.kind == "module" || it.kind == "group" }) {
            "Module with modules inside"
        } else {
            "Module"
        }

        "group" -> "Folder of modules"

        "root-files" -> "Files outside any module"

        "libraries" -> "Libraries the project uses"

        else -> branch.kind.replace('-', ' ').replaceFirstChar { it.uppercaseChar() }
    }

    private fun workspaceWords(): String {
        val repositories = index.data.facts?.structure?.repositories?.size ?: 0
        val count = grouped(repositories.toLong())
        return when (repositories) {
            0 -> "Workspace"
            1 -> "Workspace of one repository"
            else -> "Workspace of $count repositories"
        }
    }

    private fun declarationFact(declaration: ExplorerDeclaration): String {
        val symbol = declaration.symbol
        val location = symbol.declaration
        val generator = (symbol.origin as? SymbolOrigin.Generated)?.generator
        return if (location != null) {
            val kind = symbol.kind.id.substringAfterLast('.').replace('-', ' ')
            val file = location.artifact.path.value.substringAfterLast('/')
            "$kind in $file, line ${location.range.startLine}"
        } else {
            generator?.let { "generated by $it" } ?: symbol.kind.id.substringAfterLast('.').replace('-', ' ')
        }
    }
}

internal fun displayName(name: String): String = if (name == "<init>") "constructor" else name

private fun MutableList<String>.addCount(value: Long, one: String, many: String = "${one}s") {
    if (value > 0) add(quantity(value, one, many))
}

private fun quantity(value: Long, one: String, many: String = "${one}s"): String =
    "${grouped(value)} ${if (value == 1L) one else many}"

private const val THOUSANDS_GROUP_DIGITS = 3

private fun grouped(value: Long): String = value.toString().reversed()
    .chunked(THOUSANDS_GROUP_DIGITS).joinToString(",").reversed()
