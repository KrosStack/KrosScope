package io.github.krosstack.kscope.diagram.build

import io.github.krosstack.kscope.diagram.DiagramGroup
import io.github.krosstack.kscope.diagram.DiagramNode
import io.github.krosstack.kscope.model.Module

internal class ModuleLayout(private val index: StructureIndex) {
    private val repositories = index.repositories.associate { it.id.value to it.name }
    private val roots = index.structure.buildRoots.associateBy { it.id }
    private val keys = index.modules.map { key(it) }.distinct()
        .filter { it.second != null || repositories.size > 1 }
        .sortedWith(compareBy({ repositories[it.first] }, { it.second.orEmpty() }, { it.first }))
    private val groupIds = keys.mapIndexed { position, key -> key to "g${position + 1}" }.toMap()
    private val modulesByNode = index.modules.associateBy { index.ids.getValue(it.id.value) }
    private val repositoryGroupIds = index.repositories.mapIndexed { position, repository ->
        repository.id.value to "p${position + 1}"
    }.toMap()
    private val nodes = index.modules.map { module ->
        val id = index.ids.getValue(module.id.value)
        val label = if (module.path == ":") "root project" else module.path
        DiagramNode(id, label, "module", groupIds[key(module)])
    }
    private val membersByGroup = nodes.groupBy { it.group }.mapValues { (_, members) -> members.map { it.id } }
    val groups = keys.map { key ->
        val id = groupIds.getValue(key)
        val name = key.second
        val repository = repositories[key.first].orEmpty()
        val label = when {
            name == null -> repository
            repositories.size > 1 -> repository + MODULE_SEPARATOR + name
            else -> name
        }
        DiagramGroup(id, label, membersByGroup[id].orEmpty())
    }

    fun select(selection: StructureSelection): List<DiagramNode> = qualify(
        nodes.filter { it.id in selection.nodes }.map { it.copy(selected = it.id in selection.selected) },
    )

    fun open(name: String): StructureSelection? {
        val groupName = name.removePrefix(":")
        val matches = keys.filter { it.second == groupName }
        val ids = matches.map { groupIds.getValue(it) }.toSet()
        val members = nodes.filter { it.group in ids }.map { it.id }.toSet()
        return members.takeIf { it.isNotEmpty() }?.let { StructureSelection(it, emptySet(), groupName) }
    }

    fun collapse(): Map<String, String> = index.modules.associate { module ->
        val id = index.ids.getValue(module.id.value)
        id to if (key(module).second == null) id else groupIds.getValue(key(module))
    }

    fun boxes(): List<DiagramNode> {
        val mapping = collapse()
        val positions = nodes.withIndex().associate { it.value.id to it.index } +
            groupIds.values.withIndex().associate { it.value to it.index }
        val boxes = nodes.groupBy { mapping.getValue(it.id) }.map { (id, members) ->
            val first = members.first()
            val module = modulesByNode.getValue(first.id)
            val repository = index.repositoryOfModule(module.id.value)
            val group = if (repositories.size > 1) repositoryGroupIds[repository] else null
            if (id == first.id) {
                first.copy(group = group)
            } else {
                DiagramNode(id, requireNotNull(key(module).second), "group", group, modules = members.size)
            }
        }.sortedWith(compareBy({ it.kind == "group" }, { positions.getValue(it.id) }))
        return qualify(boxes)
    }

    fun repositoryGroups(boxes: List<DiagramNode>): List<DiagramGroup> {
        val members = boxes.groupBy { it.group }.mapValues { (_, nodes) -> nodes.map { it.id } }
        return index.repositories.mapNotNull { repository ->
            val id = repositoryGroupIds.getValue(repository.id.value)
            members[id]?.let { DiagramGroup(id, repository.name, it) }
        }
    }

    private fun key(module: Module): Pair<String?, String?> {
        val parts = module.path.removePrefix(":").split(":")
        val name = parts.first().takeIf { module.path.startsWith(":") && parts.size > 1 }
        return index.repositoryOfModule(module.id.value) to name
    }

    private fun qualify(nodes: List<DiagramNode>): List<DiagramNode> {
        val modules = nodes.mapNotNull { modulesByNode[it.id] }
        val labels = labels(modules)
        return nodes.map { node ->
            val module = modulesByNode[node.id]
            if (module == null) node else node.copy(label = labels.getValue(module.id.value))
        }
    }

    private fun labels(modules: List<Module>): Map<String, String> {
        val names = modules.associate { it.id.value to if (it.path == ":") "root project" else it.path }
        val duplicates = names.values.groupingBy { it }.eachCount().filterValues { it > 1 }.keys
        val qualified = modules.associate { module ->
            val name = names.getValue(module.id.value)
            val root = roots[module.buildRoot]?.directory?.value.orEmpty()
            val prefixed = root.isNotEmpty() && root != "." && name in duplicates
            val prefix = if (prefixed) root + MODULE_SEPARATOR else ""
            module.id.value to prefix + name
        }
        val ambiguous = qualified.values.groupingBy { it }.eachCount().filterValues { it > 1 }.keys
        return qualified.mapValues { (key, name) ->
            val repository = repositories[index.repositoryOfModule(key)].orEmpty()
            if (name in ambiguous) repository + MODULE_SEPARATOR + name else name
        }
    }
}

internal const val MOST_MODULES = 40
private const val MODULE_SEPARATOR = " \u203a "
