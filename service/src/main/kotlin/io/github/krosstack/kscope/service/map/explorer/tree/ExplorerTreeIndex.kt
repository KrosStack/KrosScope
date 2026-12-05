package io.github.krosstack.kscope.service.map.explorer.tree

import io.github.krosstack.kscope.diagram.dependency.isTestCode
import io.github.krosstack.kscope.service.map.MapData
import io.github.krosstack.kscope.service.map.MapNode
import io.github.krosstack.kscope.service.map.MapOverview

internal class ExplorerTreeIndex(overview: MapOverview, data: MapData) {
    val rawNodes: List<MapNode> = overview.nodes
    val root: ExplorerBranch = ExplorerBranch("w:", "workspace", overview.workspace, null)
    private val mutableNodes = linkedMapOf(root.id to root)
    private val groups = mutableMapOf<String, ExplorerBranch>()
    private val modules = data.facts?.structure?.modules.orEmpty().associateBy { "m:${it.id.value}" }
    private val buildRoots = data.facts?.structure?.buildRoots.orEmpty().associateBy { it.id }
    private val roles = data.facts?.structure?.sourceSets.orEmpty().associate { "s:${it.id.value}" to it.role }
    val placements: List<ExplorerBranch>
    val nodes: Map<String, ExplorerBranch> get() = mutableNodes

    init {
        val placed = mutableListOf<ExplorerBranch>()
        overview.nodes.forEachIndexed { position, raw ->
            val branch = if (position == 0) root else place(raw, placed[raw.parent])
            if (branch.id == raw.id) branch.raw = raw
            placed += branch
        }
        placements = placed
        order(root, 0)
    }

    private fun place(raw: MapNode, parent: ExplorerBranch): ExplorerBranch = when {
        raw.type == "libraries" -> attach(ExplorerBranch(raw.id, raw.type, label(raw), root))

        raw.type == "module" && raw.label == "(root files)" ->
            attach(ExplorerBranch(raw.id, "root-files", "Files at the root", parent))

        raw.type == "module" -> module(raw, parent)

        else -> attach(ExplorerBranch(raw.id, raw.type, label(raw), parent, tag(raw)))
    }

    private fun module(raw: MapNode, parent: ExplorerBranch): ExplorerBranch {
        val module = checkNotNull(modules[raw.id])
        val buildRoot = checkNotNull(buildRoots[module.buildRoot])
        val parts = ModuleBranches(module, buildRoot).parts(parent.id)
        var holder = parent
        parts.forEach { (key, part) ->
            val ancestor = holder
            holder = groups.getOrPut(key) { attach(ExplorerBranch(key, "group", part, ancestor)) }
        }
        if (parts.isNotEmpty()) {
            check(holder.kind == "group") { "A module already occupies ${holder.id}" }
            mutableNodes.remove(holder.id)
            holder.id = raw.id
            holder.kind = "module"
            mutableNodes[raw.id] = holder
        }
        return holder
    }

    private fun attach(branch: ExplorerBranch): ExplorerBranch {
        check(branch.id !in mutableNodes) { "Duplicate explorer node: ${branch.id}" }
        mutableNodes[branch.id] = branch
        branch.parent?.children?.add(branch)
        return branch
    }

    private fun label(raw: MapNode): String = if (raw.type == "libraries") "Libraries used" else raw.label

    private fun tag(raw: MapNode): String? {
        val role = roles[raw.id]
        val isTest = if (role == null) raw.label.contains("test", ignoreCase = true) else role.isTestCode()
        return "tests".takeIf { raw.type == "source-set" && isTest }
    }

    private fun order(branch: ExplorerBranch, start: Int): Int {
        branch.start = start
        branch.children.sortWith(ExplorerOrder)
        branch.end = branch.children.fold(start + 1) { next, child -> order(child, next) }
        return branch.end
    }
}
